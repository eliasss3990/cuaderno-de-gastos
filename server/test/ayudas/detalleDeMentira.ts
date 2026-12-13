import type { CategoriaVista, DetalleDelViaje, GastoVisto, IntegranteVisto, VistaDelViaje } from "../../src/dominio/asistente/vista.js";
import { vista } from "./vistaDeMentira.js";

const T = Date.parse("2027-02-16T15:00:00-03:00");

export const CATEGORIAS: readonly CategoriaVista[] = [
  { id: "otro", nombre: "Otro", emoji: "📦", archivada: false },
  { id: "comida", nombre: "Comida", emoji: "🍽️", archivada: false },
];
export const INTEGRANTES: readonly IntegranteVisto[] = [
  { id: "ana", apodo: "Ana", emoji: "👩", esOrganizador: true },
  { id: "beto", apodo: "Beto", emoji: "👨", esOrganizador: false },
];

/** Un gasto con valores por defecto: se cambia solo lo que importa en cada prueba. */
export function gasto(n: number, parcial: Partial<GastoVisto> = {}): GastoVisto {
  return {
    id: `g${n}`, montoMinor: 1000, moneda: "PYG", categoriaId: "otro", cuandoOcurrio: T - n * 60_000, diaImputado: "2027-02-16",
    concepto: null, lugar: null, metodoPago: null, aliasTarjeta: null, nota: null, eliminado: false, autor: null,
    lat: null, lon: null, precisionM: null, comprobantes: 0, ...parcial,
  };
}

export function detalleDe(gastos: readonly GastoVisto[], viaje: Partial<VistaDelViaje> = {}): DetalleDelViaje {
  return { viaje: vista({ id: "t1", ...viaje }), integrantes: INTEGRANTES, categorias: CATEGORIAS, gastos: [...gastos].sort((a, b) => b.cuandoOcurrio - a.cuandoOcurrio || a.id.localeCompare(b.id)) };
}
