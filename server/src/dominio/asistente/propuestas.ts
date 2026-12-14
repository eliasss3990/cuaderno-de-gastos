// Los cambios que el asistente propone. No toca ningún gasto: guarda lo propuesto para que el celular lo muestre, la persona
// lo confirme o lo cancele, y el asistente sepa después qué se decidió.

export type TipoDePropuesta = "cargar" | "editar" | "papelera" | "restaurar";
export type EstadoDePropuesta = "pendiente" | "confirmada" | "cancelada" | "descartada";

/** Los datos de un gasto como los guarda el celular; en una edición solo viajan los que cambian. */
export type CamposPropuestos = Readonly<Record<string, string | number | null>>;

export interface PropuestaNueva {
  readonly tipo: TipoDePropuesta;
  readonly viajeId: string;
  readonly gastoId: string;
  readonly datos: CamposPropuestos;
  /** Cómo estaba el gasto al proponer: si al confirmar ya cambió, no se aplica. */
  readonly antes: CamposPropuestos;
  readonly sinUbicacion: boolean;
  /** Una línea que la describe, para recordársela al asistente. */
  readonly resumen: string;
}

export interface Propuesta extends PropuestaNueva {
  readonly id: string;
  readonly idCliente: string;
  readonly estado: EstadoDePropuesta;
}

export interface RepositorioDePropuestas {
  guardar(persona: string, propuesta: Propuesta, ahoraMs: number): void;
  /** Las pendientes dejan de valer; las del mensaje `salvo` no se tocan (es un reintento). */
  descartarPendientes(persona: string, salvo?: string): void;
  delMensaje(persona: string, idCliente: string): Propuesta[];
  deMensajes(persona: string, idsCliente: readonly string[]): Propuesta[];
  /** Las últimas, de la más nueva a la más vieja. */
  recientes(persona: string, cuantas: number): Propuesta[];
  estadoDe(persona: string, id: string): EstadoDePropuesta | undefined;
  /** Cancelar, solo si seguía pendiente; confirmar, también si se había descartado: el celular ya guardó el cambio. */
  decidir(persona: string, id: string, estado: "confirmada" | "cancelada"): boolean;
  borrarDe(persona: string): void;
}

/** Lo que viaja al celular. */
export function aCelular(p: Propuesta) {
  return { id: p.id, tipo: p.tipo, estado: p.estado, id_cliente: p.idCliente, viaje_id: p.viajeId, gasto_id: p.gastoId, datos: p.datos, antes: p.antes, sin_ubicacion: p.sinUbicacion };
}
export type PropuestaDelCelular = ReturnType<typeof aCelular>;

const RECIENTES = 5;

export class ServicioDePropuestas {
  /** Qué mensaje está contestando cada persona: una propuesta se ata a él. Hay una sola respuesta a la vez por persona. */
  private readonly turnos = new Map<string, string>();
  private readonly porAvisar = new Map<string, Propuesta[]>();

  constructor(
    private readonly repositorio: RepositorioDePropuestas,
    private readonly nuevoId: () => string,
    private readonly ahora: () => number,
  ) {}

  /**
   * Llega un mensaje: desde ahora lo que se proponga es suyo. Todavía no descarta nada, porque el servicio puede
   * rechazarlo (está contestando otro): con `aceptado` se descarta lo que esperaba y con `rechazado` todo sigue igual.
   * Repetir el mismo (reintento) vuelve a avisar su tarjeta.
   */
  abrirTurno(persona: string, idCliente: string): { aceptado: () => void; rechazado: () => void } {
    const anterior = this.turnos.get(persona);
    this.turnos.set(persona, idCliente);
    return {
      aceptado: () => {
        this.repositorio.descartarPendientes(persona, idCliente);
        this.porAvisar.set(persona, this.repositorio.delMensaje(persona, idCliente).filter((p) => p.estado === "pendiente"));
      },
      rechazado: () => {
        if (anterior === undefined) this.turnos.delete(persona);
        else this.turnos.set(persona, anterior);
      },
    };
  }

  /** Null si no hay un mensaje al que atarla. De a una: la nueva reemplaza a la que esperaba. */
  crear(persona: string, nueva: PropuestaNueva): Propuesta | null {
    const idCliente = this.turnos.get(persona);
    if (idCliente === undefined) return null;
    const propuesta: Propuesta = { ...nueva, id: this.nuevoId(), idCliente, estado: "pendiente" };
    this.repositorio.descartarPendientes(persona);
    this.repositorio.guardar(persona, propuesta, this.ahora());
    this.porAvisar.set(persona, [propuesta]);
    return propuesta;
  }

  /** Las que todavía no se le mandaron al celular. */
  avisos(persona: string): PropuestaDelCelular[] {
    const pendientes = this.porAvisar.get(persona) ?? [];
    this.porAvisar.delete(persona);
    return pendientes.map(aCelular);
  }

  /** `viajes`: los que la persona puede ver hoy; de los demás no se devuelve nada. */
  deMensajes(persona: string, idsCliente: readonly string[], viajes: ReadonlySet<string>): PropuestaDelCelular[] {
    return this.repositorio.deMensajes(persona, idsCliente).filter((p) => viajes.has(p.viajeId)).map(aCelular);
  }

  decidir(persona: string, id: string, estado: "confirmada" | "cancelada"): "hecho" | "no_existe" | "ya_decidida" {
    if (this.repositorio.decidir(persona, id, estado)) return "hecho";
    const actual = this.repositorio.estadoDe(persona, id);
    // repetir la misma decisión (se cortó la respuesta) no es un error
    return actual === undefined ? "no_existe" : actual === estado ? "hecho" : "ya_decidida";
  }

  /** Lo que se le cuenta al asistente sobre lo que propuso antes. */
  paraElAsistente(persona: string, idCliente: string, viajes: ReadonlySet<string>): { propuesta: string; resultado: string }[] {
    const resultado: Readonly<Record<EstadoDePropuesta, string>> = {
      pendiente: "sin decidir, no se guardó",
      confirmada: "confirmada: se guardó",
      cancelada: "cancelada: no se guardó",
      descartada: "descartada sin confirmar: no se guardó",
    };
    // la que espera se va a descartar con este mensaje, salvo que sea del que se reintenta: esa sigue sin decidir
    return this.repositorio
      .recientes(persona, RECIENTES)
      .reverse()
      .filter((p) => viajes.has(p.viajeId) && (p.idCliente !== idCliente || p.estado !== "pendiente"))
      .map((p) => ({ propuesta: p.resumen, resultado: resultado[p.estado === "pendiente" ? "descartada" : p.estado] }));
  }

  borrarDe(persona: string): void {
    this.porAvisar.delete(persona);
    this.repositorio.borrarDe(persona);
  }
}
