import type { Database } from "better-sqlite3";
import { describe, expect, it } from "vitest";
import { abrirBase } from "../../../src/almacen/base/base.js";
import { LectorSqlite } from "../../../src/almacen/asistente/lectorSqlite.js";
import { servicioDeIdentidadSobre } from "../../../src/almacen/identidad/servicioSqlite.js";
import { PEPPER, VIAJE } from "../../ayudas/entornoApi.js";

function entorno() {
  const db = abrirBase(":memory:");
  const servicio = servicioDeIdentidadSobre(db, { ahora: () => 1_800_000_000_000, pepper: PEPPER });
  const crear = (extra: object = {}) => servicio.crearViaje({ nombre: "Brasil 2027", zonaHoraria: "America/Asuncion", monedas: [{ codigo: "BRL", decimales: 2, simbolo: "R$" }, { codigo: "PYG", decimales: 0, simbolo: "₲" }], nombreDispositivo: "Poco", apodo: "Papá", color: "#E8E4F3", emoji: "🧔", ...extra });
  return { db, servicio, crear, lector: new LectorSqlite(db) };
}

/** Escribe un campo como lo guarda el servidor: JSON, con la entidad creada. */
function campo(db: Database, trip: string, tipo: string, id: string, nombre: string, valor: unknown): void {
  db.prepare("INSERT OR IGNORE INTO entity (trip_id, tipo, id) VALUES (?, ?, ?)").run(trip, tipo, id);
  db.prepare("INSERT OR REPLACE INTO entity_field (trip_id, tipo, id, campo, valor, hlc) VALUES (?, ?, ?, ?, ?, ?)").run(trip, tipo, id, nombre, JSON.stringify(valor), "0000000000001-0000-d");
}
/** Una operación aceptada más: lo único que cambia es la cabeza del viaje. */
function operacion(db: Database, trip: string, seq: number): void {
  db.prepare("INSERT INTO op (trip_id, server_seq, op_id, entity_type, entity_id, type, hlc, payload, redactada, device_id, member_id, schema_version, aceptada_en) VALUES (?, ?, ?, 'expense', 'x', 'expense.create', ?, '{}', 0, 'd', 'm', 1, 1)").run(trip, seq, `op${seq}`, `0000000000${seq.toString().padStart(3, "0")}-0000-d`);
}

