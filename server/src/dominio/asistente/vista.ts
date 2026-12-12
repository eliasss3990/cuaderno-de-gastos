// Lo que el asistente puede ver de un viaje, ya leído y con tipos. Las herramientas piden la vista y nunca tocan la base: así se
// prueban sobre datos armados a mano y la forma de guardar queda en un solo lugar.

export interface MonedaDelViaje {
  readonly codigo: string;
  readonly simbolo: string;
  readonly decimales: number;
  readonly habilitada: boolean;
  readonly topeMinor: number | null;
  readonly efectivoInicialMinor: number | null;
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

/** De dónde sale la vista de un viaje; `null` si el viaje no existe (o se borró). */
export interface LectorDeViajes {
  vista(tripId: string): VistaDelViaje | null;
}
