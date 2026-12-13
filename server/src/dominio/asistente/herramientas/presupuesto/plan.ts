// Herramientas del plan: el tope, el promedio diario, el ritmo, lo de hoy y los gastos fijos.

import { diaEnLaZona, horaEnLaZona } from "../../../base/estadoViaje.js";
import type { DetalleDelViaje, GastoFijoVisto, MonedaDelViaje } from "../../vista.js";
import { dinero, PARAMETRO_VIAJE } from "../comun.js";
import { elegirViajes } from "../gastos/filtros.js";
import { categoriaDe, monedaDe, nombreDelMetodo } from "../gastos/formato.js";
import { PARAMETROS_DE_PAGINA, paginar } from "../gastos/paginas.js";
import type { ContextoDeHerramienta, HerramientaDelAsistente } from "../tipos.js";
import { diasDelViaje, monedasConAlgo, porcentaje, presupuestoDe, terminado, type Presupuesto } from "./cuentas.js";

const SOLO_EL_VIAJE = { type: "object", properties: { viaje: PARAMETRO_VIAJE }, required: ["viaje"], additionalProperties: false } as const;
const texto = (minor: number, m: Parameters<typeof dinero>[1]): string => dinero(minor, m).texto;

/** Una herramienta que da un dato por moneda de un viaje. */
function porMoneda(
  definicion: { nombre: string; descripcion: string },
  fila: (p: Presupuesto, m: MonedaDelViaje, d: DetalleDelViaje, hoy: string) => Record<string, unknown>,
  extra: (d: DetalleDelViaje, hoy: string) => Record<string, unknown> = () => ({}),
  monedasDe: (d: DetalleDelViaje) => readonly MonedaDelViaje[] = monedasConAlgo,
): HerramientaDelAsistente {
  return {
    definicion: { ...definicion, parametros: SOLO_EL_VIAJE },
    ejecutar(parametros, contexto: ContextoDeHerramienta) {
      const v = elegirViajes(parametros, contexto, false);
      if ("error" in v) return v;
      const d = v.detalles[0] as DetalleDelViaje;
      const hoy = diaEnLaZona(contexto.ahora, d.viaje.zonaHoraria);
      return { resultado: { viaje: { id: d.viaje.id, nombre: d.viaje.nombre }, hoy, ...extra(d, hoy), monedas: monedasDe(d).map((m) => ({ moneda: m.codigo, ...fila(presupuestoDe(d, m, hoy), m, d, hoy) })) } };
    },
  };
}

const faltaPara = (p: Presupuesto, d: DetalleDelViaje): string | null =>
  p.tope === null ? "No tiene tope en esta moneda." : diasDelViaje(d) === null ? "Faltan las fechas de inicio y fin del viaje (o el fin quedó antes del inicio)." : null;

export const usoDelTope = porMoneda(
  {
    nombre: "uso_del_tope",
    descripcion:
      "Cuánto del tope se usó, por moneda: fijos (pagados o no), preparación, gastos del viaje, el total comprometido, porcentaje y cuánto queda. Usala para «¿cómo vamos con el presupuesto?». No sirve para ver gastos: usá total_gastado.",
  },
  (p, m) => {
    const comprometido = p.fijos + p.preparacion + p.variable;
    return {
      fijos: texto(p.fijos, m),
      preparacion: texto(p.preparacion, m),
      del_viaje: texto(p.variable, m),
      comprometido: texto(comprometido, m),
      ...(p.tope === null ? { sin_tope: true } : { tope: texto(p.tope, m), porcentaje_usado: porcentaje(comprometido, p.tope), queda: texto(p.tope - comprometido, m), superado: comprometido > p.tope }),
    };
  },
);

export const promedioDiarioSugerido = porMoneda(
  {
    nombre: "promedio_diario_sugerido",
    descripcion:
      "Cuánto conviene gastar por día, por moneda: (tope − fijos − preparación) ÷ días del viaje. Usala para «¿cuánto podemos gastar por día?». No sirve para saber lo gastado hoy: usá hoy_contra_lo_previsto.",
  },
  (p, m, d) => {
    const falta = faltaPara(p, d);
    if (falta !== null) return { no_se_puede: falta };
    return p.promedioDiario === null ? { no_se_puede: "Los fijos y la preparación ya pasan el tope." } : { por_dia: texto(p.promedioDiario, m), monto_minor: p.promedioDiario };
  },
  (d) => ({ dias_del_viaje: diasDelViaje(d) }),
);