describe("LectorSqlite", () => {
  it("lee el viaje, sus monedas ordenadas y cuántos integrantes tiene", () => {
    const e = entorno();
    const { tripId } = e.crear();
    const v = e.lector.vista(tripId);
    expect(v).toMatchObject({ id: tripId, nombre: "Brasil 2027", zonaHoraria: "America/Asuncion", estadoManual: null, objetivos: null, integrantes: 1, cantidadDeGastos: 0 });
    expect(v?.monedas.map((m) => [m.codigo, m.simbolo, m.decimales, m.habilitada, m.topeMinor, m.efectivoInicialMinor])).toEqual([
      ["BRL", "R$", 2, true, null, null],
      ["PYG", "₲", 0, true, null, null],
    ]);
  });

  it("lee las fechas, los topes, el efectivo inicial, el estado manual y los objetivos cuando existen", () => {
    const e = entorno();
    const { tripId } = e.crear();
    campo(e.db, tripId, "trip", tripId, "fecha_inicio", "2027-02-15");
    campo(e.db, tripId, "trip", tripId, "fecha_fin", "2027-02-28");
    campo(e.db, tripId, "trip", tripId, "estado_manual", "EN_CURSO");
    campo(e.db, tripId, "trip", tripId, "objetivos", "Cataratas");
    campo(e.db, tripId, "trip_currency", "PYG", "tope_minor", 10_000_000);
    campo(e.db, tripId, "trip_currency", "PYG", "efectivo_inicial_minor", 2_000_000);
    campo(e.db, tripId, "trip_currency", "BRL", "habilitada", 0);
    const v = e.lector.vista(tripId)!;
    expect(v).toMatchObject({ fechaInicio: "2027-02-15", fechaFin: "2027-02-28", estadoManual: "EN_CURSO", objetivos: "Cataratas" });
    expect(v.monedas.find((m) => m.codigo === "PYG")).toMatchObject({ topeMinor: 10_000_000, efectivoInicialMinor: 2_000_000, habilitada: true });
    expect(v.monedas.find((m) => m.codigo === "BRL")?.habilitada).toBe(false);
  });

  it("un estado manual que no es uno de los dos se ignora, y un valor que no es JSON no rompe la lectura", () => {
    const e = entorno();
    const { tripId } = e.crear();
    campo(e.db, tripId, "trip", tripId, "estado_manual", "PLANIFICADO");
    e.db.prepare("INSERT OR REPLACE INTO entity_field (trip_id, tipo, id, campo, valor, hlc) VALUES (?, 'trip', ?, 'objetivos', '{roto', 'h')").run(tripId, tripId);
    expect(e.lector.vista(tripId)).toMatchObject({ estadoManual: null, objetivos: null });
  });

  it("cuenta los gastos que no están en la papelera", () => {
    const e = entorno();
    const { tripId } = e.crear();
    for (const id of ["g1", "g2", "g3", "g4"]) campo(e.db, tripId, "expense", id, "monto_minor", 100);
    // g1 nunca se tocó, g2 y g4 están en la papelera, g3 se restauró
    campo(e.db, tripId, "expense", "g2", "eliminado", 1);
    campo(e.db, tripId, "expense", "g3", "eliminado", 0);
    campo(e.db, tripId, "expense", "g4", "eliminado", 1);
    expect(e.lector.vista(tripId)?.cantidadDeGastos).toBe(2);
  });

  it("no mezcla los gastos ni las monedas de un viaje con los de otro", () => {
    const e = entorno();
    const a = e.crear();
    const b = e.crear({ nombre: "Otro", monedas: [{ codigo: "USD", decimales: 2, simbolo: "$" }] });
    campo(e.db, a.tripId, "expense", "g1", "monto_minor", 100);
    expect(e.lector.vista(b.tripId)).toMatchObject({ nombre: "Otro", cantidadDeGastos: 0 });
    expect(e.lector.vista(b.tripId)?.monedas.map((m) => m.codigo)).toEqual(["USD"]);
    expect(e.lector.vista(a.tripId)?.cantidadDeGastos).toBe(1);
  });

  it("un viaje que no existe es null", () => {
    expect(entorno().lector.vista("no-existe")).toBeNull();
  });

  it("mientras el viaje no cambia, no vuelve a leer; cuando entra una operación nueva, sí", () => {
    const e = entorno();
    const { tripId } = e.crear();
    operacion(e.db, tripId, 100);
    const primera = e.lector.vista(tripId);
    campo(e.db, tripId, "expense", "g1", "monto_minor", 100);
    // los datos cambiaron pero la cabeza no: se sirve lo ya leído (en el servidor real cada cambio trae su operación)
    expect(e.lector.vista(tripId)).toBe(primera);
    operacion(e.db, tripId, 101);
    const segunda = e.lector.vista(tripId);
    expect(segunda).not.toBe(primera);
    expect(segunda?.cantidadDeGastos).toBe(1);
  });

  it("solo guarda los últimos viajes consultados, y el que se acaba de usar no es el que se descarta", () => {
    const e = entorno();
    const [a, b, c] = [e.crear(), e.crear(), e.crear()].map((x) => x.tripId) as [string, string, string];
    e.lector.vista(a);
    e.lector.vista(b);
    e.lector.vista(a); // a vuelve a ser el más reciente
    e.lector.vista(c); // entra c: sale b, no a
    expect(e.lector.enMemoria).toBe(2);
    const deA = e.lector.vista(a);
    expect(e.lector.vista(a)).toBe(deA);
    const deB = e.lector.vista(b);
    expect(e.lector.vista(b)).toBe(deB);
  });

  it("también guarda que un viaje no existe, pero lo vuelve a mirar cuando cambia", () => {
    const e = entorno();
    expect(e.lector.vista("t")).toBeNull();
    expect(e.lector.vista("t")).toBeNull();
    const { tripId } = e.crear();
    expect(e.lector.vista(tripId)).not.toBeNull();
  });

  it("las consultas de la vista usan índices (no recorren los viajes de los demás)", () => {
    const e = entorno();
    const plan = (sql: string) => (e.db.prepare(`EXPLAIN QUERY PLAN ${sql}`).all("t") as { detail: string }[]).map((f) => f.detail).join(" | ");
    expect(plan("SELECT COALESCE(MAX(server_seq), 0) AS cabeza FROM op WHERE trip_id = ?")).toMatch(/PRIMARY KEY|trip_id=/);
    expect(plan("SELECT id, campo, valor FROM entity_field WHERE trip_id = ? AND tipo = 'trip'")).toMatch(/PRIMARY KEY|trip_id=/);
  });
});

