// Lo que comparten las herramientas: elegir el viaje (siempre explícito) y dar los montos ya formateados.

import { formatear } from "../../base/dinero.js";
import type { MonedaDelViaje, VistaDelViaje } from "../vista.js";
import type { ContextoDeHerramienta, Esquema } from "./tipos.js";

/** El parámetro `viaje`: el id que devuelve `listar_viajes`. Nunca se adivina: sin él, la herramienta pide que se pregunte. */
export const PARAMETRO_VIAJE: Esquema = {
  type: "string",
  minLength: 1,
  maxLength: 100,
  description: "Id del viaje (el que devuelve listar_viajes). Es obligatorio: si no sabés de qué viaje habla la persona, preguntale.",
};

const NO_ES_DE_ELLA = "No hay un viaje con ese id entre los de esta persona. Usá listar_viajes para ver los que tiene.";

/** El viaje pedido, solo si es de la persona que pregunta; si no existe o es de otra, el mismo mensaje (no revela cuál). */
export function viajeDe(parametros: Readonly<Record<string, unknown>>, contexto: ContextoDeHerramienta): { readonly vista: VistaDelViaje } | { readonly error: string } {
  const id = parametros["viaje"];
  if (typeof id !== "string" || !contexto.viajes.includes(id)) return { error: NO_ES_DE_ELLA };
  const vista = contexto.vista(id);
  return vista === null ? { error: NO_ES_DE_ELLA } : { vista };
}

/** Un monto como lo ve la persona: el entero en la unidad menor, la moneda y el texto formateado (`₲ 1.250.000`, `R$ 83,50`). */
export function dinero(minor: number, moneda: Pick<MonedaDelViaje, "codigo" | "simbolo" | "decimales">): { monto_minor: number; moneda: string; texto: string } {
  return { monto_minor: minor, moneda: moneda.codigo, texto: formatear(minor, moneda) };
}