export const ritmoDeGasto = porMoneda(
  {
    nombre: "ritmo_de_gasto",
    descripcion:
      "Proyección: cuánto se habrá gastado al terminar si se sigue como hasta ahora, y si eso pasa el tope. Desde el segundo día. Usala para «¿nos va a alcanzar?». No es lo gastado hasta hoy: para eso usá uso_del_tope.",
  },
  (p, m, d, hoy) => {
    const falta = faltaPara(p, d);
    if (falta !== null) return { no_se_puede: falta };
    if (terminado(d, hoy)) return { no_se_puede: "El viaje ya terminó: no hay nada que proyectar. Mirá uso_del_tope." };
    if (p.ritmo === null) return { no_se_puede: "Recién se puede proyectar desde el segundo día del viaje." };
    return { proyectado_al_final: texto(p.ritmo, m), tope: texto(p.tope as number, m), supera_el_tope: p.ritmo > (p.tope as number), diferencia: texto((p.tope as number) - p.ritmo, m) };
  },
);

export const hoyContraLoPrevisto = porMoneda(
  {
    nombre: "hoy_contra_lo_previsto",
    descripcion: "Lo gastado hoy, por moneda, contra el promedio diario sugerido, con porcentaje. Usala para «¿cómo vamos hoy?». No sirve para otros días: usá gasto_por_dia.",
  },
  (p, m, d, hoy) => {
    const gastado = d.gastos.filter((g) => !g.eliminado && g.moneda === m.codigo && g.diaImputado === hoy).reduce((s, g) => s + g.montoMinor, 0);
    // antes del inicio lo de hoy es preparación: no se compara con el promedio diario
    const antes = d.viaje.fechaInicio !== null && hoy < d.viaje.fechaInicio;
    const previsto = antes || p.promedioDiario === null || p.promedioDiario <= 0 ? null : p.promedioDiario;
    return {
      gastado_hoy: texto(gastado, m),
      ...(previsto === null ? { sin_previsto: antes ? "El viaje todavía no empezó." : (faltaPara(p, d) ?? "No queda nada para repartir por día.") } : { previsto: texto(previsto, m), porcentaje: porcentaje(gastado, previsto) }),
    };
  },
  undefined,
  // como la pantalla Hoy: solo las monedas habilitadas
  (d) => d.viaje.monedas.filter((m) => m.habilitada),
);

function filaDeFijo(f: GastoFijoVisto, d: DetalleDelViaje): Record<string, unknown> {
  const m = monedaDe(d, f.moneda);
  return {
    nombre: f.nombre,
    total: texto(f.montoUnitarioMinor * f.cantidad, m),
    ...(f.cantidad === 1 ? {} : { unitario: texto(f.montoUnitarioMinor, m), cantidad: f.cantidad, ...(f.unidad === null ? {} : { unidad: f.unidad }) }),
    ...(f.categoriaId === null ? {} : { categoria: categoriaDe(d, f.categoriaId) }),
    estado: f.pagadoEn === null ? "pendiente" : "pagado",
    ...(f.pagadoEn === null ? {} : { pagado_el: `${diaEnLaZona(f.pagadoEn, d.viaje.zonaHoraria)} ${horaEnLaZona(f.pagadoEn, d.viaje.zonaHoraria)}` }),
    ...(f.metodoPago === null ? {} : { metodo_pago: nombreDelMetodo(f.metodoPago) }),
    ...(f.aliasTarjeta === null ? {} : { alias_tarjeta: f.aliasTarjeta }),
    ...(f.lugar === null ? {} : { lugar: f.lugar }),
    ...(f.nota === null ? {} : { nota: f.nota }),
  };
}

export const gastosFijos: HerramientaDelAsistente = {
  definicion: {
    nombre: "gastos_fijos",
    descripcion:
      "Los gastos fijos (alojamiento, pasajes…): monto, si están pagados y, por moneda, el total, lo pagado y lo que falta pagar. Usala para «¿qué falta pagar?». No incluye los gastos del día a día: usá buscar_gastos.",
    parametros: {
      type: "object",
      properties: { viaje: PARAMETRO_VIAJE, estado: { type: "string", enum: ["pendiente", "pagado", "todos"], description: "Por defecto todos." }, ...PARAMETROS_DE_PAGINA },
      required: ["viaje"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const todos = d.fijos ?? [];
    const estado = parametros["estado"];
    const pedidos = todos.filter((f) => (estado === "pendiente" ? f.pagadoEn === null : estado === "pagado" ? f.pagadoEn !== null : true));
    const suma = (lista: readonly GastoFijoVisto[]): number => lista.reduce((s, f) => s + f.montoUnitarioMinor * f.cantidad, 0);
    const totales = [...new Set(todos.map((f) => f.moneda))].sort().map((codigo) => {
      const m = monedaDe(d, codigo);
      const suyos = todos.filter((f) => f.moneda === codigo);
      return { moneda: codigo, total: texto(suma(suyos), m), pagado: texto(suma(suyos.filter((f) => f.pagadoEn !== null)), m), falta_pagar: texto(suma(suyos.filter((f) => f.pagadoEn === null)), m) };
    });
    const p = paginar(pedidos, parametros, (f) => filaDeFijo(f, d));
    return { resultado: { viaje: { id: d.viaje.id, nombre: d.viaje.nombre }, totales, ...p.resumen, fijos: p.items } };
  },
};