describe("LectorSqlite: el detalle de un viaje con gastos (el viaje de ejemplo)", () => {
  it("lee integrantes, categorías y todos los gastos, también los de la papelera", async () => {
    const { viajeDeEjemplo } = await import("../../ayudas/viajeDeEjemplo.js");
    const v = viajeDeEjemplo();
    const d = v.lector.detalle(v.tripId)!;
    expect(d.integrantes.map((i) => i.apodo).sort()).toEqual(["Lu", "Mamá", "Nico", "Papá"]);
    expect(d.integrantes.filter((i) => i.esOrganizador).map((i) => i.apodo)).toEqual(["Papá"]);
    expect(d.categorias.map((c) => c.nombre).sort()).toEqual(["Comida", "Compras", "Entradas", "Nafta", "Otro", "Peajes", "Súper"]);
    expect(d.gastos).toHaveLength(17);
    expect(d.gastos.filter((g) => g.eliminado)).toHaveLength(v.esperado.papelera as number);
  });

  it("cuenta los gastos activos por categoría como el ejemplo", async () => {
    const { viajeDeEjemplo } = await import("../../ayudas/viajeDeEjemplo.js");
    const v = viajeDeEjemplo();
    const d = v.lector.detalle(v.tripId)!;
    const nombre = new Map(d.categorias.map((c) => [c.id, c.nombre]));
    const cuenta: Record<string, number> = {};
    for (const g of d.gastos.filter((x) => !x.eliminado)) cuenta[nombre.get(g.categoriaId)!] = (cuenta[nombre.get(g.categoriaId)!] ?? 0) + 1;
    expect(cuenta).toEqual(v.esperado.gastos_por_categoria);
  });

  it("sabe quién cargó cada gasto (el integrante de la operación que lo creó)", async () => {
    const { viajeDeEjemplo } = await import("../../ayudas/viajeDeEjemplo.js");
    const v = viajeDeEjemplo();
    const d = v.lector.detalle(v.tripId)!;
    const apodo = new Map(d.integrantes.map((i) => [i.id, i.apodo]));
    const porIntegrante: Record<string, number> = {};
    for (const g of d.gastos.filter((x) => !x.eliminado && x.moneda === "BRL")) {
      const n = { Papá: "papa", Mamá: "mama", Nico: "nico", Lu: "lu" }[apodo.get(g.autor ?? "")!]!;
      porIntegrante[n] = (porIntegrante[n] ?? 0) + g.montoMinor;
    }
    expect(porIntegrante).toEqual(v.esperado.por_integrante_brl);
  });

  it("los gastos vienen del más reciente al más viejo, como en la app, y cada uno con sus campos", async () => {
    const { viajeDeEjemplo } = await import("../../ayudas/viajeDeEjemplo.js");
    const v = viajeDeEjemplo();
    const g = v.lector.detalle(v.tripId)!.gastos;
    for (let i = 1; i < g.length; i++) expect(g[i - 1]!.cuandoOcurrio >= g[i]!.cuandoOcurrio).toBe(true);
    expect(g.find((x) => x.concepto === "Compras de comida para el viaje")).toMatchObject({ montoMinor: 80000, moneda: "PYG", lugar: "Super Ñandú", metodoPago: "DEBITO", diaImputado: "2027-02-04", comprobantes: 0, lat: null });
  });

  it("un viaje que no existe no tiene detalle, y el detalle sigue la misma caché que la vista (se relee solo si el viaje cambió)", async () => {
    const { viajeDeEjemplo } = await import("../../ayudas/viajeDeEjemplo.js");
    const v = viajeDeEjemplo();
    expect(v.lector.detalle("no-existe")).toBeNull();
    const a = v.lector.detalle(v.tripId);
    expect(v.lector.detalle(v.tripId)).toBe(a);
  });
});

