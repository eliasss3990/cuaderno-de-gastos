// Lo que el servidor y la administración leen igual del disco: el nombre de la base, el archivo del pepper y los secretos del asistente.
// Módulo chico a propósito: la administración lo importa sin cargar la API.

import { readFileSync } from "node:fs";
import { fileURLToPath } from "node:url";
import { ErrorDeConfiguracion } from "./configuracion.js";
import { leerPepper } from "./dominio/identidad/credenciales.js";

export const NOMBRE_DE_LA_BASE = "cuaderno.db";

/** Las instrucciones del asistente: un archivo del repositorio que viaja en la imagen junto al código compilado. */
export function leerLasInstrucciones(): string {
  const archivo = fileURLToPath(new URL("../asistente/instrucciones.md", import.meta.url));
  let contenido: string;
  try {
    contenido = readFileSync(archivo, "utf8");
  } catch (e) {
    throw new ErrorDeConfiguracion(`no se pueden leer las instrucciones del asistente (${archivo}): ${(e as NodeJS.ErrnoException).code ?? "error"}`);
  }
  if (contenido.trim() === "") throw new ErrorDeConfiguracion(`las instrucciones del asistente están vacías (${archivo})`);
  return contenido;
}

/** Un secreto del asistente: una sola palabra de 20 a 512 caracteres sin espacios. */
const SECRETO_DEL_ASISTENTE = /^\S{20,512}$/;

/** Lee un secreto del asistente de su archivo; los errores no muestran ni su contenido ni su largo. */
export function leerSecretoDelAsistente(archivo: string, nombre: string): string {
  let contenido: string;
  try {
    contenido = readFileSync(archivo, "utf8").trim();
  } catch (e) {
    throw new ErrorDeConfiguracion(`no se puede leer el archivo de ${nombre} (${archivo}): ${(e as NodeJS.ErrnoException).code ?? "error"}`);
  }
  if (!SECRETO_DEL_ASISTENTE.test(contenido)) throw new ErrorDeConfiguracion(`el archivo de ${nombre} no sirve (${archivo}): tiene que ser una sola palabra de 20 a 512 caracteres`);
  return contenido;
}

/** Lee y valida el archivo del pepper; los errores no muestran su contenido. */
export function leerElPepper(archivo: string): Uint8Array {
  let contenido: string;
  try {
    contenido = readFileSync(archivo, "utf8");
  } catch (e) {
    throw new ErrorDeConfiguracion(`no se puede leer el archivo del pepper (${archivo}): ${(e as NodeJS.ErrnoException).code ?? "error"}`);
  }
  try {
    return leerPepper(contenido);
  } catch (e) {
    throw new ErrorDeConfiguracion(`el archivo del pepper no sirve (${archivo}): ${(e as Error).message}`);
  }
}
