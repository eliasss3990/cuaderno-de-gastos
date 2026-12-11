// La persona del asistente: quien habla con él, a través de todos sus viajes. El celular genera un secreto al instalarse y lo
// manda en cada pedido; el servidor solo guarda su huella, que es también el nombre del chat.

import { createHash } from "node:crypto";

/** 32 bytes aleatorios en base64 de URL, sin relleno. */
const SECRETO = /^[A-Za-z0-9_-]{43}$/;

/** El secreto de la cabecera, o `null` si falta, viene repetido o no tiene la forma esperada. */
export function leerSecretoDePersona(valor: string | readonly string[] | undefined): string | null {
  return typeof valor === "string" && SECRETO.test(valor) ? valor : null;
}

/**
 * La huella del secreto (64 hexadecimales). Sin pepper a propósito: el secreto es aleatorio de 256 bits y atar la persona al pepper
 * dejaría sin chat a todos si alguna vez se lo reemplaza. La etiqueta separa esta huella de cualquier otra del servidor.
 */
export function personaDe(secreto: string): string {
  return createHash("sha256").update(`persona\0${secreto}`).digest("hex");
}

export type ResultadoDeLigar = "ligado" | "ya_ligado" | "otra_persona";

export interface DispositivoDeUnaPersona {
  readonly deviceId: string;
  readonly tripId: string;
  readonly memberId: string;
}

/** Qué dispositivos son de qué persona. */
export interface RepositorioDePersonas {
  /** Un dispositivo es de una sola persona: la primera que lo liga. */
  ligar(deviceId: string, persona: string, ahoraMs: number): ResultadoDeLigar;
  personaDe(deviceId: string): string | undefined;
  /** Los dispositivos activos (no revocados) de esa persona, uno por viaje como mucho, en orden de alta. */
  dispositivosActivosDe(persona: string): DispositivoDeUnaPersona[];
}

/** El interruptor del asistente: uno solo para todo el servidor, apagado por defecto. */
export interface Interruptor {
  activo(): boolean;
  fijar(encendido: boolean): void;
}
