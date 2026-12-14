// La vista de cada viaje leída de las entidades guardadas. Se guarda en memoria hasta que el viaje cambia (su última operación
// aceptada); solo se mantienen los últimos viajes consultados, porque el servidor tiene poca memoria.

import type { Database, Statement } from "better-sqlite3";
import type { 
  CategoriaVista, 
  DetalleDelViaje, 
  GastoVisto, 
  IntegranteVisto, 
  LectorDeViajes, 
  MonedaDelViaje,
  GastoFijoVisto,
  MovimientoVisto,
  OperacionDeGasto, 
  VistaDelViaje 
} from "../../dominio/asistente/vista.js";

/** Cuántos viajes se conservan leídos. */
export const VIAJES_EN_MEMORIA = 2;

type Campos = ReadonlyMap<string, unknown>;

/**
 * El orden de las categorías en la app: el elegido; las que nadie ordenó, después y por nombre; si «Otro» quedó último,
 * antes que él (y sin ningún orden, «Otro» al final).
 */
function enOrdenDeLaApp(todas: readonly (CategoriaVista & { readonly orden: number | null })[]): CategoriaVista[] {
  const porNombre = [...todas].sort((a, b) => a.nombre.localeCompare(b.nombre) || a.id.localeCompare(b.id));
  const esOtro = (c: CategoriaVista): number => (c.id === "otro" ? 1 : 0);
  const ordenadas = porNombre.filter((c) => c.orden !== null).sort((a, b) => (a.orden as number) - (b.orden as number) || esOtro(a) - esOtro(b));
  const sueltas = porNombre.filter((c) => c.orden === null && c.id !== "otro");
  const otroSuelto = porNombre.filter((c) => c.orden === null && c.id === "otro");
  const ultima = [...ordenadas].reverse().find((c) => !c.archivada);
  const armadas = ultima?.id !== "otro" ? [...ordenadas, ...sueltas, ...otroSuelto] : [...ordenadas.slice(0, ordenadas.indexOf(ultima)), ...sueltas, ...ordenadas.slice(ordenadas.indexOf(ultima))];
  return armadas.map(({ id, nombre, emoji, archivada }) => ({ id, nombre, emoji, archivada }));
}

/** Consultas que deben usar un índice (la prueba comprueba su plan). Sin `INDEXED BY`, SQLite recorre todas las operaciones del viaje. */
export const CONSULTAS_DEL_LECTOR = {
  operacionesDelGasto: `SELECT type, hlc, payload, member_id FROM op INDEXED BY ix_op_entidad WHERE trip_id = ? AND entity_type = 'expense' AND entity_id = ?
    UNION ALL SELECT type, hlc, payload, member_id FROM op INDEXED BY ix_op_padre WHERE trip_id = ? AND padre_id = ? AND entity_type = 'attachment'`,
} as const;

export class LectorSqlite implements LectorDeViajes {
  private readonly leidos = new Map<string, { readonly cabeza: string; readonly vista: VistaDelViaje | null }>();
  private readonly detalles = new Map<string, { readonly cabeza: string; readonly detalle: DetalleDelViaje | null }>();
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

  detalle(tripId: string): DetalleDelViaje | null {
    const cabeza = this.cabeza(tripId);
    const guardado = this.detalles.get(tripId);
    if (guardado?.cabeza === cabeza) {
      this.detalles.delete(tripId);
      this.detalles.set(tripId, guardado);
      return guardado.detalle;
    }
    const detalle = this.leerDetalle(tripId);
    this.detalles.delete(tripId);
    this.detalles.set(tripId, { cabeza, detalle });
    while (this.detalles.size > this.maxEnMemoria) 
      this.detalles.delete(this.detalles.keys().next().value as string);
    return detalle;
  }

  /** Se lee a pedido y no se guarda: es raro y son pocas filas. Las de los comprobantes cuelgan del gasto. */
  operacionesDelGasto(tripId: string, gastoId: string): OperacionDeGasto[] {
    const filas = this.sql(CONSULTAS_DEL_LECTOR.operacionesDelGasto).all(tripId, gastoId, tripId, gastoId) as { type: string; hlc: string; payload: string | null; member_id: string }[];
    return filas.map((f) => ({ tipo: f.type, marca: f.hlc, payload: f.payload === null ? null : (JSON.parse(f.payload) as Record<string, unknown>), autor: f.member_id }));
  }

