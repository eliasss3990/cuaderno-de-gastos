import { describe, expect, it } from "vitest";
import { HERRAMIENTAS_DE_GASTOS } from "../../../../src/dominio/asistente/herramientas/gastos/index.js";
import { RegistroDeHerramientas } from "../../../../src/dominio/asistente/herramientas/registro.js";
import type { ContextoDeHerramienta } from "../../../../src/dominio/asistente/herramientas/tipos.js";
import { viajeDeEjemplo } from "../../../ayudas/viajeDeEjemplo.js";

// Los mismos casos que prueba la app en su historial, sobre las operaciones de verdad.
const registro = new RegistroDeHerramientas(HERRAMIENTAS_DE_GASTOS);
const GASTO = "018f3a6e-2000-7000-8000-000000000001";
const CUANDO = Date.parse("2027-02-18T14:30:00-03:00");

interface Entrada {
  cuando: string;
  quien: string | null;
  cambio: string;
  antes?: string;
  despues?: string;
}

function montar() {
  const v = viajeDeEjemplo();
  const contexto: ContextoDeHerramienta = {
    ahora: v.ahora,
    viajes: [v.tripId],
    vista: (id) => v.lector.vista(id),
    detalle: (id) => v.lector.detalle(id),
    operacionesDelGasto: (viaje, gasto) => v.lector.operacionesDelGasto(viaje, gasto),
  };
  v.operar("papa", "expense.create", "expense", GASTO, { monto_minor: 13750, moneda: "BRL", categoria_id: "otro", cuando_ocurrio: CUANDO, dia_imputado: "2027-02-18", lugar: "Do Porto" });
  const cambiar = (payload: Record<string, unknown>, quien = "papa", enMs?: number) => v.operar(quien, "expense.update", "expense", GASTO, payload as never, enMs);
  const ver = (parametros: object = {}) => registro.ejecutar("historial_gasto", { viaje: v.tripId, gasto: GASTO, ...parametros }, contexto);
  const entradas = (parametros: object = {}): Entrada[] => (ver(parametros) as { resultado: { cambios: Entrada[] } }).resultado.cambios;
  const cambios = () => entradas().map((e) => [e.cambio, e.antes, e.despues]);
  return { ...v, contexto, cambiar, ver, entradas, cambios };
}

const CREADO = ["creó el gasto", undefined, undefined];

