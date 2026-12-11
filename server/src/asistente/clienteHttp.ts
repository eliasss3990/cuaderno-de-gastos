// El cliente del servicio del asistente sobre HTTP. Las respuestas del chat llegan como SSE: se leen de a poco y nunca se
// guarda texto de la conversación acá. Los fallos de red salen como `asistente_no_disponible`, nunca con el detalle.

import {
  ErrorDelAsistente,
  traducirCodigo,
  type ClienteDelAsistente,
  type ConfiguracionPublicada,
  type EventoDeRespuesta,
  type HistorialDelChat,
  type MensajeAlAsistente,
  type MensajeDelChat,
} from "../dominio/asistente/cliente.js";

/** Un bloque de eventos más grande que esto sin terminar no es del servicio: se corta. */
export const MAX_BLOQUE_BYTES = 1024 * 1024;
/** Lo que se espera a que el servicio responda con sus cabeceras (después, la respuesta puede durar minutos). */
export const PLAZO_DE_CABECERAS_MS = 15_000;
const PLAZO_DE_PEDIDOS_CORTOS_MS = 15_000;
/** Una respuesta en curso sin ningún dato ni latido por tanto tiempo se da por perdida (el servicio manda latidos cada 15 s). */
export const PLAZO_DE_SILENCIO_MS = 45_000;
/** Lo más que dura una respuesta entera, latidos incluidos (el servicio corta sola a los 5 minutos). */
export const PLAZO_TOTAL_MS = 6 * 60_000;

const esObjeto = (v: unknown): v is Record<string, unknown> => typeof v === "object" && v !== null && !Array.isArray(v);

/**
 * Lee eventos SSE de un flujo de bytes, línea por línea: una línea vacía cierra el bloque. Cada trozo cuesta lo que mide, sin
 * volver a revisar lo anterior (un servicio que manda un byte por vez no puede volver cuadrática la lectura). Los comentarios
 * (`:`) son latidos. Un bloque ilegible o demasiado grande termina la respuesta con un error.
 */
export async function* leerEventos(flujo: AsyncIterable<Uint8Array>): AsyncGenerator<EventoDeRespuesta> {
  const decodificador = new TextDecoder();
  let parcial = ""; // la línea que todavía no terminó
  let lineas: string[] = []; // las líneas ya completas del bloque en curso
  let enLineas = 0; // lo que miden esas líneas
  let terminal = false;
  const procesar = function* (bloque: readonly string[]): Generator<EventoDeRespuesta> {
    let nombre = "";
    const datos: string[] = [];
    let comentario = false;
    for (const linea of bloque) {
      if (linea.startsWith(":")) comentario = true;
      else if (linea.startsWith("event:")) nombre = linea.slice(6).trim();
      else if (linea.startsWith("data:")) datos.push(linea.slice(5));
    }
    if (nombre === "") {
      if (comentario) yield { tipo: "latido" };
      return;
    }
    let cuerpo: unknown;
    try {
      cuerpo = JSON.parse(datos.join("\n"));
    } catch {
      terminal = true;
      yield { tipo: "error", codigo: "error_interno" };
      return;
    }
    const d = esObjeto(cuerpo) ? cuerpo : {};
    if (nombre === "texto" && typeof d["parte"] === "string") yield { tipo: "texto", parte: d["parte"] };
    else if (nombre === "herramienta" && typeof d["nombre"] === "string") yield { tipo: "herramienta", nombre: d["nombre"] };
    else if (nombre === "fin" && typeof d["orden"] === "number") {
      terminal = true;
      yield { tipo: "fin", orden: d["orden"] };
    } else if (nombre === "error") {
      terminal = true;
      yield { tipo: "error", codigo: traducirCodigo(typeof d["codigo"] === "string" ? d["codigo"] : "") };
    }
    // un evento que no se conoce se ignora: el servicio puede sumar tipos nuevos
  };

  try {
    for await (const trozo of flujo) {
      const texto = decodificador.decode(trozo, { stream: true });
      // solo se mira el trozo nuevo: sumar al parcial es barato y recién al llegar un salto de línea se corta
      if (!texto.includes("\n")) {
        parcial += texto;
        if (enLineas + parcial.length > MAX_BLOQUE_BYTES) {
          yield { tipo: "error", codigo: "error_interno" };
          return;
        }
        continue;
      }
      const partes = (parcial + texto).split("\n");
      parcial = partes.pop() as string;
      for (const cruda of partes) {
        // un `\r` antes del salto es del fin de línea tipo Windows
        const linea = cruda.endsWith("\r") ? cruda.slice(0, -1) : cruda;
        if (linea !== "") {
          lineas.push(linea);
          enLineas += linea.length;
          continue;
        }
        const bloque = lineas;
        lineas = [];
        enLineas = 0;
        yield* procesar(bloque);
        if (terminal) return;
      }
      // un bloque que sigue creciendo sin cerrarse no es del servicio
      if (enLineas + parcial.length > MAX_BLOQUE_BYTES) {
        yield { tipo: "error", codigo: "error_interno" };
        return;
      }
    }
  } catch {
    // la conexión se cortó (alguien la cerró o dejó de responder): la respuesta quedó a medias
  }
  // la conexión se cerró sin `fin` ni `error`: la respuesta quedó a medias
  if (!terminal) yield { tipo: "error", codigo: "asistente_no_disponible" };
}