  /** Cuántos viajes hay leídos en memoria (para las pruebas y la administración). */
  get enMemoria(): number {
    return this.leidos.size;
  }

  /** Lo que invalida lo leído: la última operación y los celulares (sacar o volver a entrar no crea ninguna). */
  private cabeza(tripId: string): string {
    const ops = this.sql("SELECT COALESCE(MAX(server_seq), 0) AS cabeza FROM op WHERE trip_id = ?").get(tripId) as { cabeza: number };
    const celulares = this.sql("SELECT COUNT(*) AS todos, COUNT(revocado_en) AS sacados FROM device WHERE trip_id = ?").get(tripId) as { todos: number; sacados: number };
    return `${ops.cabeza}/${celulares.todos}/${celulares.sacados}`;
  }

  /** Los integrantes a los que se les sacó el celular y no tienen otro; quien organiza nunca cuenta como sacado. */
  private sacados(tripId: string): Set<string> {
    const organiza = this.campos(tripId, "member");
    const filas = this.sql("SELECT member_id FROM device WHERE trip_id = ? GROUP BY member_id HAVING COUNT(*) = COUNT(revocado_en)").all(tripId) as { member_id: string }[];
    return new Set(filas.map((f) => f.member_id).filter((id) => organiza.get(id) !== undefined && organiza.get(id)?.get("es_organizador") !== 1));
  }

