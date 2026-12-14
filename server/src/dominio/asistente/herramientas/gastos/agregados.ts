// Herramientas que suman: el total de unos gastos, agrupados por día, categoría, lugar, integrante o forma de pago, y día por día.
// Nunca se suman monedas distintas: cada total va con su moneda. Las cuentas son las de la pantalla Resumen de la app.

import { diaDeLaSemana, diaEnLaZona, diaSiguiente } from "../../../base/estadoViaje.js";
import type { DetalleDelViaje, GastoVisto } from "../../vista.js";
import { dinero, PARAMETRO_VIAJE } from "../comun.js";
import type { HerramientaDelAsistente } from "../tipos.js";
import { elegirViajes, filtrar, PARAMETRO_VIAJE_O_TODOS, PARAMETROS_DE_CERCANIA, PARAMETROS_DE_FILTRO, type Etapa, type Item } from "./filtros.js";
import { metrosEntre, puntoDe, type Punto } from "./distancia.js";
import { categoriaDe, apodoConSituacion, monedaDe, nombreDelMetodo, ORDEN_DE_METODOS } from "./formato.js";
import { PARAMETROS_DE_PAGINA, paginar, TOPE_DE_FILAS } from "./paginas.js";
import { normalizarBusqueda, normalizarLugar } from "./texto.js";

/** Un total de una moneda, plano para que ocupe poco: `{ moneda, cantidad, monto_minor, texto }`. */
interface TotalDeMoneda {
  readonly moneda: string;
  readonly cantidad: number;
  readonly monto_minor: number;
  readonly texto: string;
}

/** Suma por moneda, en orden de código; cada total con el formato de su moneda. */
function sumar(items: readonly Item[]): TotalDeMoneda[] {
  const por = new Map<string, { suma: number; n: number; d: DetalleDelViaje }>();
  for (const { g, d } of items) {
    const x = por.get(g.moneda) ?? { suma: 0, n: 0, d };
    por.set(g.moneda, { suma: x.suma + g.montoMinor, n: x.n + 1, d: x.d });
  }
  return [...por].sort(([a], [b]) => a.localeCompare(b)).map(([moneda, x]) => ({ ...dinero(x.suma, monedaDe(x.d, moneda)), cantidad: x.n }));
}

const SIN_EXACTAS = "No hay gastos con todas esas palabras; sí algunos parecidos, que no se suman. Miralos con buscar_gastos.";

/** La etapa pedida; sin pedir, el día a día (como el Resumen de la app) y, para los lugares, todo (como la pantalla Lugares). */
const etapaPedida = (p: Readonly<Record<string, unknown>>, porDefecto: Etapa = "viaje"): Etapa => (typeof p["etapa"] === "string" ? (p["etapa"] as Etapa) : porDefecto);
const viajeDelResultado = (detalles: readonly DetalleDelViaje[], todos: boolean): Record<string, unknown> =>
  todos ? { viajes: detalles.map((d) => d.viaje.nombre) } : { viaje: { id: detalles[0]?.viaje.id, nombre: detalles[0]?.viaje.nombre } };

