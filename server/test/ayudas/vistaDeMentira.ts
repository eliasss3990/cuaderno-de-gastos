import type { ContextoDeHerramienta } from "../../src/dominio/asistente/herramientas/tipos.js";
import type { DetalleDelViaje, VistaDelViaje } from "../../src/dominio/asistente/vista.js";

/** Un viaje de ejemplo: Brasil 2027, del 15 al 28 de febrero (14 días), con tope en reales y en guaraníes. */
export const vista = (parcial: Partial<VistaDelViaje> = {}): VistaDelViaje => ({
  id: "t1",
  nombre: "Brasil 2027",
  fechaInicio: "2027-02-15",
  fechaFin: "2027-02-28",
  zonaHoraria: "America/Asuncion",
  estadoManual: null,
  objetivos: null,
  monedas: [
    { codigo: "BRL", simbolo: "R$", decimales: 2, habilitada: true, topeMinor: 560_000, efectivoInicialMinor: null },
    { codigo: "PYG", simbolo: "₲", decimales: 0, habilitada: true, topeMinor: 10_000_000, efectivoInicialMinor: 2_000_000 },
  ],
  integrantes: 3,
  cantidadDeGastos: 42,
  ...parcial,
});

/** El instante en que en Asunción son las 15:00 de ese día. */
export const alMediodiaDe = (dia: string): number => Date.parse(`${dia}T15:00:00-03:00`);

/** El contexto de una persona que ve esos viajes (por defecto, todos los que se le pasan). */
export function contexto(vistas: readonly VistaDelViaje[], ahora: number, suyos: readonly string[] = vistas.map((v) => v.id), detalles: readonly DetalleDelViaje[] = []): ContextoDeHerramienta {
  return { ahora, viajes: suyos, vista: (id) => vistas.find((v) => v.id === id) ?? null, detalle: (id) => detalles.find((d) => d.viaje.id === id) ?? null, operacionesDelGasto: () => [] };
}
