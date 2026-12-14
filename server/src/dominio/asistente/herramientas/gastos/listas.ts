// Herramientas que listan gastos y datos del viaje: buscar, leer todo, un gasto, la papelera, integrantes y categorías.

import { diaEnLaZona, horaEnLaZona } from "../../../base/estadoViaje.js";
import { parsearHlc } from "../../../base/reloj.js";
import type { DetalleDelViaje, GastoVisto } from "../../vista.js";
import { dinero, PARAMETRO_VIAJE } from "../comun.js";
import type { HerramientaDelAsistente } from "../tipos.js";
import { elegirViajes, enPreparacion, filtrar, FILTROS_DE_LA_PAPELERA, PARAMETRO_VIAJE_O_TODOS, PARAMETROS_DE_CERCANIA, PARAMETROS_DE_FILTRO, type Item } from "./filtros.js";
import { filaDeGasto, integranteDe, integrantesALaVista, monedaDe } from "./formato.js";
import { PARAMETROS_DE_PAGINA, paginar } from "./paginas.js";

const ORDENES = ["fecha_desc", "fecha_asc", "monto_desc", "monto_asc"] as const;

function ordenar(items: readonly Item[], orden: string): readonly Item[] {
  const copia = [...items];
  const porFecha = (a: Item, b: Item): number => b.g.cuandoOcurrio - a.g.cuandoOcurrio || a.g.id.localeCompare(b.g.id);
  switch (orden) {
    case "fecha_asc":
      return copia.sort((a, b) => a.g.cuandoOcurrio - b.g.cuandoOcurrio || a.g.id.localeCompare(b.g.id));
    case "monto_desc":
      return copia.sort((a, b) => b.g.montoMinor - a.g.montoMinor || porFecha(a, b));
    case "monto_asc":
      return copia.sort((a, b) => a.g.montoMinor - b.g.montoMinor || porFecha(a, b));
    default:
      return copia.sort(porFecha);
  }
}

export const buscarGastos: HerramientaDelAsistente = {
  definicion: {
    nombre: "buscar_gastos",
    descripcion:
      "Busca y lista gastos con todos sus datos; con viaje «todos», en todos. Sin coincidencia exacta del texto devuelve lo parecido y lo dice. Usala para encontrar un gasto, los más caros o qué se compró en un lugar. No sirve para sumar: usá total_gastado.",
    parametros: {
      type: "object",
      properties: {
        viaje: PARAMETRO_VIAJE_O_TODOS,
        ...PARAMETROS_DE_FILTRO,
        ...PARAMETROS_DE_CERCANIA,
        orden: { type: "string", enum: ORDENES, description: "Por defecto fecha_desc." },
        ...PARAMETROS_DE_PAGINA,
      },
      required: ["viaje"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, true);
    if ("error" in v) return v;
    // en una búsqueda se quiere encontrar el gasto, esté donde esté: por defecto, también la preparación
    const r = filtrar(v.detalles, parametros, { etapaPorDefecto: "ambas", papelera: false });
    if ("error" in r) return r;
    const orden = typeof parametros["orden"] === "string" ? parametros["orden"] : null;
    const monedas = [...new Set(r.items.map((i) => i.g.moneda))].sort();
    if (orden?.startsWith("monto") === true && monedas.length > 1) return { error: `Hay gastos en ${monedas.join(" y ")} y no se comparan entre sí: pedí una moneda para ordenar por monto.` };
    // lo parcial o aproximado ya viene por parecido: se respeta salvo que se pida un orden
    const porParecido = orden === null && (r.coincidencia === "parcial" || r.coincidencia === "aproximada");
    const p = paginar(porParecido ? r.items : ordenar(r.items, orden ?? "fecha_desc"), parametros, ({ g, d }) => filaDeGasto(g, d, v.todos));
    return {
      resultado: {
        ...(v.todos ? {} : { viaje: { id: v.detalles[0]?.viaje.id, nombre: v.detalles[0]?.viaje.nombre } }),
        ...p.resumen,
        ...(r.coincidencia === null ? {} : { coincidencia: r.coincidencia }),
        ...(r.sinUbicacion ? { sin_ubicacion: r.sinUbicacion } : {}),
        gastos: p.items,
      },
    };
  },
};

export const leerGastos: HerramientaDelAsistente = {
  definicion: {
    nombre: "leer_gastos",
    descripcion:
      "Lista TODOS los gastos de un viaje (sin la papelera), paginados y con todos sus datos, del más reciente al más viejo. " +
      "Es el último recurso: usala solo si buscar_gastos no alcanza y necesitás recorrer todo el viaje página por página. No sirve para sumar.",
    parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE, ...PARAMETROS_DE_PAGINA }, required: ["viaje"], additionalProperties: false },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const p = paginar(
      d.gastos.filter((g) => !g.eliminado),
      parametros,
      (g) => filaDeGasto(g, d),
    );
    return { resultado: { viaje: { id: d.viaje.id, nombre: d.viaje.nombre }, ...p.resumen, gastos: p.items } };
  },
};

