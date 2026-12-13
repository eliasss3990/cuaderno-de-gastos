// Cómo la app compara textos. Son dos reglas distintas y se repiten tal cual: la búsqueda por texto y «el mismo lugar».

const MARCAS = /\p{Mn}/gu;
const MARCAS_SEGUIDAS = /\p{Mn}+/gu;
const ESPACIOS = /[\s ]+/gu;

/** `Busqueda.normalizar` de la app: minúsculas y después sin marcas (tildes). */
export const normalizarBusqueda = (texto: string): string => texto.toLowerCase().normalize("NFD").replace(MARCAS, "");

/** `Lugares.normalizar` de la app: sin marcas, los espacios (también los duros) colapsados, recortado y en minúsculas. */
export const normalizarLugar = (texto: string): string => texto.normalize("NFD").replace(MARCAS_SEGUIDAS, "").replace(ESPACIOS, " ").trim().toLowerCase();

/** Cuántas letras distintas hay como mucho entre dos palabras (1: una de más, de menos o cambiada). */
export function aProximadamente(a: string, b: string): boolean {
  if (a === b) return true;
  let i = 0;
  while (i < a.length && i < b.length && a[i] === b[i]) i++;
  if (a.length === b.length) return a.slice(i + 1) === b.slice(i + 1);
  return a.length > b.length ? a.slice(i + 1) === b.slice(i) : b.slice(i + 1) === a.slice(i);
}
