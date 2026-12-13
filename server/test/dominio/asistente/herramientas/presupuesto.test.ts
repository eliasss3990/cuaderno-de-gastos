import { describe, expect, it } from "vitest";
import { HERRAMIENTAS_DE_PRESUPUESTO } from "../../../../src/dominio/asistente/herramientas/presupuesto/index.js";
import { RegistroDeHerramientas } from "../../../../src/dominio/asistente/herramientas/registro.js";
import type { ContextoDeHerramienta } from "../../../../src/dominio/asistente/herramientas/tipos.js";
import type { DetalleDelViaje, GastoFijoVisto, MovimientoVisto } from "../../../../src/dominio/asistente/vista.js";
import { detalleDe, gasto } from "../../../ayudas/detalleDeMentira.js";
import { viajeDeEjemplo } from "../../../ayudas/viajeDeEjemplo.js";
import { alMediodiaDe, contexto } from "../../../ayudas/vistaDeMentira.js";

const registro = new RegistroDeHerramientas(HERRAMIENTAS_DE_PRESUPUESTO);
// eslint-disable-next-line @typescript-eslint/no-explicit-any
const correr = (c: ContextoDeHerramienta, herramienta: string, parametros: object): any => {
  const r = registro.ejecutar(herramienta, parametros as Record<string, unknown>, c);
  return "resultado" in r ? r.resultado : r;
};

describe("presupuesto y efectivo con el viaje de ejemplo", () => {
  const v = viajeDeEjemplo();
  const c: ContextoDeHerramienta = { ahora: v.ahora, viajes: [v.tripId], vista: (id) => v.lector.vista(id), detalle: (id) => v.lector.detalle(id), operacionesDelGasto: () => [] };
  const llamar = (h: string, p: object = {}) => correr(c, h, { viaje: v.tripId, ...p });
  const texto = (moneda: string, minor: number): string => (moneda === "PYG" ? `₲ ${minor.toLocaleString("es-PY")}` : `R$ ${(minor / 100).toLocaleString("es-PY", { minimumFractionDigits: 2 })}`);
  const esperado = v.esperado as unknown as Record<"uso_del_tope" | "fijos" | "fijos_pagados" | "efectivo", Record<string, number>>;

  it("uso_del_tope: lo comprometido es lo que verifica la app", () => {
    for (const m of llamar("uso_del_tope").monedas) expect(m.comprometido, m.moneda).toBe(texto(m.moneda, esperado.uso_del_tope[m.moneda]!));
  });

  it("gastos_fijos: total y pagado por moneda", () => {
    for (const t of llamar("gastos_fijos").totales) {
      expect([t.total, t.pagado], t.moneda).toEqual([texto(t.moneda, esperado.fijos[t.moneda]!), texto(t.moneda, esperado.fijos_pagados[t.moneda]!)]);
    }
  });

  it("saldo_de_efectivo: el saldo de la app", () => {
    for (const m of llamar("saldo_de_efectivo").monedas) expect(m.monto_minor, m.moneda).toBe(esperado.efectivo[m.moneda]);
  });

  it("todas entran en el tamaño permitido y responden", () => {
    for (const h of HERRAMIENTAS_DE_PRESUPUESTO) {
      const r = llamar(h.definicion.nombre, h.definicion.nombre === "dias_de_efectivo_restantes" ? { moneda: "PYG" } : {});
      expect(r.error, h.definicion.nombre).toBeUndefined();
      expect(JSON.stringify(r).length).toBeLessThan(12_000);
    }
  });
});

