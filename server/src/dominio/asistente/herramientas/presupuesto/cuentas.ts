// Las cuentas del presupuesto y del efectivo, por moneda: las mismas que hace la app en el celular.

import { diasContandoAmbos, inicioDelDia } from "../../../base/estadoViaje.js";
import type { DetalleDelViaje, MonedaDelViaje } from "../../vista.js";

export interface Presupuesto {
  readonly fijos: number;
  readonly preparacion: number;
  readonly variable: number;
  readonly tope: number | null;
  /** Hacia abajo a la unidad menor; null sin tope, sin las dos fechas o si ya no alcanza ni para fijos y preparación. */
  readonly promedioDiario: number | null;
  /** Lo que se gastaría a este ritmo; null antes del segundo día o sin tope y fechas. */
  readonly ritmo: number | null;
}

export function diasDelViaje(d: DetalleDelViaje): number | null {
  const { fechaInicio, fechaFin } = d.viaje;
  // dos ediciones separadas pueden dejar el fin antes del inicio: ahí no hay días que contar
  return fechaInicio !== null && fechaFin !== null && fechaFin >= fechaInicio ? diasContandoAmbos(fechaInicio, fechaFin) : null;
}

/** Cerrado a mano, o pasado el fin sin haberlo vuelto a poner en curso: ya no se proyecta ni se estima. */
export function terminado(d: DetalleDelViaje, hoy: string): boolean {
  return d.viaje.estadoManual === "CERRADO" || (d.viaje.fechaFin !== null && hoy > d.viaje.fechaFin && d.viaje.estadoManual !== "EN_CURSO");
}

export function presupuestoDe(d: DetalleDelViaje, m: MonedaDelViaje, hoy: string): Presupuesto {
  const vivos = d.gastos.filter((g) => !g.eliminado && g.moneda === m.codigo);
  const inicio = d.viaje.fechaInicio;
  const suma = (lista: readonly { readonly montoMinor: number }[]): number => lista.reduce((s, g) => s + g.montoMinor, 0);
  const preparacion = inicio === null ? 0 : suma(vivos.filter((g) => g.diaImputado < inicio));
  const variable = suma(vivos) - preparacion;
  const fijos = (d.fijos ?? []).filter((f) => f.moneda === m.codigo).reduce((s, f) => s + f.montoUnitarioMinor * f.cantidad, 0);
  const dias = diasDelViaje(d);
  // un tope en 0 es como no tener: la app no muestra barra ni ritmo
  const tope = m.topeMinor !== null && m.topeMinor > 0 ? m.topeMinor : null;
  let promedioDiario: number | null = null;
  let ritmo: number | null = null;
  if (tope !== null && dias !== null && dias > 0) {
    const disponible = tope - fijos - preparacion;
    promedioDiario = disponible >= 0 ? Math.floor(disponible / dias) : null;
    const transcurridos = diasContandoAmbos(inicio as string, hoy);
    // en BigInt: variable × días puede no entrar exacto en un número con montos grandes
    if (transcurridos >= 2) ritmo = Number((BigInt(variable) * BigInt(dias)) / BigInt(Math.min(transcurridos, dias))) + fijos + preparacion;
  }
  return { fijos, preparacion, variable, tope, promedioDiario, ritmo };
}

/** Las monedas que muestra el Resumen: las habilitadas y las que tienen algún gasto o gasto fijo. */
export function monedasConAlgo(d: DetalleDelViaje): MonedaDelViaje[] {
  const conAlgo = new Set([...d.gastos.filter((g) => !g.eliminado).map((g) => g.moneda), ...(d.fijos ?? []).map((f) => f.moneda)]);
  return d.viaje.monedas.filter((m) => m.habilitada || conAlgo.has(m.codigo));
}

/** Porcentaje hacia abajo (86,2 % es 86). */
export const porcentaje = (gastado: number, limite: number): number => (limite <= 0 ? 0 : Number((BigInt(gastado) * 100n) / BigInt(limite)));

export interface Saldo {
  readonly saldo: number;
  readonly base: "ajuste_a_mano" | "efectivo_inicial" | "ninguna";
  readonly baseMonto: number;
  readonly baseEn: number | null;
  readonly recibido: number;
  readonly entregado: number;
  readonly gastado: number;
}

/** La base (último ajuste a mano o efectivo inicial) y lo que pasó estrictamente después. */
export function saldoDe(d: DetalleDelViaje, m: MonedaDelViaje): Saldo {
  const movimientos = d.movimientos ?? [];
  const ajuste = movimientos
    .filter((x) => x.tipo === "AJUSTE" && x.monedaAjuste === m.codigo && x.saldoAjusteMinor !== null)
    .sort((a, b) => b.cuando - a.cuando || b.id.localeCompare(a.id))[0];
  const inicialEn = d.viaje.fechaInicio !== null ? inicioDelDia(d.viaje.fechaInicio, d.viaje.zonaHoraria) : (m.efectivoInicialEn ?? null);
  const [base, baseMonto, baseEn] =
    ajuste !== undefined
      ? (["ajuste_a_mano", ajuste.saldoAjusteMinor as number, ajuste.cuando] as const)
      : m.efectivoInicialMinor !== null && inicialEn !== null
        ? (["efectivo_inicial", m.efectivoInicialMinor, inicialEn] as const)
        : (["ninguna", 0, null] as const);
  const despues = (ms: number): boolean => baseEn === null || ms > baseEn;
  const recibido = movimientos.filter((x) => x.tipo !== "AJUSTE" && x.monedaEntra === m.codigo && despues(x.cuando)).reduce((s, x) => s + (x.montoEntraMinor ?? 0), 0);
  const entregado = movimientos.filter((x) => x.tipo === "CAMBIO" && x.monedaSale === m.codigo && despues(x.cuando)).reduce((s, x) => s + (x.montoSaleMinor ?? 0), 0);
  const gastado =
    d.gastos.filter((g) => !g.eliminado && g.metodoPago === "EFECTIVO" && g.moneda === m.codigo && despues(g.cuandoOcurrio)).reduce((s, g) => s + g.montoMinor, 0) +
    (d.fijos ?? []).filter((f) => f.metodoPago === "EFECTIVO" && f.moneda === m.codigo && f.pagadoEn !== null && despues(f.pagadoEn)).reduce((s, f) => s + f.montoUnitarioMinor * f.cantidad, 0);
  return { saldo: baseMonto + recibido - entregado - gastado, base, baseMonto, baseEn, recibido, entregado, gastado };
}
