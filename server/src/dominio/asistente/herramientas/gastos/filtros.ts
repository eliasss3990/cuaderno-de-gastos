// Los filtros que comparten las herramientas de gastos, y cómo se elige el viaje (uno, o «todos» donde se permite).

import type { ContextoDeHerramienta, Esquema } from "../tipos.js";
import type { DetalleDelViaje, GastoVisto } from "../../vista.js";
import { PARAMETRO_VIAJE, viajeDe } from "../comun.js";
import { categoriaDe, METODOS_DE_PAGO, monedaDe, integrantesALaVista, apodoConSituacion } from "./formato.js";
import { metrosEntre, puntoDe, type Punto } from "./distancia.js";
import { aProximadamente, normalizarBusqueda, normalizarLugar } from "./texto.js";

export type Etapa = "viaje" | "preparacion" | "ambas";
export type Coincidencia = "exacta" | "parcial" | "aproximada";

const DIA = { type: "string", pattern: "^\\d{4}-\\d{2}-\\d{2}$" } as const;

export const PARAMETRO_VIAJE_O_TODOS: Esquema = { ...PARAMETRO_VIAJE, description: "Id del viaje o «todos»." };

/** Los filtros, todos opcionales. Los montos se dan en la moneda de siempre (80 es R$ 80,00) y piden `moneda`. Descripciones cortas: se mandan en cada mensaje. */
export const PARAMETROS_DE_FILTRO: Readonly<Record<string, Esquema>> = {
  desde: { ...DIA, description: "AAAA-MM-DD." },
  hasta: { ...DIA, description: "Incluido." },
  moneda: { type: "string", minLength: 2, maxLength: 8, description: "PYG, BRL…" },
  categoria: { type: "string", minLength: 1, maxLength: 100 },
  integrante: { type: "string", minLength: 1, maxLength: 100, description: "Quién lo cargó." },
  metodo_pago: { type: "string", enum: METODOS_DE_PAGO, description: "TRANSFERENCIA incluye QR." },
  lugar: { type: "string", minLength: 1, maxLength: 200, description: "Parte del nombre del local." },
  texto: { type: "string", minLength: 1, maxLength: 200, description: "Palabras de concepto, lugar, nota o categoría." },
  monto_min: { type: "number", minimum: 0, description: "Con moneda; 80 es 80." },
  monto_max: { type: "number", minimum: 0 },
  monto_aprox: { type: "number", minimum: 0, description: "±10 %." },
  etapa: { type: "string", enum: ["viaje", "preparacion", "ambas"], description: "preparacion: antes del inicio." },
};

export const RADIO_POR_DEFECTO_M = 1000;

/** «Cerca de»: un punto o un gasto de referencia. Van planos para que pesen poco. */
export const PARAMETROS_DE_CERCANIA: Readonly<Record<string, Esquema>> = {
  cerca_lat: { type: "number", minimum: -90, maximum: 90, description: "Con cerca_lon; punto aproximado." },
  cerca_lon: { type: "number", minimum: -180, maximum: 180 },
  cerca_del_gasto: { type: "string", minLength: 1, maxLength: 100, description: "Id de un gasto de referencia." },
  radio_m: { type: "integer", minimum: 50, maximum: 50000, description: "Metros (1000)." },
};

/** Los filtros que tiene sentido ofrecer en la papelera. */
export const FILTROS_DE_LA_PAPELERA: Readonly<Record<string, Esquema>> = Object.fromEntries(["desde", "hasta", "moneda", "categoria", "texto"].map((k) => [k, PARAMETROS_DE_FILTRO[k] as Esquema]));

/** Un gasto con el viaje del que salió. */
export interface Item {
  readonly g: GastoVisto;
  readonly d: DetalleDelViaje;
}