  private leerDetalle(tripId: string): DetalleDelViaje | null {
    const viaje = this.vista(tripId);
    if (viaje === null) return null;
    // una sola lectura: el servidor puede estar escribiendo al mismo tiempo
    return this.db.transaction((): DetalleDelViaje => {
      const texto = (c: Campos, campo: string): string | null => (typeof c.get(campo) === "string" ? (c.get(campo) as string) : null);
      const numero = (c: Campos, campo: string): number | null => (typeof c.get(campo) === "number" ? (c.get(campo) as number) : null);
      const sacados = this.sacados(tripId);
      const integrantes: IntegranteVisto[] = [...this.campos(tripId, "member")]
        .map(([id, c]) => ({ id, apodo: texto(c, "apodo") ?? "", emoji: texto(c, "emoji") ?? "", esOrganizador: c.get("es_organizador") === 1, yaNoEsta: sacados.has(id) }))
        .sort((a, b) => a.apodo.localeCompare(b.apodo) || a.id.localeCompare(b.id));
      const categorias = enOrdenDeLaApp([...this.campos(tripId, "category")].map(([id, c]) => ({ id, nombre: texto(c, "nombre") ?? "", emoji: texto(c, "emoji") ?? "", archivada: c.get("archivada") === 1, orden: numero(c, "orden") })));
      // quién cargó cada gasto: el integrante de la operación que lo creó
      const autores = new Map<string, string>();
      for (const f of this.sql("SELECT entity_id, member_id FROM op WHERE trip_id = ? AND entity_type = 'expense' AND type = 'expense.create'").all(tripId) as { entity_id: string; member_id: string }[]) autores.set(f.entity_id, f.member_id);
      // para la papelera: quién borró cada uno y cuándo (la marca más nueva)
      const borrados = new Map<string, { marca: string; por: string }>();
      for (const f of this.sql("SELECT entity_id, member_id, hlc FROM op WHERE trip_id = ? AND entity_type = 'expense' AND type = 'expense.delete'").all(tripId) as { entity_id: string; member_id: string; hlc: string }[]) {
        if (f.hlc > (borrados.get(f.entity_id)?.marca ?? "")) borrados.set(f.entity_id, { marca: f.hlc, por: f.member_id });
      }
      const cierre = this.sql("SELECT desde_ms FROM trip_closed_interval WHERE trip_id = ? AND hasta_ms IS NULL AND causa = 'MANUAL'").get(tripId) as { desde_ms: number } | undefined;
      const comprobantes = new Map<string, number>();
      for (const c of this.campos(tripId, "attachment").values()) {
        const dueno = texto(c, "owner_id");
        if (dueno !== null && c.get("owner_tipo") === "EXPENSE" && c.get("quitado") !== 1) comprobantes.set(dueno, (comprobantes.get(dueno) ?? 0) + 1);
      }
      const gastos: GastoVisto[] = [];
      for (const [id, c] of this.campos(tripId, "expense")) {
        const monto = numero(c, "monto_minor");
        const moneda = texto(c, "moneda");
        const cuando = numero(c, "cuando_ocurrio");
        const dia = texto(c, "dia_imputado");
        // un gasto sin lo obligatorio no se puede mostrar: no existe para el asistente
        if (monto === null || moneda === null || cuando === null || dia === null) continue;
        gastos.push({
          id,
          montoMinor: monto,
          moneda,
          categoriaId: texto(c, "categoria_id") ?? "otro",
          cuandoOcurrio: cuando,
          diaImputado: dia,
          concepto: texto(c, "concepto"),
          lugar: texto(c, "lugar"),
          metodoPago: texto(c, "metodo_pago"),
          aliasTarjeta: texto(c, "alias_tarjeta"),
          nota: texto(c, "nota"),
          eliminado: c.get("eliminado") === 1,
          autor: autores.get(id) ?? null,
          lat: numero(c, "lat"),
          lon: numero(c, "lon"),
          precisionM: numero(c, "precision_m"),
          comprobantes: comprobantes.get(id) ?? 0,
          ...(c.get("eliminado") === 1 ? { borrado: borrados.get(id) ?? { marca: "", por: null } } : {}),
        });
      }
      const fijos: GastoFijoVisto[] = [];
      for (const [id, c] of this.campos(tripId, "fixed_cost")) {
        const nombre = texto(c, "nombre");
        const moneda = texto(c, "moneda");
        const unitario = numero(c, "monto_unitario_minor");
        const cantidad = numero(c, "cantidad");
        if (nombre === null || moneda === null || unitario === null || cantidad === null) continue;
        fijos.push({ id, nombre, moneda, montoUnitarioMinor: unitario, cantidad, unidad: texto(c, "unidad"), categoriaId: texto(c, "categoria_id"), metodoPago: texto(c, "metodo_pago"), aliasTarjeta: texto(c, "alias_tarjeta"), lugar: texto(c, "lugar"), nota: texto(c, "nota"), pagadoEn: numero(c, "pagado_en") });
      }
      fijos.sort((a, b) => a.nombre.localeCompare(b.nombre) || a.id.localeCompare(b.id));
      const movimientos: MovimientoVisto[] = [];
      for (const [id, c] of this.campos(tripId, "cash_movement")) {
        const tipo = texto(c, "tipo");
        const cuando = numero(c, "cuando");
        if ((tipo !== "CAMBIO" && tipo !== "RETIRO" && tipo !== "AJUSTE") || cuando === null) continue;
        movimientos.push({ id, tipo, cuando, nota: texto(c, "nota"), monedaSale: texto(c, "moneda_sale"), montoSaleMinor: numero(c, "monto_sale_minor"), monedaEntra: texto(c, "moneda_entra"), montoEntraMinor: numero(c, "monto_entra_minor"), monedaAjuste: texto(c, "moneda_ajuste"), saldoAjusteMinor: numero(c, "saldo_ajuste_minor") });
      }
      movimientos.sort((a, b) => b.cuando - a.cuando || a.id.localeCompare(b.id));
      // del más reciente al más viejo y, a igualdad, por id: el orden de la app
      gastos.sort((a, b) => b.cuandoOcurrio - a.cuandoOcurrio || a.id.localeCompare(b.id));
      return { viaje, integrantes, categorias, gastos, fijos, movimientos, cerradoAManoDesde: viaje.estadoManual === "CERRADO" ? (cierre?.desde_ms ?? null) : null };
    })();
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
          efectivoInicialEn: typeof c.get("efectivo_inicial_en") === "number" ? (c.get("efectivo_inicial_en") as number) : null,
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
        integrantes: this.contar(tripId, "member") - this.sacados(tripId).size,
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
