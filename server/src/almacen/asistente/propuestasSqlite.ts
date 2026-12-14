// Las propuestas del asistente en la base.

import type { Database, Statement } from "better-sqlite3";
import type { EstadoDePropuesta, Propuesta, RepositorioDePropuestas } from "../../dominio/asistente/propuestas.js";

const COLUMNAS = "id, id_cliente, estado, contenido";

interface Fila {
  readonly id: string;
  readonly id_cliente: string;
  readonly estado: EstadoDePropuesta;
  readonly contenido: string;
}

export class PropuestasSqlite implements RepositorioDePropuestas {
  private readonly preparadas = new Map<string, Statement>();

  constructor(private readonly db: Database) {}

  private sql(texto: string): Statement {
    let s = this.preparadas.get(texto);
    if (s === undefined) this.preparadas.set(texto, (s = this.db.prepare(texto)));
    return s;
  }

  private leer(f: Fila): Propuesta {
    return { ...(JSON.parse(f.contenido) as Omit<Propuesta, "id" | "idCliente" | "estado">), id: f.id, idCliente: f.id_cliente, estado: f.estado };
  }

  guardar(persona: string, p: Propuesta, ahoraMs: number): void {
    const { id, idCliente, estado, ...contenido } = p;
    this.sql("INSERT INTO asistente_propuesta (id, persona, trip_id, id_cliente, estado, contenido, creada_en) VALUES (?, ?, ?, ?, ?, ?, ?)").run(id, persona, p.viajeId, idCliente, estado, JSON.stringify(contenido), ahoraMs);
  }

  descartarPendientes(persona: string, salvo = ""): void {
    this.sql("UPDATE asistente_propuesta SET estado = 'descartada' WHERE persona = ? AND estado = 'pendiente' AND id_cliente <> ?").run(persona, salvo);
  }

  delMensaje(persona: string, idCliente: string): Propuesta[] {
    return (this.sql(`SELECT ${COLUMNAS} FROM asistente_propuesta WHERE persona = ? AND id_cliente = ? ORDER BY creada_en, id`).all(persona, idCliente) as Fila[]).map((f) => this.leer(f));
  }

  deMensajes(persona: string, idsCliente: readonly string[]): Propuesta[] {
    return [...new Set(idsCliente)].flatMap((id) => this.delMensaje(persona, id));
  }

  recientes(persona: string, cuantas: number): Propuesta[] {
    return (this.sql(`SELECT ${COLUMNAS} FROM asistente_propuesta WHERE persona = ? ORDER BY creada_en DESC, id DESC LIMIT ?`).all(persona, cuantas) as Fila[]).map((f) => this.leer(f));
  }

  estadoDe(persona: string, id: string): EstadoDePropuesta | undefined {
    return (this.sql("SELECT estado FROM asistente_propuesta WHERE persona = ? AND id = ?").get(persona, id) as { estado: EstadoDePropuesta } | undefined)?.estado;
  }

  decidir(persona: string, id: string, estado: "confirmada" | "cancelada"): boolean {
    return this.sql("UPDATE asistente_propuesta SET estado = ? WHERE persona = ? AND id = ? AND (estado = 'pendiente' OR (estado = 'descartada' AND ? = 'confirmada'))").run(estado, persona, id, estado).changes > 0;
  }

  borrarDe(persona: string): void {
    this.sql("DELETE FROM asistente_propuesta WHERE persona = ?").run(persona);
  }
}
