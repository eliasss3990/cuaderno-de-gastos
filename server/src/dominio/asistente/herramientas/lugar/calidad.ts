// Para poner el viaje en orden: gastos a los que les falta algo y los que parecen cargados dos veces.

import type { DetalleDelViaje, GastoVisto } from "../../vista.js";
import { PARAMETRO_VIAJE } from "../comun.js";
import { cargadoEseDia, metrosEntre, puntoDe } from "../gastos/distancia.js";
import { elegirViajes, filtrar, PARAMETROS_DE_FILTRO } from "../gastos/filtros.js";
import { filaDeGasto } from "../gastos/formato.js";
import { PARAMETROS_DE_PAGINA, paginar } from "../gastos/paginas.js";
import type { HerramientaDelAsistente } from "../tipos.js";

/** La ventana del aviso de la app al cargar un gasto repetido. */
const VENTANA_DE_DUPLICADO_MS = 5 * 60 * 1000;
/** Con miles de gastos iguales los pares se disparan: se cortan y se avisa. */
const MAX_PARES = 500;

const DESDE_HASTA = { desde: PARAMETROS_DE_FILTRO["desde"] as Record<string, unknown>, hasta: PARAMETROS_DE_FILTRO["hasta"] as Record<string, unknown> };
const vacio = (t: string | null): boolean => t === null || t.trim() === "";
const FALTAS: Readonly<Record<string, (g: GastoVisto, zona: string) => boolean>> = {
  categoria: (g) => g.categoriaId === "otro",
  lugar: (g) => vacio(g.lugar),
  ubicacion: (g, zona) => puntoDe(g, zona) === null,
  comprobante: (g) => g.comprobantes === 0,
  concepto: (g) => vacio(g.concepto),
};

export const gastosSinCompletar: HerramientaDelAsistente = {
  definicion: {
    nombre: "gastos_sin_completar",
    descripcion: "Los gastos a los que les falta un dato (categoría: los que están en «Otro»). Usala para «¿qué nos falta completar?». No incluye la papelera.",
    parametros: {
      type: "object",
      properties: { viaje: PARAMETRO_VIAJE, falta: { type: "string", enum: Object.keys(FALTAS) }, ...DESDE_HASTA, ...PARAMETROS_DE_PAGINA },
      required: ["viaje", "falta"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const r = filtrar([d], { desde: parametros["desde"], hasta: parametros["hasta"] }, { etapaPorDefecto: "ambas", papelera: false });
    if ("error" in r) return r;
    const falta = FALTAS[String(parametros["falta"])] as (g: GastoVisto, zona: string) => boolean;
    const p = paginar(r.items.filter((i) => falta(i.g, d.viaje.zonaHoraria)), parametros, (i) => filaDeGasto(i.g, d));
    return { resultado: { viaje: { id: d.viaje.id, nombre: d.viaje.nombre }, falta: parametros["falta"], de_un_total: r.items.length, ...p.resumen, gastos: p.items } };
  },
};

export const posiblesDuplicados: HerramientaDelAsistente = {
  definicion: {
    nombre: "posibles_duplicados",
    descripcion:
      "Pares de gastos con el mismo monto y moneda a menos de 5 minutos, de cualquiera: la misma regla del aviso de la app. Pueden ser dos compras de verdad: preguntá antes de afirmar. No borra nada.",
    parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE, ...DESDE_HASTA, ...PARAMETROS_DE_PAGINA }, required: ["viaje"], additionalProperties: false },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const r = filtrar([d], { desde: parametros["desde"], hasta: parametros["hasta"] }, { etapaPorDefecto: "ambas", papelera: false });
    if ("error" in r) return r;
    // los pares se arman con todos: la regla no mira el día; con desde y hasta basta que uno de los dos caiga en el tramo
    const enElTramo = new Set(r.items.map((i) => i.g));
    const iguales = new Map<string, GastoVisto[]>();
    for (const g of d.gastos.filter((x) => !x.eliminado)) {
      const clave = `${g.moneda} ${g.montoMinor}`;
      const lista = iguales.get(clave);
      if (lista === undefined) iguales.set(clave, [g]);
      else lista.push(g);
    }
    const pares: [GastoVisto, GastoVisto][] = [];
    let cortado = false;
    for (const lista of iguales.values()) {
      // cada lista viene del más reciente al más viejo: al salir de la ventana no hace falta seguir
      for (let i = 0; i < lista.length && !cortado; i++) {
        for (let j = i + 1; j < lista.length; j++) {
          const [a, b] = [lista[i] as GastoVisto, lista[j] as GastoVisto];
          if (a.cuandoOcurrio - b.cuandoOcurrio > VENTANA_DE_DUPLICADO_MS) break;
          if (pares.length >= MAX_PARES && (enElTramo.has(a) || enElTramo.has(b))) {
            cortado = true;
            break;
          }
          if (!enElTramo.has(a) && !enElTramo.has(b)) continue;
          pares.push([b, a]);
        }
      }
    }
    pares.sort((x, y) => y[1].cuandoOcurrio - x[1].cuandoOcurrio || x[0].id.localeCompare(y[0].id));
    const p = paginar(pares, parametros, ([a, b]) => {
      const [pa, pb] = [puntoDe(a, d.viaje.zonaHoraria), puntoDe(b, d.viaje.zonaHoraria)];
      return {
        // si alguno se cargó otro día, lo que se sabe es cuánto pasó entre una carga y la otra, no entre las compras
        [cargadoEseDia(a, d.viaje.zonaHoraria) && cargadoEseDia(b, d.viaje.zonaHoraria) ? "minutos_entre_los_dos" : "minutos_entre_las_cargas"]: Math.round((b.cuandoOcurrio - a.cuandoOcurrio) / 60_000),
        ...(pa !== null && pb !== null ? { metros_entre_los_dos: Math.round(metrosEntre(pa, pb)) } : {}),
        gastos: [filaDeGasto(a, d), filaDeGasto(b, d)],
      };
    });
    return { resultado: { viaje: { id: d.viaje.id, nombre: d.viaje.nombre }, ...p.resumen, ...(cortado ? { aviso: `Hay más de ${MAX_PARES} pares: acotá con desde y hasta.` } : {}), pares: p.items } };
  },
};