export interface ResultadoDeFiltrar {
  /** Del más reciente al más viejo; con una coincidencia parcial o aproximada, por parecido. */
  readonly items: readonly Item[];
  readonly coincidencia: Coincidencia | null;
  /** Se pidieron solo exactas, no hubo, pero sí algo parecido. */
  readonly hayParecidos: boolean;
  /** Con un filtro de cercanía: cuántos quedaron fuera por no tener ubicación. */
  readonly sinUbicacion?: number;
}

export interface OpcionesDeFiltro {
  readonly etapaPorDefecto: Etapa;
  readonly papelera: boolean;
  /** Para sumar: el texto tiene que coincidir entero; lo parecido no entra en una cuenta. */
  readonly soloExactas?: boolean;
}

const esTexto = (v: unknown): v is string => typeof v === "string";
const esNumero = (v: unknown): v is number => typeof v === "number";
export const esFecha = (v: string): boolean => {
  const ms = Date.parse(`${v}T00:00:00Z`);
  return !Number.isNaN(ms) && new Date(ms).toISOString().startsWith(v);
};

/** ¿Es de preparación? Antes de la fecha de inicio; sin fecha de inicio no hay preparación. */
export const enPreparacion = (g: GastoVisto, d: DetalleDelViaje): boolean => d.viaje.fechaInicio !== null && g.diaImputado < d.viaje.fechaInicio;

/** Elige el viaje (o todos, si se permite) y trae su detalle. */
export function elegirViajes(parametros: Readonly<Record<string, unknown>>, contexto: ContextoDeHerramienta, permiteTodos: boolean): { readonly detalles: readonly DetalleDelViaje[]; readonly todos: boolean } | { readonly error: string } {
  if (permiteTodos && parametros["viaje"] === "todos") {
    const detalles = contexto.viajes.map((id) => contexto.detalle(id)).filter((d): d is DetalleDelViaje => d !== null);
    return detalles.length === 0 ? { error: "La persona todavía no tiene viajes." } : { detalles, todos: true };
  }
  const r = viajeDe(parametros, contexto);
  if ("error" in r) return r;
  const detalle = contexto.detalle(r.vista.id);
  return detalle === null ? { error: "No pude leer los gastos de ese viaje." } : { detalles: [detalle], todos: false };
}

/**
 * Los ids de cada viaje que responden a lo pedido (por id o por nombre: puede haber dos con el mismo). Un viaje que no lo
 * tiene queda fuera; solo es un error si no lo tiene ninguno, y entonces se dice lo que sí hay.
 */
function elegidos(detalles: readonly DetalleDelViaje[], pedido: string, opciones: (d: DetalleDelViaje) => readonly { readonly id: string; readonly nombre: string; readonly alMostrar?: string }[], falta: string, hay: string): Map<DetalleDelViaje, Set<string>> | { readonly error: string } {
  const buscado = normalizarBusqueda(pedido);
  const salida = new Map<DetalleDelViaje, Set<string>>();
  for (const d of detalles) {
    const ids = opciones(d).filter((o) => o.id === pedido || normalizarBusqueda(o.nombre) === buscado || (o.alMostrar !== undefined && normalizarBusqueda(o.alMostrar) === buscado)).map((o) => o.id);
    if (ids.length > 0) salida.set(d, new Set(ids));
  }
  if (salida.size > 0) return salida;
  const todas = [...new Set(detalles.flatMap((d) => opciones(d).map((o) => o.alMostrar ?? o.nombre)))];
  return { error: `${falta} «${pedido.slice(0, 60)}». ${hay}: ${todas.join(", ")}.` };
}