export const totalGastado: HerramientaDelAsistente = {
  definicion: {
    nombre: "total_gastado",
    descripcion:
      "Suma exacta, un total por moneda. Por defecto el día a día del viaje y aparte la preparación; sin papelera ni fijos. Usala para «¿cuánto gastamos?», «¿cuánto en comida?», «¿cuánto gastó Mamá?». No lista: usá buscar_gastos.",
    parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE_O_TODOS, ...PARAMETROS_DE_FILTRO, ...PARAMETROS_DE_CERCANIA }, required: ["viaje"], additionalProperties: false },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, true);
    if ("error" in v) return v;
    const etapa = etapaPedida(parametros);
    const r = filtrar(v.detalles, parametros, { etapaPorDefecto: etapa, papelera: false, soloExactas: true });
    if ("error" in r) return r;
    // sin filtro de etapa se dice también cuánto se gastó antes de empezar, que cuenta contra el tope pero no en el promedio diario
    const aparte = etapa === "viaje" && parametros["etapa"] === undefined ? filtrar(v.detalles, { ...parametros, etapa: "preparacion" }, { etapaPorDefecto: "preparacion", papelera: false, soloExactas: true }) : null;
    const prep = aparte === null || "error" in aparte ? [] : aparte.items;
    const prepSinUbicacion = aparte === null || "error" in aparte ? 0 : (aparte.sinUbicacion ?? 0);
    return {
      resultado: {
        ...viajeDelResultado(v.detalles, v.todos),
        etapa,
        cantidad: r.items.length,
        totales: sumar(r.items),
        ...(prep.length > 0 || prepSinUbicacion > 0 ? { en_preparacion: { cantidad: prep.length, totales: sumar(prep), ...(prepSinUbicacion > 0 ? { sin_ubicacion: prepSinUbicacion } : {}) } } : {}),
        ...(r.hayParecidos && prep.length === 0 ? { aviso: SIN_EXACTAS } : {}),
        ...(r.sinUbicacion ? { sin_ubicacion: r.sinUbicacion } : {}),
      },
    };
  },
};

const GRUPOS = ["dia", "categoria", "lugar", "integrante", "metodo_pago", "zona"] as const;
type Grupo = (typeof GRUPOS)[number];

interface DeGrupo {
  readonly clave: string;
  readonly nombre: string;
}

/** Dentro de un viaje se agrupa por id, como la app; con «todos», por nombre (cada viaje tiene los suyos). */
function grupoDe({ g, d }: Item, por: Exclude<Grupo, "zona">, todos: boolean): DeGrupo | null {
  switch (por) {
    case "dia":
      return { clave: g.diaImputado, nombre: `${diaDeLaSemana(g.diaImputado)} ${g.diaImputado}` };
    case "categoria": {
      const nombre = categoriaDe(d, g.categoriaId);
      if (todos) return { clave: normalizarBusqueda(nombre), nombre };
      const archivada = d.categorias.find((c) => c.id === g.categoriaId)?.archivada === true;
      const repetida = d.categorias.filter((c) => normalizarBusqueda(c.nombre) === normalizarBusqueda(nombre)).length > 1;
      return { clave: g.categoriaId, nombre: archivada && repetida ? `${nombre} (archivada)` : nombre };
    }
    case "lugar": {
      const clave = normalizarLugar(g.lugar ?? "");
      return clave === "" ? null : { clave, nombre: (g.lugar as string).replace(/\s+/gu, " ").trim() };
    }
    case "integrante": {
      const quien = d.integrantes.find((i) => i.id === g.autor);
      if (quien === undefined) return { clave: "", nombre: "Sin dato" };
      // entre varios viajes se junta por apodo, y la marca de un solo viaje no vale para el total
      return todos ? { clave: normalizarBusqueda(quien.apodo), nombre: quien.apodo } : { clave: quien.id, nombre: apodoConSituacion(quien) };
    }
    case "metodo_pago":
      return g.metodoPago === null ? { clave: "", nombre: "Sin método" } : { clave: g.metodoPago, nombre: nombreDelMetodo(g.metodoPago) };
  }
}

const RADIO_DE_ZONA_M = 1000;

/**
 * A qué zona va cada gasto: en orden de hora, entra en la primera zona cuyo centro (el primer gasto de ella) esté a 1 km
 * o menos; si no, abre una. Se llama como el lugar más repetido de la zona.
 */
