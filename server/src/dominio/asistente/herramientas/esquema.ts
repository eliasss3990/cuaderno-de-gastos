// Validación de los parámetros de una herramienta contra su esquema. Los arma el asistente a partir de lo que escribe la persona: se tratan como cualquier dato de afuera.
// Entiende solo lo que las herramientas usan (tipos, enumerados, límites, patrones, obligatorios y sin campos de más).

import type { Esquema } from "./tipos.js";

const esObjeto = (v: unknown): v is Record<string, unknown> => typeof v === "object" && v !== null && !Array.isArray(v);
const texto = (v: unknown): string => (typeof v === "string" ? v : JSON.stringify(v));

/** `null` si el valor cumple el esquema; si no, el primer problema, con la ruta del campo y sin repetir el valor entero. */
export function validarEsquema(esquema: Esquema, valor: unknown, ruta = ""): string | null {
  const donde = ruta === "" ? "parámetros" : ruta;
  const tipo = esquema["type"];
  if (tipo === "object") {
    if (!esObjeto(valor)) return `${donde}: tiene que ser un objeto`;
    const propiedades = (esObjeto(esquema["properties"]) ? esquema["properties"] : {}) as Record<string, Esquema>;
    for (const requerido of Array.isArray(esquema["required"]) ? (esquema["required"] as string[]) : []) {
      // propias, no heredadas: «toString» o «constructor» no cuentan como presentes
      if (!Object.hasOwn(valor, requerido) || valor[requerido] === undefined) return `${ruta === "" ? requerido : `${ruta}.${requerido}`}: falta`;
    }
    for (const [clave, v] of Object.entries(valor)) {
      const hijo = Object.hasOwn(propiedades, clave) ? propiedades[clave] : undefined;
      const rutaHija = ruta === "" ? clave : `${ruta}.${clave}`;
      if (hijo === undefined) {
        if (esquema["additionalProperties"] === false) return `${rutaHija}: no existe ese parámetro`;
        continue;
      }
      const problema = validarEsquema(hijo, v, rutaHija);
      if (problema !== null) return problema;
    }
    return null;
  }
  if (Array.isArray(esquema["enum"]) && !(esquema["enum"] as unknown[]).includes(valor)) {
    return `${donde}: tiene que ser uno de ${(esquema["enum"] as unknown[]).map(texto).join(", ")}`;
  }
  switch (tipo) {
    case "string": {
      if (typeof valor !== "string") return `${donde}: tiene que ser un texto`;
      if (typeof esquema["minLength"] === "number" && valor.length < esquema["minLength"]) return `${donde}: es demasiado corto`;
      if (typeof esquema["maxLength"] === "number" && valor.length > esquema["maxLength"]) return `${donde}: es demasiado largo`;
      if (typeof esquema["pattern"] === "string" && !new RegExp(esquema["pattern"], "u").test(valor)) return `${donde}: no tiene el formato esperado`;
      return null;
    }
    case "integer":
    case "number": {
      if (typeof valor !== "number" || !Number.isFinite(valor)) return `${donde}: tiene que ser un número`;
      if (tipo === "integer" && !Number.isInteger(valor)) return `${donde}: tiene que ser un número entero`;
      if (typeof esquema["minimum"] === "number" && valor < esquema["minimum"]) return `${donde}: tiene que ser al menos ${esquema["minimum"]}`;
      if (typeof esquema["maximum"] === "number" && valor > esquema["maximum"]) return `${donde}: tiene que ser como mucho ${esquema["maximum"]}`;
      return null;
    }
    case "boolean":
      return typeof valor === "boolean" ? null : `${donde}: tiene que ser verdadero o falso`;
    case "array": {
      if (!Array.isArray(valor)) return `${donde}: tiene que ser una lista`;
      if (typeof esquema["maxItems"] === "number" && valor.length > esquema["maxItems"]) return `${donde}: tiene demasiados elementos`;
      if (esObjeto(esquema["items"])) {
        for (let i = 0; i < valor.length; i++) {
          const problema = validarEsquema(esquema["items"] as Esquema, valor[i], `${donde}[${i}]`);
          if (problema !== null) return problema;
        }
      }
      return null;
    }
    default:
      return null;
  }
}
