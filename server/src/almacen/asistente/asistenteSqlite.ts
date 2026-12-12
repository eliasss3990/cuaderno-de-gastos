// El asistente sobre SQLite: qué dispositivos son de cada persona y el interruptor. Cada pedido es una lectura puntual con índice.

import type { Database, Statement } from "better-sqlite3";
import type { DispositivoDeUnaPersona, Interruptor, RepositorioDePersonas, ResultadoDeLigar } from "../../dominio/asistente/persona.js";

/** Consultas que deben usar un índice (la prueba de migraciones comprueba su plan). */
export const CONSULTAS_ASISTENTE = {
  personaDe: "SELECT persona FROM asistente_persona_dispositivo WHERE device_id = ?",
  dispositivosDe: `SELECT d.device_id, d.trip_id, d.member_id FROM asistente_persona_dispositivo p JOIN device d ON d.device_id = p.device_id
                   WHERE p.persona = ? AND d.revocado_en IS NULL ORDER BY d.creado_en, d.device_id`,
} as const;

const PARAMETRO = "asistente_activo";

export class PersonasSqlite implements RepositorioDePersonas {
  private readonly preparadas = new Map<string, Statement>();

  constructor(private readonly db: Database) {}

  ligar(deviceId: string, persona: string, ahoraMs: number): ResultadoDeLigar {
    // lo normal es que ya esté ligado: se lee primero para no tomar el bloqueo de escritura en cada pedido
    const actual = this.personaDe(deviceId);
    if (actual !== undefined) return actual === persona ? "ya_ligado" : "otra_persona";
    // si dos pedidos del mismo dispositivo llegan juntos, gana uno y el otro lee lo que quedó. Solo se ignora el conflicto de clave: una huella inválida falla
    const insertadas = this.sql("INSERT INTO asistente_persona_dispositivo (device_id, persona, creado_en) VALUES (?, ?, ?) ON CONFLICT (device_id) DO NOTHING").run(deviceId, persona, ahoraMs).changes;
    if (insertadas > 0) return "ligado";
    return this.personaDe(deviceId) === persona ? "ya_ligado" : "otra_persona";
  }

  personaDe(deviceId: string): string | undefined {
    return (this.sql(CONSULTAS_ASISTENTE.personaDe).get(deviceId) as { persona: string } | undefined)?.persona;
  }

  dispositivosActivosDe(persona: string): DispositivoDeUnaPersona[] {
    const filas = this.sql(CONSULTAS_ASISTENTE.dispositivosDe).all(persona) as { device_id: string; trip_id: string; member_id: string }[];
    return filas.map((f) => ({ deviceId: f.device_id, tripId: f.trip_id, memberId: f.member_id }));
  }

  /** Suelta un dispositivo para que pueda ligarse a otra persona (la administración, por ejemplo tras reinstalar la app). */
  desligar(deviceId: string): boolean {
    return this.sql("DELETE FROM asistente_persona_dispositivo WHERE device_id = ?").run(deviceId).changes > 0;
  }

  /** Cuántas personas hay ligadas y cuántos dispositivos activos suman (para la administración). */
  contar(): { personas: number; dispositivos: number } {
    const f = this.sql(
      `SELECT COUNT(DISTINCT p.persona) AS personas, COUNT(*) AS dispositivos FROM asistente_persona_dispositivo p JOIN device d ON d.device_id = p.device_id WHERE d.revocado_en IS NULL`,
    ).get() as { personas: number; dispositivos: number };
    return f;
  }

  private sql(texto: string): Statement {
    let s = this.preparadas.get(texto);
    if (s === undefined) {
      s = this.db.prepare(texto);
      this.preparadas.set(texto, s);
    }
    return s;
  }
}

/** Vive en `servidor_parametro`: la administración corre en otro proceso y el servidor lo lee en cada pedido. */
export class InterruptorSqlite implements Interruptor {
  private lectura: Statement | undefined;

  constructor(private readonly db: Database) {}

  activo(): boolean {
    this.lectura ??= this.db.prepare("SELECT valor FROM servidor_parametro WHERE clave = ?");
    const fila = this.lectura.get(PARAMETRO) as { valor: string } | undefined;
    // cualquier valor que no sea exactamente "1" cuenta como apagado
    return fila?.valor === "1";
  }

  fijar(encendido: boolean): void {
    this.db.prepare("INSERT INTO servidor_parametro (clave, valor) VALUES (?, ?) ON CONFLICT (clave) DO UPDATE SET valor = excluded.valor").run(PARAMETRO, encendido ? "1" : "0");
  }
}