const PYG = { codigo: "PYG", simbolo: "₲", decimales: 0, habilitada: true, topeMinor: 1000, efectivoInicialMinor: 500 };
const BRL = { codigo: "BRL", simbolo: "R$", decimales: 2, habilitada: true, topeMinor: null, efectivoInicialMinor: null };
const PLAN = { fechaInicio: "2027-02-15", fechaFin: "2027-02-20", monedas: [PYG, BRL] };
const fijo = (parcial: Partial<GastoFijoVisto> = {}): GastoFijoVisto => ({ id: "f1", nombre: "Hotel", moneda: "PYG", montoUnitarioMinor: 50, cantidad: 2, unidad: "noches", categoriaId: null, metodoPago: null, lugar: null, nota: null, aliasTarjeta: null, pagadoEn: null, ...parcial });
const mov = (tipo: MovimientoVisto["tipo"], cuando: number, parcial: Partial<MovimientoVisto> = {}): MovimientoVisto => ({ id: `m${cuando}`, tipo, cuando, nota: null, monedaSale: null, montoSaleMinor: null, monedaEntra: null, montoEntraMinor: null, monedaAjuste: null, saldoAjusteMinor: null, ...parcial });

function armado(extra: Partial<DetalleDelViaje> & { gastos?: DetalleDelViaje["gastos"] } = {}, hoy = "2027-02-18", viaje = {}) {
  const d = { ...detalleDe(extra.gastos ?? [], { ...PLAN, ...viaje }), ...extra };
  const c = contexto([d.viaje], alMediodiaDe(hoy), ["t1"], [d]);
  return (h: string, p: object = {}) => correr(c, h, { viaje: "t1", ...p });
}
const pyg = (r: { monedas: { moneda: string }[] }) => r.monedas.find((m) => m.moneda === "PYG") as never as Record<string, unknown>;

describe("presupuesto: los bordes", () => {
  const gastos = [gasto(1, { diaImputado: "2027-02-10", montoMinor: 100 }), gasto(2, { diaImputado: "2027-02-15", montoMinor: 200 }), gasto(3, { diaImputado: "2027-02-18", montoMinor: 90 })];

  it("promedio diario: (tope − fijos − preparación) ÷ días, hacia abajo", () => {
    const r = armado({ gastos, fijos: [fijo()] })("promedio_diario_sugerido");
    expect(r.dias_del_viaje).toBe(6);
    expect(pyg(r)["monto_minor"]).toBe(Math.floor((1000 - 100 - 100) / 6));
  });

  it("dice qué falta: sin tope, sin fechas o con el tope ya pasado", () => {
    expect(armado({ gastos })("promedio_diario_sugerido").monedas.find((m: { moneda: string }) => m.moneda === "BRL").no_se_puede).toContain("tope");
    expect(pyg(armado({ gastos }, "2027-02-18", { fechaFin: null })("promedio_diario_sugerido"))["no_se_puede"]).toContain("fechas");
    expect(pyg(armado({ gastos, fijos: [fijo({ montoUnitarioMinor: 600 })] })("promedio_diario_sugerido"))["no_se_puede"]).toContain("pasan el tope");
  });

  it("ritmo: desde el segundo día, y pasado el fin no proyecta más allá", () => {
    expect(pyg(armado({ gastos }, "2027-02-15")("ritmo_de_gasto"))["no_se_puede"]).toContain("segundo día");
    // 4 días hechos: 290 ÷ 4 × 6 + preparación 100
    expect(pyg(armado({ gastos })("ritmo_de_gasto"))["proyectado_al_final"]).toBe("₲ 535");
    // pasado el fin pero vuelto a poner en curso: no proyecta más allá del último día
    expect(pyg(armado({ gastos }, "2027-03-10", { estadoManual: "EN_CURSO" })("ritmo_de_gasto"))["proyectado_al_final"]).toBe("₲ 390");
  });

  it("uso del tope: porcentaje hacia abajo y superado solo si se pasa", () => {
    expect(pyg(armado({ gastos: [gasto(1, { montoMinor: 999 })] })("uso_del_tope"))).toMatchObject({ porcentaje_usado: 99, superado: false });
    expect(pyg(armado({ gastos: [gasto(1, { montoMinor: 1001 })] })("uso_del_tope"))).toMatchObject({ porcentaje_usado: 100, superado: true });
  });

  it("hoy: antes del inicio no se compara, y la papelera no cuenta", () => {
    expect(pyg(armado({ gastos }, "2027-02-10")("hoy_contra_lo_previsto"))["sin_previsto"]).toContain("no empezó");
    const r = pyg(armado({ gastos: [...gastos, gasto(4, { diaImputado: "2027-02-18", montoMinor: 7000, eliminado: true })] })("hoy_contra_lo_previsto"));
    expect(r).toMatchObject({ gastado_hoy: "₲ 90", porcentaje: Math.floor((90 * 100) / Math.floor(900 / 6)) });
  });

  it("gastos_fijos: el filtro por estado no cambia los totales", () => {
    const llamar = armado({ fijos: [fijo(), fijo({ id: "f2", nombre: "Bus", cantidad: 1, pagadoEn: alMediodiaDe("2027-02-16") })] });
    const r = llamar("gastos_fijos", { estado: "pendiente" });
    expect(r.fijos.map((f: { nombre: string }) => f.nombre)).toEqual(["Hotel"]);
    expect(r.totales).toEqual([{ moneda: "PYG", total: "₲ 150", pagado: "₲ 50", falta_pagar: "₲ 100" }]);
  });
});

