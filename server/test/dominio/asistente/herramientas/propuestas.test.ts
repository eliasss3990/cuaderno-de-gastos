import { describe, expect, it } from "vitest";
import { HERRAMIENTAS_DE_PROPUESTAS } from "../../../../src/dominio/asistente/herramientas/propuestas/index.js";
import { RegistroDeHerramientas } from "../../../../src/dominio/asistente/herramientas/registro.js";
import type { PropuestaNueva } from "../../../../src/dominio/asistente/propuestas.js";
import type { GastoVisto } from "../../../../src/dominio/asistente/vista.js";
import { validarOperacion, VERSION_DE_FORMATO } from "../../../../src/dominio/operaciones/validacion.js";
import { detalleDe, gasto } from "../../../ayudas/detalleDeMentira.js";
import { alMediodiaDe, contexto } from "../../../ayudas/vistaDeMentira.js";

const registro = new RegistroDeHerramientas(HERRAMIENTAS_DE_PROPUESTAS);
const PYG = { codigo: "PYG", simbolo: "₲", decimales: 0, habilitada: true, topeMinor: null, efectivoInicialMinor: null };
const BRL = { ...PYG, codigo: "BRL", simbolo: "R$", decimales: 2 };

function armar(gastos: GastoVisto[] = [], viaje = {}, hoy = "2027-02-16") {
  const d = detalleDe(gastos, { fechaInicio: "2027-02-15", fechaFin: "2027-02-20", monedas: [BRL, PYG, { ...PYG, codigo: "USD", habilitada: false }], ...viaje });
  const propuestas: PropuestaNueva[] = [];
  const c = { ...contexto([d.viaje], alMediodiaDe(hoy), ["t1"], [d]), proponer: (p: PropuestaNueva) => propuestas.push(p) > 0 };
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  const pedir = (herramienta: string, parametros: object): any => registro.ejecutar(herramienta, { viaje: "t1", ...parametros }, c);
  return { pedir, propuestas, c };
}

describe("proponer_gasto", () => {
  it("deja propuesto el gasto como se guardaría, con hoy y «Otro» si no se dijo", () => {
    const e = armar();
    const r = e.pedir("proponer_gasto", { monto: 150.5, moneda: "brl", lugar: " Do Porto ", metodo_pago: "DEBITO" });
    expect(r.resultado.aviso).toContain("NO se guardó");
    expect(e.propuestas).toEqual([
      expect.objectContaining({
        tipo: "cargar",
        viajeId: "t1",
        sinUbicacion: false,
        antes: {},
        datos: { monto_minor: 15050, moneda: "BRL", categoria_id: "otro", dia_imputado: "2027-02-16", concepto: null, lugar: "Do Porto", metodo_pago: "DEBITO", alias_tarjeta: null, nota: null },
      }),
    ]);
    expect(e.propuestas[0]?.gastoId).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-7/);
    expect(e.propuestas[0]?.resumen).toContain("R$ 150,50 · Otro · Do Porto · Tarjeta de débito · 2027-02-16");
  });

  it("la categoría va por nombre, y sin ubicación solo si se pide", () => {
    const e = armar();
    e.pedir("proponer_gasto", { monto: 5000, moneda: "PYG", categoria: "COMIDA", sin_ubicacion: true });
    expect(e.propuestas[0]).toMatchObject({ sinUbicacion: true, datos: { categoria_id: "comida" } });
  });

  it("no propone lo que no se podría cargar, y dice por qué", () => {
    const e = armar();
    const error = (p: object) => e.pedir("proponer_gasto", { monto: 10, moneda: "PYG", ...p }).error as string;
    expect(error({ moneda: "USD" })).toContain("usa BRL, PYG");
    expect(error({ monto: 10.5 })).toContain("no van centavos");
    expect(error({ moneda: "BRL", monto: 1.005 })).toContain("2 decimales");
    expect(error({ monto: 0 })).toContain("mayor que cero");
    expect(error({ categoria: "Salidas" })).toContain("Comida");
    expect(error({ dia: "2027-02-30" })).toContain("no existe");
    expect(error({ dia: "2027-02-21" })).toContain("termina el 2027-02-20");
    expect(e.pedir("proponer_gasto", { monto: 10 }).error).toContain("moneda: falta");
    expect(e.propuestas).toEqual([]);
  });

  it("con el viaje cerrado no propone; sin quien guarde la propuesta tampoco dice que propuso", () => {
    expect(armar([], { estadoManual: "CERRADO" }).pedir("proponer_gasto", { monto: 1, moneda: "PYG" }).error).toContain("cerrado");
    const e = armar();
    expect(registro.ejecutar("proponer_gasto", { viaje: "t1", monto: 1, moneda: "PYG" }, { ...e.c, proponer: () => false })).toEqual({ error: expect.stringContaining("no se puede proponer") });
    expect(registro.ejecutar("proponer_gasto", { viaje: "t1", monto: 1, moneda: "PYG" }, { ...e.c, viajes: [] })).toEqual({ error: expect.stringContaining("No hay un viaje") });
  });
});

