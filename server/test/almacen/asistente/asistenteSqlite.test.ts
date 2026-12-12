import { describe, expect, it } from "vitest";
import { abrirBase } from "../../../src/almacen/base/base.js";
import { CONSULTAS_ASISTENTE, InterruptorSqlite, PersonasSqlite } from "../../../src/almacen/asistente/asistenteSqlite.js";
import { IdentidadSqlite } from "../../../src/almacen/identidad/identidadSqlite.js";

const PERSONA_A = "a".repeat(64);
const PERSONA_B = "b".repeat(64);
const huella = (n: number): string => n.toString(16).padStart(64, "0");

function entorno() {
  const db = abrirBase(":memory:");
  const identidad = new IdentidadSqlite(db);
  const personas = new PersonasSqlite(db);
  /** Un dispositivo activo de un viaje. */
  const dispositivo = (n: number, viaje = "viaje") =>
    identidad.crearDispositivo({ deviceId: `d${n}`, tripId: viaje, memberId: `m${n}`, nombre: `Celular ${n}`, tokenHash: huella(n), creadoEn: 1000 + n }, 4);
  return { db, identidad, personas, dispositivo };
}

describe("personas y dispositivos", () => {
  it("la primera vez liga el dispositivo; repetir lo mismo no cambia nada", () => {
    const e = entorno();
    e.dispositivo(1);
    expect(e.personas.ligar("d1", PERSONA_A, 5000)).toBe("ligado");
    expect(e.personas.ligar("d1", PERSONA_A, 9000)).toBe("ya_ligado");
    expect(e.personas.personaDe("d1")).toBe(PERSONA_A);
  });

  it("repetir lo ya ligado no escribe en la base: no toma el bloqueo de escritura en cada pedido", () => {
    const e = entorno();
    e.dispositivo(1);
    e.personas.ligar("d1", PERSONA_A, 5000);
    e.db.pragma("query_only = ON"); // desde acá, cualquier escritura falla
    expect(e.personas.ligar("d1", PERSONA_A, 9000)).toBe("ya_ligado");
    expect(e.personas.ligar("d1", PERSONA_B, 9000)).toBe("otra_persona");
    e.db.pragma("query_only = OFF");
  });

  it("un dispositivo es de una sola persona: otra distinta se rechaza y no pisa a la primera", () => {
    const e = entorno();
    e.dispositivo(1);
    e.personas.ligar("d1", PERSONA_A, 5000);
    expect(e.personas.ligar("d1", PERSONA_B, 6000)).toBe("otra_persona");
    expect(e.personas.personaDe("d1")).toBe(PERSONA_A);
  });

  it("un dispositivo sin ligar no tiene persona", () => {
    expect(entorno().personas.personaDe("d9")).toBeUndefined();
  });

  it("una persona puede tener un dispositivo en cada viaje, y se los ve a todos", () => {
    const e = entorno();
    e.dispositivo(1, "brasil");
    e.dispositivo(2, "bariloche");
    e.dispositivo(3, "brasil");
    e.personas.ligar("d1", PERSONA_A, 1);
    e.personas.ligar("d2", PERSONA_A, 2);
    e.personas.ligar("d3", PERSONA_B, 3);
    expect(e.personas.dispositivosActivosDe(PERSONA_A)).toEqual([
      { deviceId: "d1", tripId: "brasil", memberId: "m1" },
      { deviceId: "d2", tripId: "bariloche", memberId: "m2" },
    ]);
    expect(e.personas.dispositivosActivosDe(PERSONA_B)).toEqual([{ deviceId: "d3", tripId: "brasil", memberId: "m3" }]);
  });

  it("un dispositivo revocado ya no cuenta", () => {
    const e = entorno();
    e.dispositivo(1);
    e.dispositivo(2, "otro");
    e.personas.ligar("d1", PERSONA_A, 1);
    e.personas.ligar("d2", PERSONA_A, 2);
    e.identidad.revocar("d1", 9000);
    expect(e.personas.dispositivosActivosDe(PERSONA_A)).toEqual([{ deviceId: "d2", tripId: "otro", memberId: "m2" }]);
  });

  it("si el dispositivo ya no existe (viaje borrado por el administrador), no aparece", () => {
    const e = entorno();
    e.dispositivo(1);
    e.personas.ligar("d1", PERSONA_A, 1);
    e.db.prepare("DELETE FROM device WHERE device_id = 'd1'").run();
    expect(e.personas.dispositivosActivosDe(PERSONA_A)).toEqual([]);
  });

  it("una persona que no se conoce no tiene dispositivos", () => {
    expect(entorno().personas.dispositivosActivosDe(PERSONA_A)).toEqual([]);
  });

  it("solo guarda la huella de la persona, con la forma que la base exige", () => {
    const e = entorno();
    e.dispositivo(1);
    expect(() => e.personas.ligar("d1", "no-es-una-huella", 1)).toThrow();
    expect(() => e.personas.ligar("d1", "A".repeat(64), 1)).toThrow();
  });

  it("las consultas usan índice", () => {
    const e = entorno();
    const plan = (sql: string, ...args: string[]) => (e.db.prepare(`EXPLAIN QUERY PLAN ${sql}`).all(...args) as { detail: string }[]).map((f) => f.detail).join(" | ");
    expect(plan(CONSULTAS_ASISTENTE.dispositivosDe, PERSONA_A)).toContain("ix_asistente_persona");
    expect(plan(CONSULTAS_ASISTENTE.personaDe, "d1")).toMatch(/PRIMARY KEY|autoindex/);
  });
});

describe("interruptor del asistente", () => {
  it("empieza apagado", () => {
    expect(new InterruptorSqlite(abrirBase(":memory:")).activo()).toBe(false);
  });

  it("se enciende y se apaga, y otra conexión a la misma base lo ve (la administración corre en otro proceso)", () => {
    const db = abrirBase(":memory:");
    const servidor = new InterruptorSqlite(db);
    const administracion = new InterruptorSqlite(db);
    administracion.fijar(true);
    expect(servidor.activo()).toBe(true);
    administracion.fijar(true);
    expect(servidor.activo()).toBe(true);
    administracion.fijar(false);
    expect(servidor.activo()).toBe(false);
  });

  it("un valor raro en la base cuenta como apagado, nunca como encendido", () => {
    const db = abrirBase(":memory:");
    db.prepare("INSERT INTO servidor_parametro (clave, valor) VALUES ('asistente_activo', 'si')").run();
    expect(new InterruptorSqlite(db).activo()).toBe(false);
  });
});
