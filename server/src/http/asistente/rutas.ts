// Las rutas del asistente para el celular. El celular nunca habla con el servicio de atrás: lo hace este servidor, que identifica a
// la persona, reenvía el chat y traduce los errores. Nada del contenido de la conversación se guarda ni se registra.

import type { FastifyInstance, FastifyReply, FastifyRequest } from "fastify";
import { ErrorDelAsistente, ESTADO_DE_CODIGO, MENSAJE_DE_CODIGO, type ClienteDelAsistente, type EventoDeRespuesta, type MensajeAlAsistente } from "../../dominio/asistente/cliente.js";
import { leerSecretoDePersona, personaDe as huellaDe, type Interruptor, type RepositorioDePersonas } from "../../dominio/asistente/persona.js";
import type { ServicioDePropuestas } from "../../dominio/asistente/propuestas.js";
import type { ServicioDeIdentidad } from "../../dominio/identidad/servicioIdentidad.js";
import { exigirDispositivo } from "../autenticacion.js";
import { ErrorHttp } from "../errores.js";
import { aSse, escribirYEsperar } from "./flujo.js";
import { rutaInterna, type DependenciasInternas } from "./interno.js";

export interface DependenciasDelAsistente {
  readonly personas: RepositorioDePersonas;
  readonly interruptor: Interruptor;
  readonly cliente: ClienteDelAsistente;
  /** Publica de nuevo la configuración cuando el servicio dice que la perdió. */
  readonly publicar: () => Promise<boolean>;
  readonly ahora: () => number;
  /** Lo que atiende las consultas del servicio de atrás; sin esto no hay ruta interna (las pruebas del chat no la necesitan). */
  readonly interno?: DependenciasInternas;
  /** Los cambios que propone el asistente y la persona confirma. */
  readonly propuestas?: ServicioDePropuestas;
}

/** Lo que dice el texto del mensaje y lo que la app sabe en ese momento: tienen tope para que un cuerpo no crezca sin sentido. */
export const MAX_TEXTO = 2000;
export const MAX_DATOS = 2000;
const MAX_LIMITE = 100;
const POR_PAGINA = 50;
const ESPERA_SUGERIDA_S = 30;

const CUERPO_DEL_MENSAJE = {
  type: "object",
  required: ["id_cliente", "texto"],
  additionalProperties: false,
  properties: {
    id_cliente: { type: "string", minLength: 1, maxLength: 100, pattern: "^[A-Za-z0-9_-]+$" },
    texto: { type: "string", minLength: 1, maxLength: MAX_TEXTO },
    datos: { type: "object" },
  },
} as const;

/** Agrega las decisiones, de la más nueva hacia atrás, sin pasarse del tamaño que se acepta: si no, fallaría todo mensaje siguiente. */
function conLoDecidido(mensaje: MensajeAlAsistente, decididas: readonly { propuesta: string; resultado: string }[]): MensajeAlAsistente {
  let datos = mensaje.datos;
  for (let desde = decididas.length - 1; desde >= 0; desde--) {
    const mas = { ...mensaje.datos, propuestas_anteriores: decididas.slice(desde) };
    if (JSON.stringify(mas).length > MAX_DATOS) break;
    datos = mas;
  }
  return datos === mensaje.datos || datos === undefined ? mensaje : { ...mensaje, datos };
}

const CUERPO_DE_LA_DECISION = {
  type: "object",
  required: ["estado"],
  additionalProperties: false,
  properties: { estado: { type: "string", enum: ["confirmada", "cancelada"] } },
} as const;

const CONSULTA_DEL_HISTORIAL = {
  type: "object",
  additionalProperties: false,
  properties: { antes: { type: "string", pattern: "^[0-9]{1,15}$" }, limite: { type: "string", pattern: "^[0-9]{1,3}$" } },
} as const;

/** Lo que falla al hablar con el servicio sale con el estado y el código del asistente; si está saturado, con cuánto esperar. */
function aErrorHttp(e: unknown, respuesta: FastifyReply): unknown {
  if (!(e instanceof ErrorDelAsistente)) return e;
  if (e.codigo === "asistente_saturado") void respuesta.header("retry-after", String(ESPERA_SUGERIDA_S));
  return new ErrorHttp(ESTADO_DE_CODIGO[e.codigo], e.codigo, MENSAJE_DE_CODIGO[e.codigo]);
}