export const detalleGasto: HerramientaDelAsistente = {
  definicion: {
    nombre: "detalle_gasto",
    descripcion:
      "Muestra un gasto completo a partir de su id (el que devuelven buscar_gastos y las demás herramientas): monto, categoría, lugar, nota, quién lo cargó, ubicación y comprobantes, y si está en la papelera. " +
      "Usala para ver un gasto concreto. Para saber quién cambió qué usá historial_gasto.",
    parametros: {
      type: "object",
      properties: { viaje: PARAMETRO_VIAJE, gasto: { type: "string", minLength: 1, maxLength: 100, description: "Id del gasto." } },
      required: ["viaje", "gasto"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const g = d.gastos.find((x) => x.id === parametros["gasto"]);
    if (g === undefined) return { error: "No hay un gasto con ese id en ese viaje. Buscalo con buscar_gastos." };
    return { resultado: { viaje: { id: d.viaje.id, nombre: d.viaje.nombre }, gasto: filaDeGasto(g, d) } };
  },
};

export const gastosEnPapelera: HerramientaDelAsistente = {
  definicion: {
    nombre: "gastos_en_papelera",
    descripcion:
      "Lista los gastos que están en la papelera (borrados que todavía se pueden restaurar), con sus datos y los mismos filtros que buscar_gastos. " +
      "Usala cuando la persona pregunta por algo que borró o por qué un total no coincide. Los gastos de la papelera no cuentan en ningún total. No incluye los gastos activos: para esos usá buscar_gastos.",
    parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE, ...FILTROS_DE_LA_PAPELERA, ...PARAMETROS_DE_PAGINA }, required: ["viaje"], additionalProperties: false },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const r = filtrar([d], parametros, { etapaPorDefecto: "ambas", papelera: true });
    if ("error" in r) return r;
    // como la papelera de la app: lo borrado más recientemente primero (si se buscó algo parecido, por parecido)
    const porParecido = r.coincidencia === "parcial" || r.coincidencia === "aproximada";
    const enOrden = porParecido ? r.items : [...r.items].sort((a, b) => (b.g.borrado?.marca ?? "").localeCompare(a.g.borrado?.marca ?? "") || a.g.id.localeCompare(b.g.id));
    const p = paginar(enOrden, parametros, ({ g }) => ({ ...filaDeGasto(g, d), ...borradoDe(g, d) }));
    return { resultado: { viaje: { id: d.viaje.id, nombre: d.viaje.nombre }, ...p.resumen, ...(r.coincidencia === null ? {} : { coincidencia: r.coincidencia }), gastos: p.items } };
  },
};

