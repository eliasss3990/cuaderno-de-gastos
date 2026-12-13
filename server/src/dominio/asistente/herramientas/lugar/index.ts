import type { HerramientaDelAsistente } from "../tipos.js";
import { gastosSinCompletar, posiblesDuplicados } from "./calidad.js";
import { gastosAlrededorDe, recorridoDelDia } from "./recorrido.js";

export const HERRAMIENTAS_DE_LUGAR: readonly HerramientaDelAsistente[] = [recorridoDelDia, gastosAlrededorDe, gastosSinCompletar, posiblesDuplicados];