describe("proponer cambios, papelera y restaurar", () => {
  const gastos = [gasto(1, { montoMinor: 500, lugar: "Bar" }), gasto(2, { eliminado: true })];

  it("un cambio lleva solo lo que cambia y cómo estaba", () => {
    const e = armar(gastos);
    e.pedir("proponer_cambio_de_gasto", { gasto: "g1", monto: 700, lugar: "Bar" });
    expect(e.propuestas[0]).toMatchObject({ tipo: "editar", gastoId: "g1", datos: { monto_minor: 700 }, antes: { monto_minor: 500, lugar: "Bar", moneda: "PYG" } });
    expect(Object.keys(e.propuestas[0]!.datos)).toEqual(["monto_minor"]);
  });

  it("no propone un cambio que no cambia nada ni uno de moneda sin el monto", () => {
    const e = armar(gastos);
    expect(e.pedir("proponer_cambio_de_gasto", { gasto: "g1", lugar: "Bar" }).error).toContain("queda igual");
    expect(e.pedir("proponer_cambio_de_gasto", { gasto: "g1", moneda: "BRL" }).error).toContain("el monto en la nueva");
    expect(e.pedir("proponer_cambio_de_gasto", { gasto: "g2", lugar: "x" }).error).toContain("No hay un gasto activo");
  });

  it("a la papelera va uno activo y se restaura uno borrado, no al revés", () => {
    const e = armar(gastos);
    e.pedir("proponer_borrar_gasto", { gasto: "g1" });
    e.pedir("proponer_restaurar_gasto", { gasto: "g2" });
    expect(e.propuestas.map((p) => [p.tipo, p.gastoId])).toEqual([["papelera", "g1"], ["restaurar", "g2"]]);
    expect(e.pedir("proponer_borrar_gasto", { gasto: "g2" }).error).toBeDefined();
    expect(e.pedir("proponer_restaurar_gasto", { gasto: "g1" }).error).toContain("no está en la papelera");
  });
});

/** Cada propuesta, convertida en la operación que mandaría el celular, tiene que pasar la validación del servidor. */
function pasaLaValidacion(p: PropuestaNueva): string {
  const campos = Object.fromEntries(Object.entries(p.datos).filter(([, v]) => p.tipo !== "cargar" || v !== null));
  const r = validarOperacion({
    opId: "018f3a6e-0000-7000-8000-000000000001",
    tipo: p.tipo === "cargar" ? "expense.create" : "expense.update",
    entidadTipo: "expense",
    entidadId: "018f3a6e-0000-7000-8000-000000000002",
    hlc: `${(1_800_000_000_000).toString(16).padStart(13, "0")}-0000-018f3a6e-0000-7000-8000-000000000003`,
    payload: p.tipo === "cargar" ? { ...campos, cuando_ocurrio: 1_800_000_000_000 } : campos,
    schemaVersion: VERSION_DE_FORMATO,
  } as never);
  return r.ok ? "ok" : JSON.stringify(r);
}

describe("lo propuesto se puede guardar", () => {
  it("con textos raros, la operación sigue siendo válida", () => {
    const e = armar();
    e.pedir("proponer_gasto", { monto: 10, moneda: "PYG", lugar: "Bar\nCentral", concepto: "a\tb", nota: "a\r\nb\u0007c" });
    expect(e.propuestas[0]?.datos).toMatchObject({ lugar: "Bar Central", concepto: "a b", nota: "a\nb c" });
    expect(pasaLaValidacion(e.propuestas[0]!)).toBe("ok");
  });

  it("no acepta fechas a medias ni de otro siglo", () => {
    const e = armar();
    for (const dia of ["2027-02", "2027", "1850-01-01"]) expect(e.pedir("proponer_gasto", { monto: 1, moneda: "PYG", dia }).error, dia).toContain("AAAA-MM-DD");
  });

  it("el alias solo va con tarjeta, y al dejar la tarjeta se borra a la vista", () => {
    const e = armar([gasto(1, { metodoPago: "CREDITO", aliasTarjeta: "Visa" })]);
    expect(e.pedir("proponer_gasto", { monto: 1, moneda: "PYG", alias_tarjeta: "Visa" }).error).toContain("solo va con tarjeta");
    e.pedir("proponer_cambio_de_gasto", { gasto: "g1", metodo_pago: "EFECTIVO" });
    expect(e.propuestas[0]?.datos).toEqual({ metodo_pago: "EFECTIVO", alias_tarjeta: null });
  });

  it("un texto se puede borrar, y el cambio de nota se cuenta en el resumen", () => {
    const e = armar([gasto(1, { lugar: "Bar" })]);
    e.pedir("proponer_cambio_de_gasto", { gasto: "g1", lugar: "" });
    expect(e.propuestas[0]?.datos).toEqual({ lugar: null });
    e.pedir("proponer_cambio_de_gasto", { gasto: "g1", nota: "a medias" });
    expect(e.propuestas[1]?.resumen).toContain("nota: a medias");
  });
});
