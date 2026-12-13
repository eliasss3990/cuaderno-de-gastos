// Páginas de una lista: nunca se recorta en silencio, siempre se dice cuántos hay y si quedan más.

import type { Esquema } from "../tipos.js";

export const POR_PAGINA = 20;
export const MAX_POR_PAGINA = 30;
/** Cuánto pueden pesar las filas de una página: el resultado entero tiene un tope de 12.000 caracteres. */
export const TOPE_DE_FILAS = 10_500;

export const PARAMETROS_DE_PAGINA: Readonly<Record<string, Esquema>> = {
  limite: { type: "integer", minimum: 1, maximum: MAX_POR_PAGINA, description: `Cuántos por página (por defecto ${POR_PAGINA}).` },
  pagina: { type: "integer", minimum: 1, description: "Número de página, desde 1 (por defecto 1)." },
};

export interface Pagina<F> {
  readonly items: readonly F[];
  readonly resumen: { readonly total_encontrados: number; readonly mostrados: number; readonly pagina: number; readonly hay_mas: boolean };
}

/** Una página tiene hasta `limite` filas, o menos si pesan mucho: se arman en orden para que ninguna se saltee. */
export function paginar<T, F>(items: readonly T[], parametros: Readonly<Record<string, unknown>>, fila: (item: T) => F): Pagina<F> {
  const limite = typeof parametros["limite"] === "number" ? parametros["limite"] : POR_PAGINA;
  const pedida = typeof parametros["pagina"] === "number" ? parametros["pagina"] : 1;
  let desde = 0;
  let filas: F[] = [];
  for (let pagina = 1; pagina <= pedida && desde < items.length; pagina++) {
    filas = [];
    let peso = 0;
    while (filas.length < limite && desde < items.length) {
      const f = fila(items[desde] as T);
      peso += JSON.stringify(f).length + 1;
      if (peso > TOPE_DE_FILAS && filas.length > 0) break;
      filas.push(f);
      desde += 1;
    }
    if (pagina < pedida && desde >= items.length) filas = [];
  }
  return { items: filas, resumen: { total_encontrados: items.length, mostrados: filas.length, pagina: pedida, hay_mas: desde < items.length } };
}
