// La ruta a la que llama el servicio del asistente para consultar datos. No es de internet: solo se alcanza por la red interna, y
// además exige el secreto. Cada pedido dice de qué persona es, y la herramienta nunca ve un viaje que no sea de ella.

import { createHash, timingSafeEqual } from "node:crypto";
import type { FastifyInstance } from "fastify";
import type { RegistroDeHerramientas } from "../../dominio/asistente/herramientas/registro.js";
import type { Interruptor, RepositorioDePersonas } from "../../dominio/asistente/persona.js";
import type { ServicioDePropuestas } from "../../dominio/asistente/propuestas.js";
import type { LectorDeViajes } from "../../dominio/asistente/vista.js";
import { ErrorDeServicio } from "../../dominio/identidad/servicioIdentidad.js";
import { leerToken } from "../autenticacion.js";

export interface DependenciasInternas {
  readonly secreto: string;
  readonly herramientas: RegistroDeHerramientas;
  readonly lector: LectorDeViajes;
  readonly personas: RepositorioDePersonas;
  readonly interruptor: Interruptor;
  readonly ahora: () => number;
  readonly propuestas?: ServicioDePropuestas;
}

const PERSONA = /^[0-9a-f]{64}$/;

// `parametros` no se valida acá: lo arma el asistente, y si viene mal es un error que tiene que poder leer, no un rechazo del pedido
const CUERPO = {
  type: "object",
  required: ["usuario", "herramienta"],
  properties: {
    usuario: { type: "string", maxLength: 200 },
    id_turno: { type: "string", maxLength: 200 },
    id_llamada: { type: "string", maxLength: 200 },
    herramienta: { type: "string", maxLength: 100 },
  },
} as const;

/** Lo que agrega un proxy a lo que reenvía: el servicio de atrás llama directo, así que si estas cabeceras están, el pedido vino de internet. */
const CABECERAS_DE_PROXY = ["x-real-ip", "x-forwarded-for", "x-forwarded-host", "cf-connecting-ip", "forwarded"] as const;

/** Compara sin que el tiempo delate cuántos caracteres coinciden. El secreto esperado nunca es vacío: se exige al leerlo (20 caracteres o más). */
function mismoSecreto(recibido: string | undefined, esperado: string): boolean {
  const huella = (t: string): Buffer => createHash("sha256").update(t).digest();
  return timingSafeEqual(huella(recibido ?? ""), huella(esperado));
}

export function rutaInterna(app: FastifyInstance, dep: DependenciasInternas): void {
  app.post<{ Body: { usuario: string; herramienta: string; parametros?: unknown } }>(
    "/interno/asistente/herramientas",
    {
      // antes de leer el cuerpo: si pasó por un proxy, esta ruta no existe; y sin el secreto, nada se procesa
      onRequest: (request, _reply, hecho) => {
        if (CABECERAS_DE_PROXY.some((c) => request.headers[c] !== undefined)) return hecho(new ErrorDeServicio("no_existe", "no existe"));
        hecho(mismoSecreto(leerToken(request), dep.secreto) ? undefined : new ErrorDeServicio("no_autorizado", "no autorizado"));
      },
      schema: { body: CUERPO },
    },
    (request) => {
      const { usuario, herramienta, parametros } = request.body;
      // lo que sigue son problemas del pedido del asistente, no del servidor: se le cuentan para que corrija o lo explique
      if (!dep.interruptor.activo()) return { error: "El asistente está apagado." };
      const valor = parametros ?? {};
      if (typeof valor !== "object" || Array.isArray(valor)) return { error: "Los parámetros tienen que ser un objeto." };
      if (!PERSONA.test(usuario)) return { error: "No se pudo identificar a la persona." };
      const viajes = [...new Set(dep.personas.dispositivosActivosDe(usuario).map((d) => d.tripId))];
      const inicio = dep.ahora();
      const respuesta = dep.herramientas.ejecutar(herramienta, valor, { ahora: inicio, viajes, vista: (id) => dep.lector.vista(id), detalle: (id) => dep.lector.detalle(id), operacionesDelGasto: (viaje, gasto) => dep.lector.operacionesDelGasto(viaje, gasto), proponer: (nueva) => dep.propuestas !== undefined && dep.propuestas.crear(usuario, nueva) !== null });
      // solo el nombre de la herramienta y cómo salió: nunca los parámetros ni lo que devolvió
      request.registro.info("asistente_herramienta", { herramienta: dep.herramientas.nombres().includes(herramienta) ? herramienta : "desconocida", resultado: "error" in respuesta ? "error" : "ok", ms: dep.ahora() - inicio });
      return respuesta;
    },
  );
}
