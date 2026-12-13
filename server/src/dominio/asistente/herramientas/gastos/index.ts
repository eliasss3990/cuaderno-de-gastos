import type { HerramientaDelAsistente } from "../tipos.js";
import { historialGasto } from "./historial.js";
import { gastoPorDia, gastosAgrupados, totalGastado } from "./agregados.js";
import { buscarGastos, categorias, detalleGasto, gastosEnPapelera, integrantes, leerGastos } from "./listas.js";

export const HERRAMIENTAS_DE_GASTOS: readonly HerramientaDelAsistente[] = [buscarGastos, totalGastado, gastosAgrupados, gastoPorDia, detalleGasto, historialGasto, gastosEnPapelera, leerGastos, integrantes, categorias];