describe("LectorSqlite: comprobantes y autor", () => {
  const gastoDe = (db: Database, trip: string, id: string): void => {
    campo(db, trip, "expense", id, "monto_minor", 1000);
    campo(db, trip, "expense", id, "moneda", "PYG");
    campo(db, trip, "expense", id, "cuando_ocurrio", 1_800_000_000_000);
    campo(db, trip, "expense", id, "dia_imputado", "2027-02-16");
  };
  const op = (db: Database, trip: string, seq: number, entidad: string, tipo: string, miembro: string): void => {
    db.prepare("INSERT INTO op (trip_id, server_seq, op_id, entity_type, entity_id, type, hlc, payload, redactada, device_id, member_id, schema_version, aceptada_en) VALUES (?, ?, ?, 'expense', ?, ?, ?, '{}', 0, 'd', ?, 1, 1)").run(trip, seq, `op${seq}`, entidad, tipo, `0000000000${String(seq).padStart(3, "0")}-0000-d`, miembro);
  };

  it("cuenta los comprobantes de un gasto, sin los quitados ni los de un gasto fijo", () => {
    const e = entorno();
    const { tripId } = e.crear();
    gastoDe(e.db, tripId, "g1");
    for (const [id, dueno, tipo, quitado] of [["a1", "g1", "EXPENSE", 0], ["a2", "g1", "EXPENSE", 1], ["a3", "g1", "EXPENSE", null], ["a4", "g1", "FIXED_COST", 0], ["a5", "otro", "EXPENSE", 0]] as const) {
      campo(e.db, tripId, "attachment", id, "owner_id", dueno);
      campo(e.db, tripId, "attachment", id, "owner_tipo", tipo);
      if (quitado !== null) campo(e.db, tripId, "attachment", id, "quitado", quitado);
    }
    expect(e.lector.detalle(tripId)?.gastos.find((g) => g.id === "g1")?.comprobantes).toBe(2);
  });

  it("quien cargó un gasto es el de la operación que lo creó, aunque otros lo cambien o lo borren después", () => {
    const e = entorno();
    const { tripId } = e.crear();
    gastoDe(e.db, tripId, "g1");
    // el viaje ya trae sus primeras operaciones: las nuevas van después
    op(e.db, tripId, 101, "g1", "expense.create", "m-quien-lo-creo");
    op(e.db, tripId, 102, "g1", "expense.update", "m-otro");
    op(e.db, tripId, 103, "g1", "expense.delete", "m-un-tercero");
    expect(e.lector.detalle(tripId)?.gastos[0]?.autor).toBe("m-quien-lo-creo");
  });

  it("un gasto que no tiene lo obligatorio no existe para el asistente, y uno sin autor conocido queda sin autor", () => {
    const e = entorno();
    const { tripId } = e.crear();
    gastoDe(e.db, tripId, "g1");
    campo(e.db, tripId, "expense", "roto", "monto_minor", 1000); // le falta la moneda, el momento y el día
    const gastos = e.lector.detalle(tripId)?.gastos ?? [];
    expect(gastos.map((g) => g.id)).toEqual(["g1"]);
    expect(gastos[0]?.autor).toBeNull();
    expect(gastos[0]).toMatchObject({ categoriaId: "otro", concepto: null, eliminado: false, comprobantes: 0 });
  });
});

