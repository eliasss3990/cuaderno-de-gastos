// Herramientas sobre los viajes y su plan.

import { diaEnLaZona, diasContandoAmbos, estadoDelViaje, type EstadoViaje, type PlanDelViaje } from "../../base/estadoViaje.js";
import type { VistaDelViaje } from "../vista.js";
import { dinero, PARAMETRO_VIAJE, viajeDe } from "./comun.js";
import type { HerramientaDelAsistente } from "./tipos.js";

const planDe = (v: VistaDelViaje): PlanDelViaje => ({ estadoManual: v.estadoManual, fechaInicio: v.fechaInicio, fechaFin: v.fechaFin, zonaHoraria: v.zonaHoraria });

const NOMBRE_DEL_ESTADO: Readonly<Record<EstadoViaje, string>> = { PLANIFICADO: "planificado", EN_CURSO: "en_curso", CERRADO: "cerrado" };

/** Cuántos viajes por página: con ids y nombres de verdad, 40 filas entran en lo que se le manda al asistente. */
export const VIAJES_POR_PAGINA = 20;
export const MAX_VIAJES_POR_PAGINA = 40;

export const listarViajes: HerramientaDelAsistente = {
  definicion: {
    nombre: "listar_viajes",
    descripcion:
      "Lista los viajes de la persona con su id, estado (planificado, en_curso o cerrado), fechas, monedas y cantidad de gastos, y marca cuál está en curso y cuál es el último. " +
      "Usala primero cuando no sepas de qué viaje habla o necesites el id de un viaje para las demás herramientas. Si dice que hay más viajes de los mostrados, pedí la página siguiente. No da gastos ni totales: para la zona horaria y los topes usá plan_del_viaje.",
    parametros: {
      type: "object",
      properties: {
        limite: { type: "integer", minimum: 1, maximum: MAX_VIAJES_POR_PAGINA, description: `Cuántos viajes por página (por defecto ${VIAJES_POR_PAGINA}).` },
        pagina: { type: "integer", minimum: 1, description: "Número de página, desde 1 (por defecto 1)." },
      },
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const limite = typeof parametros["limite"] === "number" ? parametros["limite"] : VIAJES_POR_PAGINA;
    const pagina = typeof parametros["pagina"] === "number" ? parametros["pagina"] : 1;
    const filas = contexto.viajes
      .map((id) => contexto.vista(id))
      .filter((v): v is VistaDelViaje => v !== null)
      .map((v) => ({ v, estado: estadoDelViaje(planDe(v), contexto.ahora) }))
      // el de fecha de inicio más nueva primero; los que no tienen fecha, al final
      .sort((a, b) => (b.v.fechaInicio ?? "").localeCompare(a.v.fechaInicio ?? "") || a.v.nombre.localeCompare(b.v.nombre) || a.v.id.localeCompare(b.v.id));
    if (filas.length === 0) return { resultado: { total_encontrados: 0, mostrados: 0, pagina: 1, hay_mas: false, viajes: [], aviso: "La persona todavía no tiene viajes." } };
    // «el último» es el más reciente que ya empezó: un viaje futuro armado de antemano no es el último
    const ultimo = filas.find((f) => f.estado !== "PLANIFICADO");
    const desde = (pagina - 1) * limite;
    const mostrados = filas.slice(desde, desde + limite);
    return {
      resultado: {
        total_encontrados: filas.length,
        mostrados: mostrados.length,
        pagina,
        hay_mas: desde + mostrados.length < filas.length,
        viajes: mostrados.map(({ v, estado }) => ({
          id: v.id,
          nombre: v.nombre,
          estado: NOMBRE_DEL_ESTADO[estado],
          en_curso: estado === "EN_CURSO",
          ultimo: ultimo?.v.id === v.id,
          fecha_inicio: v.fechaInicio,
          fecha_fin: v.fechaFin,
          monedas: v.monedas.filter((m) => m.habilitada).map((m) => m.codigo),
          cantidad_de_gastos: v.cantidadDeGastos,
        })),
      },
    };
  },
};

export const planDelViaje: HerramientaDelAsistente = {
  definicion: {
    nombre: "plan_del_viaje",
    descripcion:
      "Muestra el plan de un viaje: estado, fechas, zona horaria, objetivos, días totales, transcurridos y restantes (según el «hoy» de la zona del viaje) y, por moneda, el tope de gasto y el efectivo inicial. " +
      "Usala para saber en qué etapa está el viaje, cuántos días lleva o cuál es el tope. No da lo gastado: para eso usá las herramientas de gastos.",
    parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE }, required: ["viaje"], additionalProperties: false },
  },
  ejecutar(parametros, contexto) {
    const r = viajeDe(parametros, contexto);
    if ("error" in r) return r;
    const v = r.vista;
    const hoy = diaEnLaZona(contexto.ahora, v.zonaHoraria);
    const { fechaInicio: inicio, fechaFin: fin } = v;
    const total = inicio !== null && fin !== null && fin >= inicio ? diasContandoAmbos(inicio, fin) : null;
    const lleva = inicio === null ? null : Math.min(Math.max(diasContandoAmbos(inicio, hoy), 0), total ?? Number.POSITIVE_INFINITY);
    return {
      resultado: {
        viaje: { id: v.id, nombre: v.nombre },
        estado: NOMBRE_DEL_ESTADO[estadoDelViaje(planDe(v), contexto.ahora)],
        estado_manual: v.estadoManual === null ? null : NOMBRE_DEL_ESTADO[v.estadoManual],
        hoy,
        fecha_inicio: inicio,
        fecha_fin: fin,
        zona_horaria: v.zonaHoraria,
        objetivos: v.objetivos,
        dias_totales: total,
        dias_transcurridos: lleva,
        dias_restantes: total !== null && lleva !== null ? total - lleva : null,
        faltan_para_empezar: inicio !== null && hoy < inicio ? diasContandoAmbos(hoy, inicio) - 1 : null,
        monedas: v.monedas.map((m) => ({
          codigo: m.codigo,
          habilitada: m.habilitada,
          tope: m.topeMinor === null ? null : dinero(m.topeMinor, m),
          efectivo_inicial: m.efectivoInicialMinor === null ? null : dinero(m.efectivoInicialMinor, m),
        })),
        integrantes: v.integrantes,
      },
    };
  },
};

export const HERRAMIENTAS_DE_VIAJES: readonly HerramientaDelAsistente[] = [listarViajes, planDelViaje];
