// Escribir el chat del asistente sobre el socket, de a eventos SSE. A diferencia del canal en vivo, acá nada se descarta: cada
// evento es parte del texto, así que con el socket lleno se espera a que se vacíe, y un cliente que no lee se corta.

import type { EventoDeRespuesta } from "../../dominio/asistente/cliente.js";

/** Lo que se usa de la respuesta cruda de Node. */
export interface SalidaDeFlujo {
  write(texto: string): boolean;
  once(evento: "drain" | "close", escuchar: () => void): unknown;
  off(evento: "drain" | "close", escuchar: () => void): unknown;
  destroy(): void;
  readonly destroyed: boolean;
}

/** Cuánto se espera a que un cliente vacíe el socket antes de darlo por perdido. */
export const PLAZO_DE_VACIADO_MS = 15_000;

export function aSse(evento: EventoDeRespuesta): string {
  switch (evento.tipo) {
    case "texto":
      return `event: texto\ndata: ${JSON.stringify({ parte: evento.parte })}\n\n`;
    case "herramienta":
      return `event: herramienta\ndata: ${JSON.stringify({ nombre: evento.nombre })}\n\n`;
    case "fin":
      return `event: fin\ndata: ${JSON.stringify({ orden: evento.orden })}\n\n`;
    case "error":
      return `event: error\ndata: ${JSON.stringify({ codigo: evento.codigo })}\n\n`;
    case "propuesta":
      return `event: propuesta\ndata: ${JSON.stringify(evento.propuesta)}\n\n`;
    case "latido":
      return ":\n\n";
  }
}

/** Escribe y, si el socket quedó lleno, espera a que se vacíe. Devuelve `false` si el cliente ya no está o no lee. */
export async function escribirYEsperar(salida: SalidaDeFlujo, texto: string, plazoMs = PLAZO_DE_VACIADO_MS): Promise<boolean> {
  if (salida.destroyed) return false;
  if (salida.write(texto)) return true;
  return new Promise<boolean>((resolver) => {
    const terminar = (valor: boolean): void => {
      clearTimeout(reloj);
      salida.off("drain", alVaciar);
      salida.off("close", alCerrar);
      if (!valor) salida.destroy();
      resolver(valor);
    };
    const alVaciar = (): void => terminar(true);
    const alCerrar = (): void => terminar(false);
    const reloj = setTimeout(() => terminar(false), plazoMs);
    reloj.unref();
    salida.once("drain", alVaciar);
    salida.once("close", alCerrar);
  });
}