describe("LectorSqlite: las operaciones de un gasto", () => {
  it("se buscan por índice, sin recorrer el registro del viaje ni el de los demás", async () => {
    const { CONSULTAS_DEL_LECTOR } = await import("../../../src/almacen/asistente/lectorSqlite.js");
    const e = entorno();
    const plan = (e.db.prepare(`EXPLAIN QUERY PLAN ${CONSULTAS_DEL_LECTOR.operacionesDelGasto}`).all("v", "g", "v", "g") as { detail: string }[]).map((f) => f.detail).join(" | ");
    expect(plan).toContain("ix_op_entidad (trip_id=? AND entity_type=? AND entity_id=?)");
    expect(plan).toContain("ix_op_padre");
    expect(plan).not.toContain("SCAN");
  });
});

describe("LectorSqlite: lo que hace falta para copiar a la app", () => {
  it("las categorías van en el orden de la app, la papelera trae quién borró y cuándo, y el cierre a mano su momento", async () => {
    const { viajeDeEjemplo } = await import("../../ayudas/viajeDeEjemplo.js");
    const v = viajeDeEjemplo();
    const nombres = () => v.lector.detalle(v.tripId)!.categorias.map((c) => c.nombre);
    expect(nombres().at(-1)).toBe("Otro");
    const gasto = v.lector.detalle(v.tripId)!.gastos.find((g) => !g.eliminado)!;
    v.operar("mama", "expense.delete", "expense", gasto.id, { eliminado: 1 });
    const borrado = v.lector.detalle(v.tripId)!.gastos.find((g) => g.id === gasto.id)!.borrado;
    expect(borrado?.marca).toMatch(/^[0-9a-f]{13}-/);
    expect(borrado?.por).toBe(v.lector.detalle(v.tripId)!.integrantes.find((i) => i.apodo === "Mamá")!.id);
    expect(v.lector.detalle(v.tripId)!.cerradoAManoDesde).toBeNull();
    v.operar("papa", "trip.update", "trip", v.tripId, { estado_manual: "CERRADO" });
    expect(v.lector.detalle(v.tripId)!.cerradoAManoDesde).toEqual(expect.any(Number));
    // reabierto y vuelto a cerrar: vale el cierre nuevo, no el de antes
    const primero = v.lector.detalle(v.tripId)!.cerradoAManoDesde as number;
    v.operar("papa", "trip.update", "trip", v.tripId, { estado_manual: "EN_CURSO" }, 60_000);
    v.operar("papa", "trip.update", "trip", v.tripId, { estado_manual: "CERRADO" }, 120_000);
    expect(v.lector.detalle(v.tripId)!.cerradoAManoDesde).toBeGreaterThan(primero);
  });
});

describe("LectorSqlite: el orden de las categorías con «Otro» último", () => {
  it("una sin ordenar va antes de «Otro» cuando «Otro» quedó último", async () => {
    const { viajeDeEjemplo } = await import("../../ayudas/viajeDeEjemplo.js");
    const v = viajeDeEjemplo();
    const antes = v.lector.detalle(v.tripId)!.categorias;
    antes.forEach((c, i) => v.operar("papa", "category.update", "category", c.id, { orden: c.id === "otro" ? 999 : i }));
    v.operar("papa", "category.create", "category", "018f3a6e-4000-7000-8000-000000000001", { nombre: "Zzz", color: "#E8E4F3", emoji: "x" });
    expect(v.lector.detalle(v.tripId)!.categorias.slice(-2).map((c) => c.nombre)).toEqual(["Zzz", "Otro"]);
  });
});
