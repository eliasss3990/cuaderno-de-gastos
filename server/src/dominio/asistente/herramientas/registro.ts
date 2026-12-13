// El registro de herramientas: la única fuente de lo que se publica, de la validación de los parámetros y de la ejecución.

import type { HerramientaPublicada } from "../cliente.js";
import { validarEsquema } from "./esquema.js";
import type { ContextoDeHerramienta, HerramientaDelAsistente, RespuestaDeHerramienta } from "./tipos.js";

/** Lo que acepta el servicio por app; con más, no se publica. */
export const MAX_HERRAMIENTAS = 32;
const NOMBRE = /^[a-z][a-z0-9_]{0,53}$/;
/** Más que esto no se le manda al asistente: se le pide que consulte menos datos en vez de recortar en silencio. */
export const MAX_RESULTADO = 12_000;

export class RegistroDeHerramientas {
  private readonly porNombre = new Map<string, HerramientaDelAsistente>();

  constructor(herramientas: readonly HerramientaDelAsistente[]) {
    if (herramientas.length > MAX_HERRAMIENTAS) throw new RangeError(`hay más de ${MAX_HERRAMIENTAS} herramientas`);
    for (const h of herramientas) {
      const { nombre, descripcion, parametros } = h.definicion;
      if (!NOMBRE.test(nombre)) throw new RangeError(`el nombre de la herramienta no es válido: ${nombre}`);
      if (this.porNombre.has(nombre)) throw new RangeError(`la herramienta está repetida: ${nombre}`);
      if (descripcion.trim() === "") throw new RangeError(`la herramienta ${nombre} no tiene descripción`);
      if (parametros["type"] !== "object") throw new RangeError(`los parámetros de ${nombre} tienen que ser un objeto`);
      this.porNombre.set(nombre, h);
    }
  }

  /** Lo que se publica al servicio, en el orden en que se registraron. */
  definiciones(): HerramientaPublicada[] {
    return [...this.porNombre.values()].map((h) => h.definicion);
  }

  nombres(): string[] {
    return [...this.porNombre.keys()];
  }

  ejecutar(nombre: string, parametros: unknown, contexto: ContextoDeHerramienta): RespuestaDeHerramienta {
    const herramienta = this.porNombre.get(nombre);
    if (herramienta === undefined) return { error: `No existe la herramienta ${nombre.slice(0, 60)}. Las que hay son: ${this.nombres().join(", ")}.` };
    const problema = validarEsquema(herramienta.definicion.parametros, parametros ?? {});
    if (problema !== null) {
      // la pista es para cuando el viaje falta o está mal, no para un parámetro «viaje» que la herramienta ni tiene
      const pista = problema.startsWith("viaje:") && !problema.includes("no existe ese parámetro") ? " Si no sabés el id del viaje, usá listar_viajes y, si hay duda, preguntale a la persona de cuál habla." : "";
      return { error: `Parámetros inválidos: ${problema}.${pista}` };
    }
    let respuesta: RespuestaDeHerramienta;
    try {
      respuesta = herramienta.ejecutar((parametros ?? {}) as Record<string, unknown>, contexto);
    } catch {
      // un fallo propio nunca se cuenta: el asistente recibe un mensaje neutro y el detalle queda en el registro de quien llama
      return { error: "No pude consultar eso ahora." };
    }
    if ("resultado" in respuesta && JSON.stringify(respuesta.resultado).length > MAX_RESULTADO) {
      return { error: "El resultado es demasiado grande. Pedí menos datos: acotá por fechas, por moneda o por categoría." };
    }
    return respuesta;
  }
}