function zonas(items: readonly Item[]): Map<GastoVisto, DeGrupo> {
  const lista: { centro: Punto; gastos: GastoVisto[] }[] = [];
  const salida = new Map<GastoVisto, DeGrupo>();
  for (const { g, d } of [...items].reverse()) {
    const punto = puntoDe(g, d.viaje.zonaHoraria);
    if (punto === null) {
      salida.set(g, { clave: "sin", nombre: "Sin ubicación" });
      continue;
    }
    const zona = lista.find((z) => metrosEntre(z.centro, punto) <= RADIO_DE_ZONA_M);
    if (zona === undefined) lista.push({ centro: punto, gastos: [g] });
    else zona.gastos.push(g);
  }
  const nombres = lista.map((z) => {
    const veces = new Map<string, { nombre: string; n: number }>();
    for (const g of z.gastos) {
      const clave = normalizarLugar(g.lugar ?? "");
      if (clave !== "") veces.set(clave, { nombre: (g.lugar as string).trim(), n: (veces.get(clave)?.n ?? 0) + 1 });
    }
    return [...veces.values()].sort((a, b) => b.n - a.n)[0]?.nombre ?? "Zona sin nombre";
  });
  const repetidos = new Map<string, number>();
  for (const n of nombres) repetidos.set(normalizarLugar(n), (repetidos.get(normalizarLugar(n)) ?? 0) + 1);
  lista.forEach((z, i) => {
    const base = nombres[i] as string;
    // dos zonas con el mismo nombre (una «Shell» en cada ciudad) se distinguen por dónde están
    const hayOtra = (repetidos.get(normalizarLugar(base)) ?? 0) > 1 || base === "Zona sin nombre";
    const nombre = hayOtra ? `${base} (${z.centro.lat.toFixed(3)}, ${z.centro.lon.toFixed(3)})` : base;
    for (const g of z.gastos) salida.set(g, { clave: `z${i}`, nombre });
  });
  return salida;
}

/** El último día vivido: hoy sin pasar el fin (salvo que se lo haya vuelto a poner en curso) ni el día en que se cerró a mano. */
function ultimoDia(d: DetalleDelViaje, hoy: string): string {
  const fin = d.viaje.estadoManual !== "EN_CURSO" && d.viaje.fechaFin !== null && d.viaje.fechaFin < hoy ? d.viaje.fechaFin : hoy;
  const cerrado = d.cerradoAManoDesde ?? null;
  const cierre = cerrado === null ? fin : diaEnLaZona(cerrado, d.viaje.zonaHoraria);
  return cierre < fin ? cierre : fin;
}

/** El día en que más se gastó en cada moneda; a igualdad, el primero (como la app). */
function diaMasCaro(items: readonly Item[]): (TotalDeMoneda & { readonly dia: string })[] {
  const dias = new Map<string, Item[]>();
  for (const i of items) dias.set(i.g.diaImputado, [...(dias.get(i.g.diaImputado) ?? []), i]);
  const mejores = new Map<string, TotalDeMoneda & { dia: string }>();
  for (const [dia, suyos] of [...dias].sort(([a], [b]) => a.localeCompare(b))) {
    for (const t of sumar(suyos)) if (t.monto_minor > (mejores.get(t.moneda)?.monto_minor ?? 0)) mejores.set(t.moneda, { dia, ...t });
  }
  return [...mejores.values()].sort((a, b) => a.moneda.localeCompare(b.moneda));
}