describe("historial_gasto", () => {
  it("cuenta el alta y cada cambio con su antes y su después, del más reciente al más viejo; repetir un valor no es un cambio", () => {
    const e = montar();
    e.cambiar({ lugar: "Restaurante Do Porto" });
    e.cambiar({ monto_minor: 15000, lugar: "Restaurante Do Porto" });
    expect(e.cambios()).toEqual([["cambió el monto", "R$ 137,50", "R$ 150,00"], ["cambió el lugar", "Do Porto", "Restaurante Do Porto"], CREADO]);
  });

  it("dice quién y cuándo, en la hora del viaje", () => {
    const e = montar();
    e.cambiar({ concepto: "Cena" }, "mama");
    const [cambio, alta] = e.entradas();
    expect([cambio?.quien, alta?.quien]).toEqual(["Mamá", "Papá"]);
    expect(cambio?.cuando).toMatch(/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}$/);
    expect(cambio).toMatchObject({ cambio: "agregó el concepto", despues: "Cena" });
    expect(cambio).not.toHaveProperty("antes");
  });

  it("la papelera y restaurar quedan en el orden en que pasaron", () => {
    const e = montar();
    e.operar("papa", "expense.delete", "expense", GASTO, { eliminado: 1 });
    e.operar("papa", "expense.restore", "expense", GASTO, { eliminado: 0 });
    expect(e.entradas().map((x) => x.cambio)).toEqual(["lo restauró", "lo mandó a la papelera", "creó el gasto"]);
  });

  it("la ubicación se dice aparte, con su precisión", () => {
    const e = montar();
    // quitar una ubicación que nunca hubo no es un cambio
    e.cambiar({ lat: null, lon: null, precision_m: null, ubicacion_tomada_en: null });
    expect(e.cambios()).toEqual([CREADO]);
    e.cambiar({ lat: -25.36, lon: -57.36, precision_m: 12, ubicacion_tomada_en: CUANDO });
    e.cambiar({ lat: -25.37, lon: -57.37, precision_m: 3, ubicacion_tomada_en: CUANDO });
    e.cambiar({ lat: null, lon: null, precision_m: null, ubicacion_tomada_en: null });
    expect(e.entradas().map((x) => x.cambio)).toEqual(["quitó la ubicación", "cambió la ubicación (±3 m)", "agregó la ubicación (±12 m)", "creó el gasto"]);
  });

  it("un cambio que llegó tarde pero valía antes va en su lugar", () => {
    const e = montar();
    e.cambiar({ lugar: "Segundo" }, "papa", 9_000);
    e.cambiar({ lugar: "Primero" }, "papa", 7_000);
    expect(e.cambios()).toEqual([["cambió el lugar", "Primero", "Segundo"], ["cambió el lugar", "Do Porto", "Primero"], CREADO]);
  });

  it("un monto se dice con la moneda que tenía en ese momento", () => {
    const e = montar();
    e.cambiar({ moneda: "PYG", monto_minor: 50000 });
    const monto = e.entradas().find((x) => x.cambio === "cambió el monto");
    expect(monto?.despues).toBe("₲ 50.000");
    // lo de antes se dice en reales, que es lo que era
    expect(monto?.antes).toBe("R$ 137,50");
    expect(e.entradas().find((x) => x.cambio === "cambió la moneda")).toMatchObject({ antes: "BRL", despues: "PYG" });
  });

  it("repetir un valor o null contra null no es un cambio; borrar un dato se dice", () => {
    const e = montar();
    e.cambiar({ lugar: "Do Porto", nota: null });
    expect(e.cambios()).toEqual([CREADO]);
    e.cambiar({ lugar: null });
    expect(e.entradas()[0]).toMatchObject({ cambio: "quitó el lugar", antes: "Do Porto" });
    expect(e.entradas()[0]).not.toHaveProperty("despues");
  });

  it("la categoría, el método de pago, el momento y el día se dicen con palabras, no con códigos", () => {
    const e = montar();
    const comida = e.lector.detalle(e.tripId)!.categorias.find((c) => c.nombre === "Comida")!.id;
    e.cambiar({ categoria_id: comida, metodo_pago: "CREDITO", alias_tarjeta: "Visa", nota: "con propina" });
    e.cambiar({ cuando_ocurrio: CUANDO + 3_600_000, dia_imputado: "2027-02-17" });
    const por = Object.fromEntries(e.entradas().map((x) => [x.cambio, x.despues]));
    expect(por).toMatchObject({
      "cambió la categoría": "Comida",
      "agregó el método de pago": "Tarjeta de crédito",
      "agregó el alias de la tarjeta": "Visa",
      "agregó la nota": "con propina",
      "cambió cuándo ocurrió": "2027-02-18 15:30",
      "cambió el día al que cuenta": "2027-02-17",
    });
  });

  it("los comprobantes agregados y quitados también están", () => {
    const e = montar();
    const adjunto = "018f3a6e-3000-7000-8000-000000000001";
    e.operar("mama", "attachment.add", "attachment", adjunto, { owner_tipo: "EXPENSE", owner_id: GASTO, mime: "image/jpeg", bytes: 10, sha256: "a".repeat(64), tiene_miniatura: 0 });
    e.operar("papa", "attachment.remove", "attachment", adjunto, { quitado: 1 });
    expect(e.entradas().map((x) => [x.cambio, x.quien])).toEqual([["quitó un comprobante", "Papá"], ["agregó un comprobante", "Mamá"], ["creó el gasto", "Papá"]]);
  });

  it("una operación redactada dice que hubo un cambio sin el detalle", () => {
    const e = montar();
    e.cambiar({ concepto: "secreto" });
    e.db.prepare("UPDATE op SET payload = NULL, redactada = 1 WHERE trip_id = ? AND entity_id = ? AND type = 'expense.update'").run(e.tripId, GASTO);
    expect(e.entradas().map((x) => x.cambio)).toEqual(["cambió algo (el detalle ya no está)", "creó el gasto"]);
    expect(JSON.stringify(e.ver())).not.toContain("secreto");
  });

  it("solo trae lo de ese gasto, se pagina, y un gasto que no existe lo dice", () => {
    const e = montar();
    for (let i = 0; i < 5; i++) e.cambiar({ concepto: `v${i}` });
    const p = (e.ver({ limite: 4 }) as { resultado: { total_encontrados: number; hay_mas: boolean; cambios: Entrada[] } }).resultado;
    expect([p.total_encontrados, p.hay_mas, p.cambios.length]).toEqual([6, true, 4]);
    expect(e.entradas({ limite: 4, pagina: 2 }).map((x) => x.cambio)).toEqual(["agregó el concepto", "creó el gasto"]);
    expect(e.ver({ gasto: "no-existe" })).toEqual({ error: expect.stringContaining("No hay un gasto con ese id") });
  });

  it("trae el historial del gasto pedido, aunque no sea el más reciente", () => {
    const e = montar();
    e.cambiar({ concepto: "del gasto nuevo" });
    const viejo = e.lector.detalle(e.tripId)!.gastos.at(-1)!;
    expect(viejo.id).not.toBe(GASTO);
    const cambios = e.entradas({ gasto: viejo.id });
    expect(cambios.at(-1)?.cambio).toBe("creó el gasto");
    expect(JSON.stringify(cambios)).not.toContain("del gasto nuevo");
  });

  it("no muestra el historial de un viaje que no es de la persona", () => {
    const e = montar();
    expect(registro.ejecutar("historial_gasto", { viaje: e.tripId, gasto: GASTO }, { ...e.contexto, viajes: [] })).toEqual({ error: expect.stringContaining("No hay un viaje con ese id") });
  });
});
