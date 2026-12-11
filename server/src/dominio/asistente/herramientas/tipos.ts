// Lo que es una herramienta del asistente: una consulta de solo lectura con su descripción, sus parámetros y su función pura.

import type { HerramientaPublicada } from "../cliente.js";
import type { VistaDelViaje } from "../vista.js";

export type Esquema = { readonly [clave: string]: unknown };

/** Todo lo que una herramienta puede saber del pedido: quién pregunta (por sus viajes) y qué hora es. Nunca más que eso. */
export interface ContextoDeHerramienta {
  /** El reloj del servidor: «hoy» y los días transcurridos salen de acá, nunca del celular. */
  readonly ahora: number;
  /** Los viajes de la persona que pregunta; una herramienta no puede ver ninguno más. */
  readonly viajes: readonly string[];
  readonly vista: (tripId: string) => VistaDelViaje | null;
}

/** `resultado` le llega al asistente tal cual; `error` también, en palabras que pueda usar para corregir el pedido o explicárselo a la persona. */
export type RespuestaDeHerramienta = { readonly resultado: unknown } | { readonly error: string };

export interface HerramientaDelAsistente {
  readonly definicion: HerramientaPublicada;
  /** Los parámetros ya pasaron la validación del esquema de `definicion`. */
  ejecutar(parametros: Readonly<Record<string, unknown>>, contexto: ContextoDeHerramienta): RespuestaDeHerramienta;
}