export const gastosAgrupados: HerramientaDelAsistente = {
  definicion: {
    nombre: "gastos_agrupados",
    descripcion:
      "Cantidad, total por moneda y porcentaje por grupo. Sin preparación (salvo por lugar), papelera ni fijos. Usala para «¿en qué gastamos más?» o «¿dónde?». Para ver los gastos de un grupo usá buscar_gastos.",
    parametros: {
      type: "object",
      properties: {
        viaje: PARAMETRO_VIAJE_O_TODOS,
        por: { type: "string", enum: GRUPOS, description: "zona: a menos de 1 km." },
        ...PARAMETROS_DE_FILTRO,
        ...PARAMETROS_DE_CERCANIA,
        ordenar_por_moneda: { type: "string", minLength: 2, maxLength: 8, description: "Moneda para ordenar." },
        ...PARAMETROS_DE_PAGINA,
      },
      required: ["viaje", "por"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, true);
    if ("error" in v) return v;
    const por = parametros["por"] as Grupo;
    const etapa = etapaPedida(parametros, por === "lugar" ? "ambas" : "viaje");
    const r = filtrar(v.detalles, parametros, { etapaPorDefecto: etapa, papelera: false, soloExactas: true });
    if ("error" in r) return r;
    const grupos = new Map<string, { nombre: string; items: Item[]; reciente: number }>();
    let sinDato = 0;
    const porZona = por === "zona" ? zonas(r.items) : null;
    for (const item of r.items) {
      const k = por === "zona" ? (porZona?.get(item.g) ?? null) : grupoDe(item, por, v.todos);
      if (k === null) {
        sinDato += 1;
        continue;
      }
      // el nombre de un lugar es como se escribió la última vez: los gastos van del más reciente al más viejo y el primero manda
      const x = grupos.get(k.clave) ?? { nombre: k.nombre, items: [], reciente: item.g.cuandoOcurrio };
      x.items.push(item);
      grupos.set(k.clave, x);
    }
    const totalesPorMoneda = new Map<string, number>();
    for (const { g } of r.items) totalesPorMoneda.set(g.moneda, (totalesPorMoneda.get(g.moneda) ?? 0) + g.montoMinor);
    const conteo = new Map<string, number>();
    for (const { g } of r.items) conteo.set(g.moneda, (conteo.get(g.moneda) ?? 0) + 1);
    const pedida = typeof parametros["ordenar_por_moneda"] === "string" ? parametros["ordenar_por_moneda"].toUpperCase() : null;
    const hayMonedas = [...new Set(v.detalles.flatMap((d) => d.viaje.monedas.map((m) => m.codigo)))];
    if (pedida !== null && !hayMonedas.includes(pedida)) return { error: `No existe la moneda ${pedida.slice(0, 8)}: las monedas son ${hayMonedas.join(", ")}.` };
    const monedaDeOrden = pedida ?? [...conteo].sort(([a, x], [b, y]) => y - x || a.localeCompare(b))[0]?.[0] ?? null;
    const sumaEn = (items: readonly Item[]): number => items.filter((i) => i.g.moneda === monedaDeOrden).reduce((s, i) => s + i.g.montoMinor, 0);
    const lista = [...grupos].map(([clave, x]) => ({ clave, ...x }));
    if (por === "dia") lista.sort((a, b) => a.clave.localeCompare(b.clave));
    // los lugares, como la pantalla Lugares de la app: el más visitado, luego el más reciente
    else if (por === "lugar") lista.sort((a, b) => b.items.length - a.items.length || b.reciente - a.reciente || a.clave.localeCompare(b.clave));
    else if (por === "metodo_pago") lista.sort((a, b) => sumaEn(b.items) - sumaEn(a.items) || ORDEN_DE_METODOS.indexOf(a.clave) - ORDEN_DE_METODOS.indexOf(b.clave) || a.clave.localeCompare(b.clave));
    else lista.sort((a, b) => sumaEn(b.items) - sumaEn(a.items) || b.items.length - a.items.length || a.clave.localeCompare(b.clave));
    const p = paginar(lista, parametros, (x) => ({
      nombre: x.nombre,
      cantidad: x.items.length,
      totales: sumar(x.items).map((t) => ({ ...t, porcentaje: Math.round((t.monto_minor / (totalesPorMoneda.get(t.moneda) as number)) * 1000) / 10 })),
    }));
    return {
      resultado: {
        ...viajeDelResultado(v.detalles, v.todos),
        por,
        etapa,
        ...(por === "dia" || monedaDeOrden === null ? {} : { ordenado_por: monedaDeOrden }),
        ...(por === "dia" ? { dia_mas_caro: diaMasCaro(r.items.filter((i) => i.g.diaImputado <= ultimoDia(i.d, diaEnLaZona(contexto.ahora, i.d.viaje.zonaHoraria)))) } : {}),
        ...p.resumen,
        ...(sinDato > 0 && por === "lugar" ? { sin_lugar: sinDato } : {}),
        ...(r.hayParecidos ? { aviso: SIN_EXACTAS } : {}),
        ...(r.sinUbicacion ? { sin_ubicacion: r.sinUbicacion } : {}),
        grupos: p.items,
      },
    };
  },
};

/** Hasta cuántos días se pueden pedir de una vez: cada día pesa ~200 caracteres y el resultado tiene tope. */
export const MAX_DIAS = 45;

export const gastoPorDia: HerramientaDelAsistente = {
  definicion: {
    nombre: "gasto_por_dia",
    descripcion:
      "Día por día: cuánto se gastó cada día del viaje (cantidad y total por moneda), incluidos los días sin gastos, desde el primer día hasta hoy o hasta el fin. Sin preparación, sin papelera y sin fijos. " +
      "Usala para «¿cómo fue cada día?» o «¿qué días no gastamos?». Para el día más caro usá gastos_agrupados por día. Da hasta 45 días; si hay más, trae siguiente_desde.",
    parametros: {
      type: "object",
      properties: {
        viaje: PARAMETRO_VIAJE,
        desde: PARAMETROS_DE_FILTRO["desde"] as Record<string, unknown>,
        hasta: PARAMETROS_DE_FILTRO["hasta"] as Record<string, unknown>,
        moneda: PARAMETROS_DE_FILTRO["moneda"] as Record<string, unknown>,
      },
      required: ["viaje"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    // todo el día a día, sin recortar por fechas: con eso se arma la serie de días como la app
    const todo = filtrar([d], {}, { etapaPorDefecto: "viaje", papelera: false });
    const r = filtrar([d], parametros, { etapaPorDefecto: "viaje", papelera: false });
    if ("error" in todo) return todo;
    if ("error" in r) return r;
    const viaje = { id: d.viaje.id, nombre: d.viaje.nombre };
    const hoy = diaEnLaZona(contexto.ahora, d.viaje.zonaHoraria);
    const primero = d.viaje.fechaInicio ?? todo.items.map((i) => i.g.diaImputado).filter((x) => x <= hoy).sort()[0] ?? null;
    const ultimo = ultimoDia(d, hoy);
    const desde = typeof parametros["desde"] === "string" && primero !== null && parametros["desde"] > primero ? parametros["desde"] : primero;
    const hasta = typeof parametros["hasta"] === "string" && parametros["hasta"] < ultimo ? parametros["hasta"] : ultimo;
    // gastos fechados después del último día: cuentan en los totales pero no son un día vivido
    const despues = r.items.filter((i) => i.g.diaImputado > ultimo);
    const posteriores = despues.length > 0 ? { con_fecha_posterior: { cantidad: despues.length, totales: sumar(despues) } } : {};
    if (desde === null || desde > hasta) return { resultado: { viaje, dias: [], ...posteriores, aviso: "No hay días del viaje en ese tramo." } };
    const por = new Map<string, Item[]>();
    for (const i of r.items) por.set(i.g.diaImputado, [...(por.get(i.g.diaImputado) ?? []), i]);
    const dias: { dia: string; dia_semana: string; cantidad: number; totales: TotalDeMoneda[] }[] = [];
    let peso = 0;
    let siguiente: string | null = null;
    for (let dia = desde; dia <= hasta; dia = diaSiguiente(dia)) {
      const items = por.get(dia) ?? [];
      const fila = { dia, dia_semana: diaDeLaSemana(dia), cantidad: items.length, totales: sumar(items) };
      peso += JSON.stringify(fila).length + 1;
      if (dias.length >= MAX_DIAS || peso > TOPE_DE_FILAS) {
        siguiente = dia;
        break;
      }
      dias.push(fila);
    }
    return {
      resultado: {
        viaje,
        desde,
        hasta: dias.at(-1)?.dia ?? hasta,
        ...(siguiente === null ? {} : { siguiente_desde: siguiente }),
        ...posteriores,
        dias,
      },
    };
  },
};
