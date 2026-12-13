// Distancias sobre el mapa, para «cerca de» y para las zonas.

import { diaEnLaZona } from "../../../base/estadoViaje.js";
import type { GastoVisto } from "../../vista.js";

export interface Punto {
  readonly lat: number;
  readonly lon: number;
}

const RADIO_DE_LA_TIERRA_M = 6_371_000;
const rad = (grados: number): number => (grados * Math.PI) / 180;

/** En metros, sobre la esfera (haversine): de sobra para saber qué está cerca. */
export function metrosEntre(a: Punto, b: Punto): number {
  const h = Math.sin(rad(b.lat - a.lat) / 2) ** 2 + Math.cos(rad(a.lat)) * Math.cos(rad(b.lat)) * Math.sin(rad(b.lon - a.lon) / 2) ** 2;
  return 2 * RADIO_DE_LA_TIERRA_M * Math.asin(Math.min(1, Math.sqrt(h)));
}

/** ¿Se cargó el mismo día al que cuenta? Si no, ni la hora ni el GPS de ese momento dicen nada del gasto. */
export const cargadoEseDia = (g: GastoVisto, zona: string): boolean => diaEnLaZona(g.cuandoOcurrio, zona) === g.diaImputado;

/**
 * Dónde se hizo el gasto, o null si no se sabe. Como la app: un punto elegido en el mapa (sin precisión) vale siempre;
 * el que tomó el celular, solo si se cargó ese mismo día (cargado después, es donde estaba quien lo anotó).
 */
export function puntoDe(g: GastoVisto, zona: string): Punto | null {
  if (g.lat === null || g.lon === null) return null;
  return g.precisionM === null || cargadoEseDia(g, zona) ? { lat: g.lat, lon: g.lon } : null;
}