export interface OpcionesDelCliente {
  /** Dirección del servicio, sin barra final. */
  readonly url: string;
  readonly credencial: string;
  readonly pedir?: typeof fetch;
  readonly plazoDeCabecerasMs?: number;
  /** Cuánto se espera un dato o un latido durante una respuesta antes de darla por perdida. */
  readonly silencioMs?: number;
  /** Lo más que puede durar una respuesta. */
  readonly totalMs?: number;
}

export class ClienteHttpDelAsistente implements ClienteDelAsistente {
  private readonly pedir: typeof fetch;

  constructor(private readonly opciones: OpcionesDelCliente) {
    this.pedir = opciones.pedir ?? fetch;
  }

  async enviar(persona: string, mensaje: MensajeAlAsistente, senal: AbortSignal): Promise<AsyncIterable<EventoDeRespuesta>> {
    // quien vigila la respuesta puede cortarla (silencio o tope de duración) igual que quien llamó (se fue)
    const vigilante = new AbortController();
    const respuesta = await this.llamar("POST", `/v1/chats/${encodeURIComponent(persona)}/mensajes`, AbortSignal.any([senal, vigilante.signal]), mensaje, this.opciones.plazoDeCabecerasMs ?? PLAZO_DE_CABECERAS_MS);
    if (respuesta.status !== 200 || respuesta.body === null) throw await this.error(respuesta);
    return leerEventos(this.vigilado(respuesta.body, vigilante));
  }

  async historial(persona: string, antes: number | null, limite: number, senal: AbortSignal): Promise<HistorialDelChat> {
    const consulta = new URLSearchParams({ limite: String(limite), ...(antes === null ? {} : { antes: String(antes) }) });
    const respuesta = await this.llamar("GET", `/v1/chats/${encodeURIComponent(persona)}/mensajes?${consulta}`, senal, undefined, PLAZO_DE_PEDIDOS_CORTOS_MS);
    if (respuesta.status !== 200) throw await this.error(respuesta);
    return leerHistorial(await this.leerJson(respuesta));
  }

  async borrar(persona: string, senal: AbortSignal): Promise<void> {
    const respuesta = await this.llamar("DELETE", `/v1/chats/${encodeURIComponent(persona)}`, senal, undefined, PLAZO_DE_PEDIDOS_CORTOS_MS);
    if (respuesta.status !== 204) throw await this.error(respuesta);
  }

  async publicar(configuracion: ConfiguracionPublicada, senal: AbortSignal): Promise<void> {
    const respuesta = await this.llamar("PUT", "/v1/config", senal, configuracion, PLAZO_DE_PEDIDOS_CORTOS_MS);
    if (respuesta.status !== 204) throw await this.error(respuesta);
  }

