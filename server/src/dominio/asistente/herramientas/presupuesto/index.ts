import type { HerramientaDelAsistente } from "../tipos.js";
import { cotizacionesDeCambios, diasDeEfectivoRestantes, movimientosDeEfectivo, saldoDeEfectivo } from "./efectivo.js";
import { gastosFijos, hoyContraLoPrevisto, promedioDiarioSugerido, ritmoDeGasto, usoDelTope } from "./plan.js";

export const HERRAMIENTAS_DE_PRESUPUESTO: readonly HerramientaDelAsistente[] = [usoDelTope, promedioDiarioSugerido, ritmoDeGasto, hoyContraLoPrevisto, gastosFijos, saldoDeEfectivo, movimientosDeEfectivo, cotizacionesDeCambios, diasDeEfectivoRestantes];