describe("efectivo: los bordes", () => {
  const T = (dia: string) => alMediodiaDe(dia);
  const efectivo = (n: number, dia: string, monto: number) => gasto(n, { metodoPago: "EFECTIVO", montoMinor: monto, diaImputado: dia, cuandoOcurrio: T(dia) });

  it("desde un ajuste solo cuenta lo estrictamente posterior", () => {
    const movimientos = [mov("AJUSTE", T("2027-02-16"), { monedaAjuste: "PYG", saldoAjusteMinor: 800 }), mov("RETIRO", T("2027-02-15"), { monedaEntra: "PYG", montoEntraMinor: 999 }), mov("CAMBIO", T("2027-02-17"), { monedaSale: "PYG", montoSaleMinor: 100, monedaEntra: "BRL", montoEntraMinor: 700 })];
    const r = armado({ gastos: [efectivo(1, "2027-02-16", 50), efectivo(2, "2027-02-17", 30)], movimientos, fijos: [fijo({ metodoPago: "EFECTIVO", pagadoEn: T("2027-02-17") })] })("saldo_de_efectivo", { moneda: "pyg" });
    expect(r.monedas).toEqual([expect.objectContaining({ monto_minor: 800 - 100 - 30 - 100, base: "ajuste_a_mano", recibido: "₲ 0" })]);
  });

  it("cotizaciones: en los dos sentidos y el promedio según los montos", () => {
    const cambio = (dia: string, sale: number, entra: number) => mov("CAMBIO", T(dia), { monedaSale: "BRL", montoSaleMinor: sale, monedaEntra: "PYG", montoEntraMinor: entra });
    const r = armado({ movimientos: [cambio("2027-02-17", 30000, 450000), cambio("2027-02-16", 10000, 130000)] })("cotizaciones_de_cambios");
    expect(r.pares).toEqual([expect.objectContaining({ cambios: 2, promedio: expect.objectContaining({ PYG_por_BRL: 1450 }) })]);
    expect(r.cambios[0]).toMatchObject({ PYG_por_BRL: 1500, BRL_por_PYG: Number((1 / 1500).toPrecision(6)) });
  });

  it("días restantes: promedia los últimos días completos, sin contar hoy", () => {
    const gastos = [efectivo(1, "2027-02-15", 90), efectivo(2, "2027-02-16", 30), efectivo(3, "2027-02-17", 30), efectivo(4, "2027-02-18", 400)];
    const r = armado({ gastos })("dias_de_efectivo_restantes", { moneda: "PYG" });
    // saldo 500 − 550 < 0
    expect(r.dias).toBe(0);
    const s = armado({ gastos: [efectivo(1, "2027-02-15", 90), efectivo(2, "2027-02-16", 30), efectivo(3, "2027-02-17", 30)] })("dias_de_efectivo_restantes", { moneda: "PYG" });
    expect(s).toMatchObject({ dias: 7, gasto_diario_medio: "₲ 50", dias_que_quedan_de_viaje: 3, alcanza_hasta_el_final: true });
    const corta = armado({ gastos: [efectivo(1, "2027-02-15", 90), efectivo(2, "2027-02-17", 30)] })("dias_de_efectivo_restantes", { moneda: "PYG", ventana_dias: 1 });
    expect(corta.gasto_diario_medio).toBe("₲ 30");
  });

  it("dice por qué no se puede estimar", () => {
    expect(armado()("dias_de_efectivo_restantes", { moneda: "BRL" }).no_se_puede).toContain("No hay efectivo inicial");
    expect(armado({}, "2027-02-15")("dias_de_efectivo_restantes", { moneda: "PYG" }).no_se_puede).toContain("día completo");
    expect(armado()("dias_de_efectivo_restantes", { moneda: "PYG" }).no_se_puede).toContain("No hubo gastos");
    expect(armado()("dias_de_efectivo_restantes", { moneda: "USD" }).error).toContain("PYG, BRL");
  });

  it("movimientos: por tipo y por días", () => {
    const llamar = armado({ movimientos: [mov("AJUSTE", T("2027-02-17"), { monedaAjuste: "PYG", saldoAjusteMinor: 1 }), mov("RETIRO", T("2027-02-16"), { monedaEntra: "PYG", montoEntraMinor: 5 })] });
    expect(llamar("movimientos_de_efectivo", { tipo: "RETIRO" }).movimientos).toEqual([{ tipo: "RETIRO", cuando: expect.stringContaining("2027-02-16"), entra: "₲ 5" }]);
    expect(llamar("movimientos_de_efectivo", { desde: "2027-02-17" }).movimientos).toHaveLength(1);
  });
});