/** Aplica los filtros a los gastos de uno o varios viajes; si algo de lo pedido no existe, lo dice en vez de devolver una lista vacía. */
export function filtrar(detalles: readonly DetalleDelViaje[], p: Readonly<Record<string, unknown>>, opciones: OpcionesDeFiltro): ResultadoDeFiltrar | { readonly error: string } {
  const desde = esTexto(p["desde"]) ? p["desde"] : null;
  const hasta = esTexto(p["hasta"]) ? p["hasta"] : null;
  if ((desde !== null && !esFecha(desde)) || (hasta !== null && !esFecha(hasta))) return { error: "Esa fecha no existe; va como AAAA-MM-DD." };
  if (desde !== null && hasta !== null && desde > hasta) return { error: "«desde» es posterior a «hasta»." };

  const etapa = (esTexto(p["etapa"]) ? p["etapa"] : opciones.etapaPorDefecto) as Etapa;
  let items: Item[] = detalles
    .flatMap((d) => d.gastos.map((g) => ({ g, d })))
    .filter(
      ({ g, d }) =>
        g.eliminado === opciones.papelera &&
        (etapa === "ambas" || enPreparacion(g, d) === (etapa === "preparacion")) &&
        (desde === null || g.diaImputado >= desde) &&
        (hasta === null || g.diaImputado <= hasta),
    )
    .sort((a, b) => b.g.cuandoOcurrio - a.g.cuandoOcurrio || a.g.id.localeCompare(b.g.id));

  const codigo = esTexto(p["moneda"]) ? p["moneda"].toUpperCase() : null;
  if (codigo !== null) {
    const hay = [...new Set(detalles.flatMap((d) => d.viaje.monedas.map((m) => m.codigo)))];
    if (!hay.includes(codigo)) return { error: `${detalles.length === 1 ? `El viaje «${detalles[0]?.viaje.nombre}» no tiene` : "Ningún viaje tiene"} la moneda ${codigo.slice(0, 8)}; tiene ${hay.join(", ")}.` };
    items = items.filter(({ g }) => g.moneda === codigo);
  }

  if (esTexto(p["categoria"])) {
    const e = elegidos(detalles, p["categoria"], (d) => d.categorias, "No hay una categoría", "Las que hay");
    if ("error" in e) return e;
    items = items.filter(({ g, d }) => e.get(d)?.has(g.categoriaId) === true);
  }

  if (esTexto(p["integrante"])) {
    const e = elegidos(detalles, p["integrante"], (d) => integrantesALaVista(d).map((i) => ({ id: i.id, nombre: i.apodo, alMostrar: apodoConSituacion(i) })), "No hay un integrante", "Los que hay");
    if ("error" in e) return e;
    items = items.filter(({ g, d }) => g.autor !== null && e.get(d)?.has(g.autor) === true);
  }

  if (esTexto(p["metodo_pago"])) items = items.filter(({ g }) => g.metodoPago === p["metodo_pago"]);

  if (esTexto(p["lugar"])) {
    const buscado = normalizarLugar(p["lugar"]);
    items = items.filter(({ g }) => g.lugar !== null && normalizarLugar(g.lugar).includes(buscado));
  }

  const [min, max, aprox] = [p["monto_min"], p["monto_max"], p["monto_aprox"]];
  if (esNumero(min) || esNumero(max) || esNumero(aprox)) {
    if (codigo === null) return { error: "Para filtrar por monto hace falta decir la moneda (monto_min, monto_max y monto_aprox van con «moneda»)." };
    items = items.filter(({ g, d }) => {
      const aMenor = (x: number): number => Math.round(x * 10 ** monedaDe(d, codigo).decimales);
      // del 90 % al 110 %, con enteros: multiplicar por 1,1 en flotante daría 110000,00000000001 y dejaría pasar un monto de más
      return (!esNumero(min) || g.montoMinor >= aMenor(min)) && (!esNumero(max) || g.montoMinor <= aMenor(max)) && (!esNumero(aprox) || (g.montoMinor * 10 >= aMenor(aprox) * 9 && g.montoMinor * 10 <= aMenor(aprox) * 11));
    });
  }

  const centro = centroPedido(detalles, p);
  if (centro !== null && "error" in centro) return centro;
  // el texto va primero: así «sin ubicación» cuenta solo los que además coinciden
  let r: ResultadoDeFiltrar = esTexto(p["texto"]) ? buscarPorTexto(items, p["texto"]) : { items, coincidencia: null, hayParecidos: false };
  if (centro !== null) {
    const radio = esNumero(p["radio_m"]) ? p["radio_m"] : RADIO_POR_DEFECTO_M;
    const conPunto = r.items.map((i) => ({ i, punto: puntoDe(i.g, i.d.viaje.zonaHoraria) }));
    const cerca = conPunto.filter((x) => x.punto !== null && metrosEntre(centro, x.punto) <= radio).map((x) => x.i);
    r = { ...r, items: cerca, sinUbicacion: conPunto.filter((x) => x.punto === null).length };
  }
  // para sumar, lo parecido no entra; y solo se avisa de los que además cumplen lo demás
  if (opciones.soloExactas === true && r.coincidencia !== null && r.coincidencia !== "exacta") return { ...r, items: [], coincidencia: null, hayParecidos: r.items.length > 0 };
  return r;
}