  /**
   * Lee el cuerpo de la respuesta cortándolo si el servicio se calla o si dura demasiado. Los temporizadores arrancan al empezar a
   * leer y se limpian al terminar, también si se deja de leer a mitad.
   */
  private async *vigilado(cuerpo: ReadableStream<Uint8Array>, vigilante: AbortController): AsyncGenerator<Uint8Array> {
    const silencioMs = this.opciones.silencioMs ?? PLAZO_DE_SILENCIO_MS;
    const cortar = (motivo: string) => (): void => vigilante.abort(new Error(motivo));
    const total = setTimeout(cortar("tope"), this.opciones.totalMs ?? PLAZO_TOTAL_MS);
    let silencio = setTimeout(cortar("silencio"), silencioMs);
    try {
      for await (const trozo of cuerpo) {
        clearTimeout(silencio);
        silencio = setTimeout(cortar("silencio"), silencioMs);
        yield trozo;
      }
    } finally {
      clearTimeout(total);
      clearTimeout(silencio);
    }
  }

  /** Un pedido con su plazo para recibir las cabeceras; después de eso solo lo corta `senal` (el cuerpo de una respuesta larga se lee sin ese plazo). */
  private async llamar(metodo: string, ruta: string, senal: AbortSignal, cuerpo: unknown, plazoMs: number): Promise<Response> {
    const plazo = new AbortController();
    const reloj = setTimeout(() => plazo.abort(new Error("plazo")), plazoMs);
    try {
      return await this.pedir(`${this.opciones.url}${ruta}`, {
        method: metodo,
        headers: { authorization: `Bearer ${this.opciones.credencial}`, ...(cuerpo === undefined ? {} : { "content-type": "application/json" }) },
        ...(cuerpo === undefined ? {} : { body: JSON.stringify(cuerpo) }),
        // la señal de quien llamó queda enlazada mientras viva la respuesta; el plazo, solo hasta las cabeceras
        signal: AbortSignal.any([senal, plazo.signal]),
      });
    } catch (e) {
      // si la señal es de quien llamó (la app se fue), eso es lo que se informa; si no, el servicio no respondió
      if (senal.aborted) throw e;
      throw new ErrorDelAsistente("asistente_no_disponible");
    } finally {
      clearTimeout(reloj);
    }
  }

  private async leerJson(respuesta: Response): Promise<unknown> {
    try {
      return await respuesta.json();
    } catch {
      throw new ErrorDelAsistente("error_interno");
    }
  }

  private async error(respuesta: Response): Promise<ErrorDelAsistente> {
    let codigo = "";
    try {
      const cuerpo: unknown = await respuesta.json();
      if (esObjeto(cuerpo) && typeof cuerpo["codigo"] === "string") codigo = cuerpo["codigo"];
    } catch {
      // sin cuerpo legible: se decide por el estado
    }
    // un 5xx sin código propio es del servicio de atrás: para la app, no está disponible
    if (codigo === "" && respuesta.status >= 500) return new ErrorDelAsistente("asistente_no_disponible");
    return new ErrorDelAsistente(traducirCodigo(codigo), codigo === "sin_configuracion");
  }
}

function leerHistorial(cuerpo: unknown): HistorialDelChat {
  if (!esObjeto(cuerpo) || typeof cuerpo["respondiendo"] !== "boolean" || !Array.isArray(cuerpo["mensajes"])) throw new ErrorDelAsistente("error_interno");
  const mensajes: MensajeDelChat[] = [];
  for (const m of cuerpo["mensajes"] as unknown[]) {
    if (
      !esObjeto(m) ||
      typeof m["orden"] !== "number" ||
      typeof m["id_cliente"] !== "string" ||
      (m["rol"] !== "usuario" && m["rol"] !== "asistente") ||
      typeof m["texto"] !== "string" ||
      (m["estado"] !== "en_curso" && m["estado"] !== "completo" && m["estado"] !== "fallido") ||
      typeof m["creado_en"] !== "number"
    ) {
      throw new ErrorDelAsistente("error_interno");
    }
    mensajes.push({ orden: m["orden"], id_cliente: m["id_cliente"], rol: m["rol"], texto: m["texto"], estado: m["estado"], creado_en: m["creado_en"] });
  }
  return { respondiendo: cuerpo["respondiendo"], mensajes };
}