describe("presupuesto y efectivo: los casos justos", () => {
  const T = (dia: string) => alMediodiaDe(dia);
  const efectivo = (n: number, dia: string, monto: number) => gasto(n, { metodoPago: "EFECTIVO", montoMinor: monto, diaImputado: dia, cuandoOcurrio: T(dia) });
  const ajuste = (dia: string, saldo: number) => mov("AJUSTE", T(dia), { monedaAjuste: "PYG", saldoAjusteMinor: saldo });

  it("vale el último ajuste, y un cambio viejo solo resta lo que salió de esa moneda", () => {
    const movimientos = [ajuste("2027-02-15", 111), ajuste("2027-02-16", 800), mov("RETIRO", T("2027-02-17"), { monedaSale: "PYG", montoSaleMinor: 500, monedaEntra: "PYG", montoEntraMinor: 10 })];
    expect(armado({ movimientos })("saldo_de_efectivo", { moneda: "PYG" }).monedas[0].monto_minor).toBe(810);
  });

  it("gastar justo el tope no es pasarse", () => {
    expect(pyg(armado({ gastos: [gasto(1, { montoMinor: 1000 })] })("uso_del_tope"))).toMatchObject({ porcentaje_usado: 100, superado: false });
  });

  it("un ajuste no borra lo ya gastado: el promedio son los últimos días del viaje", () => {
    const r = armado({ movimientos: [ajuste("2027-02-18", 300)], gastos: [efectivo(1, "2027-02-16", 90), efectivo(2, "2027-02-17", 30)] })("dias_de_efectivo_restantes", { moneda: "PYG" });
    expect(r.gasto_diario_medio).toBe("₲ 40");
  });

  it("alcanzar justo hasta el último día es alcanzar", () => {
    const r = armado({ gastos: [efectivo(1, "2027-02-15", 100), efectivo(2, "2027-02-16", 100), efectivo(3, "2027-02-17", 100)], movimientos: [ajuste("2027-02-14", 600)] })("dias_de_efectivo_restantes", { moneda: "PYG" });
    expect(r).toMatchObject({ dias: 3, dias_que_quedan_de_viaje: 3, alcanza_hasta_el_final: true });
  });

  it("movimientos: «hasta» incluye ese día y deja fuera lo posterior", () => {
    const llamar = armado({ movimientos: [ajuste("2027-02-17", 1), ajuste("2027-02-16", 2)] });
    expect(llamar("movimientos_de_efectivo", { hasta: "2027-02-16" }).movimientos).toEqual([expect.objectContaining({ ahora_tengo: "₲ 2" })]);
  });
});

