// La vista de cada viaje leída de las entidades guardadas. Se guarda en memoria hasta que el viaje cambia (su última operación
// aceptada); solo se mantienen los últimos viajes consultados, porque el servidor tiene poca memoria.

import type { Database, Statement } from "better-sqlite3";
import type { LectorDeViajes, MonedaDelViaje, VistaDelViaje } from "../../dominio/asistente/vista.js";

/** Cuántos viajes se conservan leídos. */
export const VIAJES_EN_MEMORIA = 2;

type Campos = ReadonlyMap<string, unknown>;

export class LectorSqlite implements LectorDeViajes {
  private readonly leidos = new Map<string, { readonly cabeza: number; readonly vista: VistaDelViaje | null }>();
  private readonly preparadas = new Map<string, Statement>();

  constructor(
    private readonly db: Database,
    private readonly maxEnMemoria = VIAJES_EN_MEMORIA,
  ) {}

  vista(tripId: string): VistaDelViaje | null {
    const cabeza = this.cabeza(tripId);
    const guardada = this.leidos.get(tripId);
    if (guardada?.cabeza === cabeza) {
      // se vuelve a poner al final: es el más reciente
      this.leidos.delete(tripId);
      this.leidos.set(tripId, guardada);
      return guardada.vista;
    }
    const vista = this.leer(tripId);
    this.leidos.delete(tripId);
    this.leidos.set(tripId, { cabeza, vista });
    while (this.leidos.size > this.maxEnMemoria) this.leidos.delete(this.leidos.keys().next().value as string);
    return vista;
  }

  /** Cuántos viajes hay leídos en memoria (para las pruebas y la administración). */
  get enMemoria(): number {
    return this.leidos.size;
  }

  private cabeza(tripId: string): number {
    return (this.sql("SELECT COALESCE(MAX(server_seq), 0) AS cabeza FROM op WHERE trip_id = ?").get(tripId) as { cabeza: number }).cabeza;
  }

  private leer(tripId: string): VistaDelViaje | null {
    // una sola lectura: el servidor puede estar escribiendo al mismo tiempo
    return this.db.transaction((): VistaDelViaje | null => {
      const viaje = this.campos(tripId, "trip").get(tripId);
      const zona = viaje?.get("zona_horaria");
      if (viaje === undefined || typeof zona !== "string") return null;
      const texto = (campo: string): string | null => {
        const v = viaje.get(campo);
        return typeof v === "string" ? v : null;
      };
      const manual = texto("estado_manual");
      const monedas: MonedaDelViaje[] = [...this.campos(tripId, "trip_currency")]
        .map(([codigo, c]) => ({
          codigo,
          simbolo: typeof c.get("simbolo") === "string" ? (c.get("simbolo") as string) : codigo,
          decimales: typeof c.get("decimales") === "number" ? (c.get("decimales") as number) : 0,
          habilitada: c.get("habilitada") === 1,
          topeMinor: typeof c.get("tope_minor") === "number" ? (c.get("tope_minor") as number) : null,
          efectivoInicialMinor: typeof c.get("efectivo_inicial_minor") === "number" ? (c.get("efectivo_inicial_minor") as number) : null,
        }))
        .sort((a, b) => a.codigo.localeCompare(b.codigo));
      return {
        id: tripId,
        nombre: texto("nombre") ?? "",
        fechaInicio: texto("fecha_inicio"),
        fechaFin: texto("fecha_fin"),
        zonaHoraria: zona,
        estadoManual: manual === "EN_CURSO" || manual === "CERRADO" ? manual : null,
        objetivos: texto("objetivos"),
        monedas,
        integrantes: this.contar(tripId, "member"),
        cantidadDeGastos: this.gastosActivos(tripId),
      };
    })();
  }

  /** Los campos de todas las entidades de un tipo, por id. */
  private campos(tripId: string, tipo: string): ReadonlyMap<string, Campos> {
    const filas = this.sql("SELECT id, campo, valor FROM entity_field WHERE trip_id = ? AND tipo = ?").all(tripId, tipo) as { id: string; campo: string; valor: string }[];
    const porId = new Map<string, Map<string, unknown>>();
    for (const f of filas) {
      let valor: unknown;
      try {
        valor = JSON.parse(f.valor);
      } catch {
        continue; // un valor que no se lee se ignora: la base lo escribe siempre como JSON
      }
      const campos = porId.get(f.id) ?? new Map<string, unknown>();
      campos.set(f.campo, valor);
      porId.set(f.id, campos);
    }
    return porId;
  }

  private contar(tripId: string, tipo: string): number {
    return (this.sql("SELECT COUNT(*) AS n FROM entity WHERE trip_id = ? AND tipo = ?").get(tripId, tipo) as { n: number }).n;
  }

  private gastosActivos(tripId: string): number {
    return (
      this.sql(
        `SELECT COUNT(*) AS n FROM entity e WHERE e.trip_id = ? AND e.tipo = 'expense' AND NOT EXISTS (
           SELECT 1 FROM entity_field f WHERE f.trip_id = e.trip_id AND f.tipo = 'expense' AND f.id = e.id AND f.campo = 'eliminado' AND f.valor = '1')`,
      ).get(tripId) as { n: number }
    ).n;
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
