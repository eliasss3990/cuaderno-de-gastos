// Lo que el asistente puede ver de un viaje, ya leído y con tipos. Las herramientas piden la vista y nunca tocan la base: así se
// prueban sobre datos armados a mano y la forma de guardar queda en un solo lugar.

export interface MonedaDelViaje {
  readonly codigo: string;
  readonly simbolo: string;
  readonly decimales: number;
  readonly habilitada: boolean;
  readonly topeMinor: number | null;
  readonly efectivoInicialMinor: number | null;
  /** Cuándo se fijó el efectivo inicial (ms): vale para el viaje sin fecha de inicio. */
  readonly efectivoInicialEn?: number | null;
}

export interface VistaDelViaje {
  readonly id: string;
  readonly nombre: string;
  readonly fechaInicio: string | null;
  readonly fechaFin: string | null;
  readonly zonaHoraria: string;
  readonly estadoManual: "EN_CURSO" | "CERRADO" | null;
  readonly objetivos: string | null;
  readonly monedas: readonly MonedaDelViaje[];
  readonly integrantes: number;
  /** Sin los de la papelera. */
  readonly cantidadDeGastos: number;
}

export interface IntegranteVisto {
  readonly id: string;
  readonly apodo: string;
  readonly emoji: string;
  readonly esOrganizador: boolean;
  /** Le sacaron el celular y no tiene otro. Sigue acá para poder nombrarlo en lo que hizo. */
  readonly yaNoEsta?: boolean;
}

export interface CategoriaVista {
  readonly id: string;
  readonly nombre: string;
  readonly emoji: string;
  readonly archivada: boolean;
}

/** Un gasto tal como está guardado, con quién lo cargó y cuántos comprobantes tiene (sin los quitados). */
export interface GastoVisto {
  readonly id: string;
  readonly montoMinor: number;
  readonly moneda: string;
  readonly categoriaId: string;
  /** Cuándo pasó (ms epoch UTC). */
  readonly cuandoOcurrio: number;
  /** El día al que cuenta (AAAA-MM-DD, en la zona del viaje). */
  readonly diaImputado: string;
  readonly concepto: string | null;
  readonly lugar: string | null;
  readonly metodoPago: string | null;
  readonly aliasTarjeta: string | null;
  readonly nota: string | null;
  /** En la papelera: se puede restaurar. */
  readonly eliminado: boolean;
  /** El integrante que lo cargó (el de la operación que lo creó), o null si no se sabe. */
  readonly autor: string | null;
  readonly lat: number | null;
  readonly lon: number | null;
  readonly precisionM: number | null;
  readonly comprobantes: number;
  /** Si está en la papelera: la marca de cuándo se borró y quién lo hizo. */
  readonly borrado?: { readonly marca: string; readonly por: string | null };
}

export interface GastoFijoVisto {
  readonly id: string;
  readonly nombre: string;
  readonly moneda: string;
  readonly montoUnitarioMinor: number;
  readonly cantidad: number;
  readonly unidad: string | null;
  readonly categoriaId: string | null;
  readonly metodoPago: string | null;
  readonly aliasTarjeta: string | null;
  readonly lugar: string | null;
  readonly nota: string | null;
  /** Cuándo se marcó pagado (ms); null si está pendiente. */
  readonly pagadoEn: number | null;
}

export interface MovimientoVisto {
  readonly id: string;
  readonly tipo: "CAMBIO" | "RETIRO" | "AJUSTE";
  readonly cuando: number;
  readonly nota: string | null;
  readonly monedaSale: string | null;
  readonly montoSaleMinor: number | null;
  readonly monedaEntra: string | null;
  readonly montoEntraMinor: number | null;
  readonly monedaAjuste: string | null;
  readonly saldoAjusteMinor: number | null;
}

/** Todo lo de un viaje que hace falta para consultar sus gastos. Los gastos van del más reciente al más viejo, como en la app. */
export interface DetalleDelViaje {
  readonly viaje: VistaDelViaje;
  readonly integrantes: readonly IntegranteVisto[];
  readonly categorias: readonly CategoriaVista[];
  readonly gastos: readonly GastoVisto[];
  readonly fijos?: readonly GastoFijoVisto[];
  readonly movimientos?: readonly MovimientoVisto[];
  /** Desde cuándo (ms) está cerrado a mano; los días dejan de sumar ahí, como en la app. */
  readonly cerradoAManoDesde?: number | null;
}

/** Una operación guardada de un gasto o de sus comprobantes, para reconstruir su historial. */
export interface OperacionDeGasto {
  readonly tipo: string;
  /** La marca (reloj híbrido) que dice cuándo valió. */
  readonly marca: string;
  /** Null si se redactó: hubo un cambio pero el detalle ya no está. */
  readonly payload: Readonly<Record<string, unknown>> | null;
  /** El integrante que la hizo. */
  readonly autor: string;
}

/** De dónde sale lo de un viaje; `null` si el viaje no existe (o se borró). */
export interface LectorDeViajes {
  /** Lo liviano: el plan y cuántos gastos hay. Alcanza para listar viajes. */
  vista(tripId: string): VistaDelViaje | null;
  /** Lo completo: integrantes, categorías y gastos. */
  detalle(tripId: string): DetalleDelViaje | null;
  /** Las operaciones de un gasto y de sus comprobantes. */
  operacionesDelGasto(tripId: string, gastoId: string): readonly OperacionDeGasto[];
}