describe("presupuesto y efectivo: viajes terminados, sin empezar y datos raros", () => {
  const T = (dia: string) => alMediodiaDe(dia);
  const efectivo = (n: number, dia: string, monto: number) => gasto(n, { metodoPago: "EFECTIVO", montoMinor: monto, diaImputado: dia, cuandoOcurrio: T(dia) });
  const gastos = [efectivo(1, "2027-02-10", 400), efectivo(2, "2027-02-15", 100)];
  const dias = (hoy: string, viaje = {}) => armado({ gastos, movimientos: [mov("AJUSTE", T("2027-02-09"), { monedaAjuste: "PYG", saldoAjusteMinor: 1500 })] }, hoy, viaje)("dias_de_efectivo_restantes", { moneda: "PYG" });

  it("no proyecta ni estima un viaje cerrado o terminado", () => {
    for (const llamar of [armado({ gastos }, "2027-02-18", { estadoManual: "CERRADO" }), armado({ gastos }, "2027-03-10")]) {
      expect(pyg(llamar("ritmo_de_gasto"))["no_se_puede"]).toContain("terminó");
      expect(llamar("dias_de_efectivo_restantes", { moneda: "PYG" }).no_se_puede).toContain("terminó");
    }
  });

  it("el efectivo se promedia solo con días del viaje, sin la preparación ni los días previos vacíos", () => {
    expect(dias("2027-02-10").no_se_puede).toContain("no empezó");
    // un solo día completo del viaje: el 15
    expect(dias("2027-02-16")).toMatchObject({ gasto_diario_medio: "₲ 100", dias_que_quedan_de_viaje: 5 });
  });

  it("vuelto a poner en curso pasado el fin, promedia también esos días", () => {
    expect(dias("2027-02-23", { estadoManual: "EN_CURSO", fechaFin: "2027-02-16" }).no_se_puede).toContain("No hubo gastos");
  });

  it("un tope en 0 es como no tener, y un fin anterior al inicio se dice", () => {
    const sinTope = armado({ gastos }, "2027-02-18", { monedas: [{ ...PYG, topeMinor: 0 }] });
    expect(pyg(sinTope("uso_del_tope"))).toMatchObject({ sin_tope: true });
    expect(pyg(sinTope("ritmo_de_gasto"))["no_se_puede"]).toContain("tope");
    const alReves = armado({ gastos }, "2027-02-18", { fechaFin: "2027-02-10" })("promedio_diario_sugerido");
    expect(alReves.dias_del_viaje).toBeNull();
    expect(pyg(alReves)["no_se_puede"]).toContain("antes del inicio");
  });

  it("fechas imposibles o al revés en los movimientos son un error, no una lista vacía", () => {
    expect(armado()("movimientos_de_efectivo", { desde: "2027-02-20", hasta: "2027-02-10" }).error).toContain("posterior");
    expect(armado()("movimientos_de_efectivo", { desde: "2027-02-30" }).error).toContain("no existe");
  });

  it("los fijos traen el alias de la tarjeta, y hoy solo muestra las monedas habilitadas", () => {
    expect(armado({ fijos: [fijo({ aliasTarjeta: "Visa" })] })("gastos_fijos").fijos[0].alias_tarjeta).toBe("Visa");
    const r = armado({ gastos }, "2027-02-18", { monedas: [PYG, { ...BRL, habilitada: false }] })("hoy_contra_lo_previsto");
    expect(r.monedas.map((m: { moneda: string }) => m.moneda)).toEqual(["PYG"]);
  });
});