/** Quién lo mandó a la papelera y cuándo, en la hora del viaje. */
function borradoDe(g: GastoVisto, d: DetalleDelViaje): Record<string, string> {
  const marca = parsearHlc(g.borrado?.marca ?? "");
  const quien = integranteDe(d, g.borrado?.por ?? null);
  return {
    ...(marca.ok ? { borrado_el: `${diaEnLaZona(marca.hlc.ms, d.viaje.zonaHoraria)} ${horaEnLaZona(marca.hlc.ms, d.viaje.zonaHoraria)}` } : {}),
    ...(quien === null ? {} : { borrado_por: quien }),
  };
}

/** Cuántos gastos (todos, como la pantalla de categorías) y cuánto suman en el día a día (como el Resumen); lo de antes de empezar va aparte. */
function resumenDe(gastos: readonly GastoVisto[], d: DetalleDelViaje) {
  const antes = gastos.filter((g) => enPreparacion(g, d));
  const diario = gastos.filter((g) => !enPreparacion(g, d));
  return { gastos: gastos.length, totales: totalesPorMoneda(diario, d), ...(antes.length > 0 ? { en_preparacion: totalesPorMoneda(antes, d) } : {}) };
}

/** Los totales por moneda de unos gastos, ya formateados y en orden de código. */
export function totalesPorMoneda(gastos: readonly GastoVisto[], d: DetalleDelViaje): ({ cantidad: number } & ReturnType<typeof dinero>)[] {
  const por = new Map<string, { suma: number; n: number }>();
  for (const g of gastos) {
    const x = por.get(g.moneda) ?? { suma: 0, n: 0 };
    por.set(g.moneda, { suma: x.suma + g.montoMinor, n: x.n + 1 });
  }
  return [...por].sort(([a], [b]) => a.localeCompare(b)).map(([moneda, x]) => ({ ...dinero(x.suma, monedaDe(d, moneda)), cantidad: x.n }));
}

export const integrantes: HerramientaDelAsistente = {
  definicion: {
    nombre: "integrantes",
    descripcion:
      "Lista los integrantes del viaje (apodo, si es organizador) con cuántos gastos cargó cada uno y cuánto suman por moneda en el día a día, con lo de preparación aparte (sin la papelera). " +
      "Usala para saber quiénes están en el viaje o cuánto cargó cada uno. Quien viene con ya_no_esta fue sacado del viaje: no lo cuentes entre los que están; sus gastos siguen valiendo. Para comparar con otros filtros usá gastos_agrupados por integrante.",
    parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE }, required: ["viaje"], additionalProperties: false },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    return {
      resultado: {
        viaje: { id: d.viaje.id, nombre: d.viaje.nombre },
        integrantes: integrantesALaVista(d).map((i) => {
          const suyos = d.gastos.filter((g) => !g.eliminado && g.autor === i.id);
          return { id: i.id, apodo: i.apodo, organizador: i.esOrganizador, ...(i.yaNoEsta === true ? { ya_no_esta: true } : {}), ...resumenDe(suyos, d) };
        }),
      },
    };
  },
};

export const categorias: HerramientaDelAsistente = {
  definicion: {
    nombre: "categorias",
    descripcion:
      "Lista las categorías del viaje (nombre, si está archivada) con cuántos gastos tiene cada una y cuánto suman por moneda en el día a día, con lo de preparación aparte (sin la papelera). " +
      "Usala para saber qué categorías hay o cuánto se gastó en cada una. Para comparar con otros filtros usá gastos_agrupados por categoría.",
    parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE }, required: ["viaje"], additionalProperties: false },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    return {
      resultado: {
        viaje: { id: d.viaje.id, nombre: d.viaje.nombre },
        categorias: d.categorias.map((c) => {
          const suyos = d.gastos.filter((g) => !g.eliminado && g.categoriaId === c.id);
          return { id: c.id, nombre: c.nombre, archivada: c.archivada, ...resumenDe(suyos, d) };
        }),
      },
    };
  },
};