export function rutasDelAsistente(app: FastifyInstance, identidad: ServicioDeIdentidad, dep: DependenciasDelAsistente | undefined): void {
  const auth = exigirDispositivo(identidad);
  const habilitado = (): boolean => dep !== undefined && dep.interruptor.activo();

  // sin configuración o apagado, el celular recibe una respuesta normal que dice que no hay asistente: así no muestra el botón
  app.get("/v1/asistente/estado", { onRequest: auth }, (request) => {
    if (dep === undefined || !habilitado()) return { habilitado: false, persona_ligada: false };
    const secreto = leerSecretoDePersona(request.headers["x-persona"]);
    const ligada = dep.personas.personaDe((request.dispositivo as NonNullable<FastifyRequest["dispositivo"]>).deviceId);
    return { habilitado: true, persona_ligada: ligada !== undefined && (secreto === null || ligada === huellaDe(secreto)) };
  });
  if (dep === undefined) return;
  // las respuestas en curso: al apagar se cortan en vez de retener el cierre hasta que el servicio termine
  const activas = new Set<AbortController>();
  let apagando = false;
  app.addHook("preClose", () => {
    apagando = true;
    for (const control of activas) control.abort();
  });
  if (dep.interno !== undefined) rutaInterna(app, dep.interno);

  /** La persona de este pedido; el dispositivo se liga a ella la primera vez. */
  const personaDelPedido = (request: FastifyRequest): string => {
    if (!habilitado()) throw new ErrorHttp(404, "asistente_deshabilitado", "el asistente no está disponible");
    const secreto = leerSecretoDePersona(request.headers["x-persona"]);
    if (secreto === null) throw new ErrorHttp(400, "persona_invalida", "falta la identidad de la persona o no es válida");
    const persona = huellaDe(secreto);
    const dispositivo = request.dispositivo as NonNullable<FastifyRequest["dispositivo"]>;
    if (dep.personas.ligar(dispositivo.deviceId, persona, dep.ahora()) === "otra_persona") {
      throw new ErrorHttp(409, "persona_distinta", "este celular ya pertenece a otra persona");
    }
    return persona;
  };

  const viajesDe = (persona: string): ReadonlySet<string> => new Set(dep.personas.dispositivosActivosDe(persona).map((d) => d.tripId));

  app.put("/v1/asistente/persona", { onRequest: auth }, (request, reply) => {
    personaDelPedido(request);
    return reply.code(204).send();
  });

  app.get<{ Querystring: { antes?: string; limite?: string } }>("/v1/asistente/mensajes", { onRequest: auth, schema: { querystring: CONSULTA_DEL_HISTORIAL } }, async (request, reply) => {
    const persona = personaDelPedido(request);
    const limite = request.query.limite === undefined ? POR_PAGINA : Number(request.query.limite);
    if (limite < 1 || limite > MAX_LIMITE) throw new ErrorHttp(400, "formato_invalido", `limite: debe estar entre 1 y ${MAX_LIMITE}`);
    const antes = request.query.antes === undefined ? null : Number(request.query.antes);
    try {
      const historial = await dep.cliente.historial(persona, antes, limite, cierreDe(reply));
      return dep.propuestas === undefined ? historial : { ...historial, propuestas: dep.propuestas.deMensajes(persona, historial.mensajes.map((m) => m.id_cliente), viajesDe(persona)) };
    } catch (e) {
      throw aErrorHttp(e, reply);
    }
  });

  app.delete("/v1/asistente/chat", { onRequest: auth }, async (request, reply) => {
    const persona = personaDelPedido(request);
    try {
      await dep.cliente.borrar(persona, cierreDe(reply));
      dep.propuestas?.borrarDe(persona);
    } catch (e) {
      throw aErrorHttp(e, reply);
    }
    return reply.code(204).send();
  });

  app.post<{ Params: { id: string }; Body: { estado: "confirmada" | "cancelada" } }>(
    "/v1/asistente/propuestas/:id",
    { onRequest: auth, schema: { body: CUERPO_DE_LA_DECISION } },
    (request, reply) => {
      const persona = personaDelPedido(request);
      const r = dep.propuestas?.decidir(persona, request.params.id, request.body.estado) ?? "no_existe";
      if (r === "no_existe") throw new ErrorHttp(404, "propuesta_no_existe", "esa propuesta no existe");
      if (r === "ya_decidida") throw new ErrorHttp(409, "propuesta_ya_decidida", "esa propuesta ya no está esperando");
      return reply.code(204).send();
    },
  );

  app.post<{ Body: MensajeAlAsistente }>("/v1/asistente/mensajes", { onRequest: auth, schema: { body: CUERPO_DEL_MENSAJE } }, async (request, reply) => {
    const persona = personaDelPedido(request);
    let mensaje = request.body;
    if (mensaje.texto.trim() === "") throw new ErrorHttp(400, "formato_invalido", "texto: no puede estar vacío");
    if (mensaje.datos !== undefined && JSON.stringify(mensaje.datos).length > MAX_DATOS) throw new ErrorHttp(400, "formato_invalido", "datos: es demasiado largo");

    const turno = dep.propuestas?.abrirTurno(persona, mensaje.id_cliente);
    // lo que se decidió sobre lo propuesto antes: el asistente lo sabe sin que haya que contestarle nada
    mensaje = conLoDecidido(mensaje, dep.propuestas?.paraElAsistente(persona, mensaje.id_cliente, viajesDe(persona)) ?? []);

    // si el celular se va mientras se espera al servicio, se deja de esperar; el servicio igual termina y guarda su respuesta
    const inicioDelPedido = dep.ahora();
    const control = new AbortController();
    activas.add(control);
    const raw = reply.raw;
    raw.once("close", () => control.abort());
    let eventos: AsyncIterable<EventoDeRespuesta>;
    try {
      try {
        eventos = await dep.cliente.enviar(persona, mensaje, control.signal);
      } catch (e) {
        // el servicio perdió lo publicado (por ejemplo, se rotaron sus claves): se publica de nuevo y se intenta una sola vez más
        if (!(e instanceof ErrorDelAsistente && e.sinConfiguracion && (await dep.publicar()))) throw e;
        eventos = await dep.cliente.enviar(persona, mensaje, control.signal);
      }
    } catch (e) {
      turno?.rechazado();
      activas.delete(control);
      // el celular se fue mientras se esperaba: el corte llega como un error de la conexión, pero no es una falla del servidor
      if (control.signal.aborted) {
        request.registro.info("asistente_mensaje", { resultado: "cortado", ms: dep.ahora() - inicioDelPedido });
        return;
      }
      throw aErrorHttp(e, reply);
    }
    turno?.aceptado();
    if (raw.destroyed) {
      activas.delete(control);
      request.registro.info("asistente_mensaje", { resultado: "cortado", ms: dep.ahora() - inicioDelPedido });
      return;
    }

    // desde acá la respuesta no termina sola: se toma el control del socket y un fallo ya no puede ser un error HTTP
    void reply.hijack();
    raw.on("error", () => raw.destroy());
    raw.writeHead(200, { "content-type": "text/event-stream", "cache-control": "no-store, no-transform", "x-accel-buffering": "no", connection: "keep-alive" });
    const inicio = dep.ahora();
    let resultado: "fin" | "error" | "cortado" = "cortado";
    let codigo: string | undefined;
    try {
      for await (const evento of eventos) {
        // la tarjeta va antes del texto que la comenta
        for (const propuesta of dep.propuestas?.avisos(persona) ?? []) await escribirYEsperar(raw, aSse({ tipo: "propuesta", propuesta }));
        if (!(await escribirYEsperar(raw, aSse(evento)))) break;
        if (evento.tipo === "fin") {
          resultado = "fin";
          break;
        }
        if (evento.tipo === "error") {
          resultado = "error";
          codigo = evento.codigo;
          break;
        }
      }
    } catch {
      // el servicio dejó de mandar a mitad de la respuesta: el celular puede reintentar con el mismo id
      resultado = "error";
      codigo = "asistente_no_disponible";
      await escribirYEsperar(raw, aSse({ tipo: "error", codigo: "asistente_no_disponible" }));
    } finally {
      activas.delete(control);
      control.abort();
      if (!raw.destroyed) {
        // el socket se toma antes: al terminar la respuesta Node lo suelta de `raw`
        const socket = raw.socket;
        raw.end();
        // al apagar, la conexión no se deja inactiva esperando otro pedido: se cierra apenas sale lo último que se escribió
        if (apagando) raw.once("finish", () => socket?.destroy());
      }
      // nunca el texto de la conversación: solo cómo terminó y cuánto tardó
      request.registro.info("asistente_mensaje", { resultado, ms: dep.ahora() - inicio, ...(codigo === undefined ? {} : { motivo: codigo }) });
    }
  });
}

/** Una señal que se corta si el celular se va. */
function cierreDe(reply: FastifyReply): AbortSignal {
  const control = new AbortController();
  reply.raw.once("close", () => control.abort());
  return control.signal;
}