function centroPedido(detalles: readonly DetalleDelViaje[], p: Readonly<Record<string, unknown>>): Punto | null | { readonly error: string } {
  const [lat, lon, gasto] = [p["cerca_lat"], p["cerca_lon"], p["cerca_del_gasto"]];
  const hayPunto = esNumero(lat) || esNumero(lon);
  if (esTexto(gasto)) {
    if (hayPunto) return { error: "Usá cerca_del_gasto o cerca_lat y cerca_lon, no los dos." };
    const hallado = detalles.flatMap((d) => d.gastos.map((g) => ({ g, d }))).find((x) => x.g.id === gasto);
    if (hallado === undefined) return { error: "No hay un gasto con ese id. Buscalo con buscar_gastos." };
    return puntoDe(hallado.g, hallado.d.viaje.zonaHoraria) ?? { error: "De ese gasto no se sabe dónde se hizo (sin ubicación o cargado otro día): no sirve como referencia." };
  }
  if (!hayPunto) return p["radio_m"] === undefined ? null : { error: "radio_m va con cerca_del_gasto o con cerca_lat y cerca_lon." };
  return esNumero(lat) && esNumero(lon) ? { lat, lon } : { error: "cerca_lat y cerca_lon van juntos." };
}

/** La búsqueda de la app (todas las palabras) y, si no hay nada, lo más parecido: alguna palabra, o una palabra con una letra distinta. */
function buscarPorTexto(items: readonly Item[], texto: string): ResultadoDeFiltrar {
  const palabras = normalizarBusqueda(texto).split(/\s+/u).filter((x) => x !== "");
  if (palabras.length === 0) return { items, coincidencia: null, hayParecidos: false };
  const pajares = new Map(items.map(({ g, d }) => [g, normalizarBusqueda([g.concepto, g.lugar, g.nota, g.aliasTarjeta, categoriaDe(d, g.categoriaId)].filter(esTexto).join(" "))]));
  const pajar = (i: Item): string => pajares.get(i.g) as string;
  const resultado = (encontrados: readonly Item[], coincidencia: Coincidencia | null): ResultadoDeFiltrar => ({ items: encontrados, coincidencia, hayParecidos: false });
  const exactas = items.filter((i) => palabras.every((w) => pajar(i).includes(w)));
  if (exactas.length > 0) return resultado(exactas, "exacta");
  const porPuntaje = (puntaje: (i: Item) => number): Item[] =>
    items.map((i) => ({ i, n: puntaje(i) })).filter((x) => x.n > 0).sort((a, b) => b.n - a.n).map((x) => x.i);
  const parciales = porPuntaje((i) => palabras.filter((w) => pajar(i).includes(w)).length);
  if (parciales.length > 0) return resultado(parciales, "parcial");
  // una letra de más, de menos o cambiada, en palabras de 5 o más letras (un error al tipear o al recordar)
  const parecidas = porPuntaje((i) => {
    const suyas = pajar(i).split(/\s+/u);
    return palabras.filter((w) => w.length >= 5 && suyas.some((t) => aProximadamente(t, w))).length;
  });
  return resultado(parecidas, parecidas.length > 0 ? "aproximada" : null);
}
