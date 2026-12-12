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
