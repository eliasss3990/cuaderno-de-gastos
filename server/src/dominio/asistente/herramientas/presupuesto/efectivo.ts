// Herramientas del efectivo: cuánto queda, los movimientos, las cotizaciones de los cambios y para cuántos días alcanza.

import { diaEnLaZona, diaSiguiente, diasContandoAmbos, horaEnLaZona } from "../../../base/estadoViaje.js";
import type { DetalleDelViaje, MovimientoVisto } from "../../vista.js";
import { dinero, PARAMETRO_VIAJE } from "../comun.js";
import { elegirViajes, esFecha, PARAMETROS_DE_FILTRO } from "../gastos/filtros.js";
import { monedaDe } from "../gastos/formato.js";
import { PARAMETROS_DE_PAGINA, paginar } from "../gastos/paginas.js";
import type { HerramientaDelAsistente } from "../tipos.js";
import { saldoDe, terminado } from "./cuentas.js";

const MONEDA = PARAMETROS_DE_FILTRO["moneda"] as Record<string, unknown>;
const cuando = (ms: number, d: DetalleDelViaje): string => `${diaEnLaZona(ms, d.viaje.zonaHoraria)} ${horaEnLaZona(ms, d.viaje.zonaHoraria)}`;
const texto = (minor: number, codigo: string, d: DetalleDelViaje): string => dinero(minor, monedaDe(d, codigo)).texto;
const cabecera = (d: DetalleDelViaje) => ({ id: d.viaje.id, nombre: d.viaje.nombre });

export const saldoDeEfectivo: HerramientaDelAsistente = {
  definicion: {
    nombre: "saldo_de_efectivo",
    descripcion:
      "Cuánto efectivo queda, por moneda: la base (último ajuste a mano o efectivo inicial), lo recibido en cambios y retiros, lo entregado, lo gastado en efectivo y el saldo. Usala para «¿cuánta plata nos queda?». No lista movimientos: usá movimientos_de_efectivo.",
    parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE, moneda: MONEDA }, required: ["viaje"], additionalProperties: false },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const habilitadas = d.viaje.monedas.filter((m) => m.habilitada);
    const codigo = typeof parametros["moneda"] === "string" ? parametros["moneda"].toUpperCase() : null;
    const pedidas = habilitadas.filter((m) => codigo === null || m.codigo === codigo);
    if (pedidas.length === 0) return { error: `No hay efectivo en esa moneda; las monedas son ${habilitadas.map((m) => m.codigo).join(", ")}.` };
    return {
      resultado: {
        viaje: cabecera(d),
        monedas: pedidas.map((m) => {
          const s = saldoDe(d, m);
          const t = (x: number): string => texto(x, m.codigo, d);
          return {
            moneda: m.codigo,
            saldo: t(s.saldo),
            monto_minor: s.saldo,
            base: s.base,
            ...(s.base === "ninguna" ? {} : { base_monto: t(s.baseMonto), base_desde: cuando(s.baseEn as number, d) }),
            recibido: t(s.recibido),
            entregado: t(s.entregado),
            gastado_en_efectivo: t(s.gastado),
          };
        }),
      },
    };
  },
};

const TIPOS = ["CAMBIO", "RETIRO", "AJUSTE"] as const;

function filaDeMovimiento(x: MovimientoVisto, d: DetalleDelViaje): Record<string, unknown> {
  const lado = (monto: number | null, moneda: string | null): string | null => (monto === null || moneda === null ? null : texto(monto, moneda, d));
  const sale = x.tipo === "CAMBIO" ? lado(x.montoSaleMinor, x.monedaSale) : null;
  const entra = x.tipo === "AJUSTE" ? null : lado(x.montoEntraMinor, x.monedaEntra);
  const queda = x.tipo === "AJUSTE" ? lado(x.saldoAjusteMinor, x.monedaAjuste) : null;
  return {
    tipo: x.tipo,
    cuando: cuando(x.cuando, d),
    ...(sale === null ? {} : { sale }),
    ...(entra === null ? {} : { entra }),
    ...(queda === null ? {} : { ahora_tengo: queda }),
    ...(x.nota === null ? {} : { nota: x.nota }),
  };
}

export const movimientosDeEfectivo: HerramientaDelAsistente = {
  definicion: {
    nombre: "movimientos_de_efectivo",
    descripcion:
      "Los cambios de moneda, retiros y ajustes de efectivo, del más reciente al más viejo. Usala para «¿cuándo sacamos plata?». No incluye los gastos pagados en efectivo: usá buscar_gastos.",
    parametros: {
      type: "object",
      properties: { viaje: PARAMETRO_VIAJE, desde: PARAMETROS_DE_FILTRO["desde"] as Record<string, unknown>, hasta: PARAMETROS_DE_FILTRO["hasta"] as Record<string, unknown>, tipo: { type: "string", enum: TIPOS }, ...PARAMETROS_DE_PAGINA },
      required: ["viaje"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const { desde, hasta, tipo } = parametros;
    if ((typeof desde === "string" && !esFecha(desde)) || (typeof hasta === "string" && !esFecha(hasta))) return { error: "Esa fecha no existe; va como AAAA-MM-DD." };
    if (typeof desde === "string" && typeof hasta === "string" && desde > hasta) return { error: "«desde» es posterior a «hasta»." };
    const elegidos = (d.movimientos ?? []).filter((x) => {
      const dia = diaEnLaZona(x.cuando, d.viaje.zonaHoraria);
      return (typeof desde !== "string" || dia >= desde) && (typeof hasta !== "string" || dia <= hasta) && (typeof tipo !== "string" || x.tipo === tipo);
    });
    const p = paginar(elegidos, parametros, (x) => filaDeMovimiento(x, d));
    return { resultado: { viaje: cabecera(d), ...p.resumen, movimientos: p.items } };
  },
};

/** Cuántas unidades de una moneda por una de la otra, con hasta 6 cifras. */
const cotizacion = (numerador: number, denominador: number): number => Number((numerador / denominador).toPrecision(6));

export const cotizacionesDeCambios: HerramientaDelAsistente = {
  definicion: {
    nombre: "cotizaciones_de_cambios",
    descripcion:
      "A cuánto se cambió: la cotización de cada cambio de moneda, en los dos sentidos, y el promedio de cada par según los montos. Son los cambios que cargaron, no la cotización del mercado. No convierte gastos.",
    parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE, ...PARAMETROS_DE_PAGINA }, required: ["viaje"], additionalProperties: false },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const enUnidades = (minor: number, codigo: string): number => minor / 10 ** monedaDe(d, codigo).decimales;
    const cambios = (d.movimientos ?? []).flatMap((x) =>
      x.tipo === "CAMBIO" && x.monedaSale !== null && x.monedaEntra !== null && x.montoSaleMinor !== null && x.montoEntraMinor !== null && x.monedaSale !== x.monedaEntra
        ? [{ cuando: x.cuando, de: x.monedaSale, a: x.monedaEntra, sale: x.montoSaleMinor, entra: x.montoEntraMinor }]
        : [],
    );
    const fila = (de: string, a: string, sale: number, entra: number): Record<string, unknown> => ({
      entregado: texto(sale, de, d),
      recibido: texto(entra, a, d),
      [`${a}_por_${de}`]: cotizacion(enUnidades(entra, a), enUnidades(sale, de)),
      [`${de}_por_${a}`]: cotizacion(enUnidades(sale, de), enUnidades(entra, a)),
    });
    const pares = [...new Set(cambios.map((c) => `${c.de} ${c.a}`))].sort().map((par) => {
      const suyos = cambios.filter((c) => `${c.de} ${c.a}` === par);
      const [de, a] = par.split(" ") as [string, string];
      return { de, a, cambios: suyos.length, promedio: fila(de, a, suyos.reduce((s, c) => s + c.sale, 0), suyos.reduce((s, c) => s + c.entra, 0)) };
    });
    const p = paginar(cambios, parametros, (c) => ({ cuando: cuando(c.cuando, d), ...fila(c.de, c.a, c.sale, c.entra) }));
    return { resultado: { viaje: cabecera(d), pares, ...p.resumen, cambios: p.items } };
  },
};

export const diasDeEfectivoRestantes: HerramientaDelAsistente = {
  definicion: {
    nombre: "dias_de_efectivo_restantes",
    descripcion:
      "Estimación: para cuántos días alcanza el efectivo de una moneda, según lo gastado en efectivo en los últimos días completos. Es una cuenta aproximada y hay que decirlo con su supuesto. Usala para «¿nos alcanza el efectivo?». No es el saldo: usá saldo_de_efectivo.",
    parametros: {
      type: "object",
      properties: { viaje: PARAMETRO_VIAJE, moneda: MONEDA, ventana_dias: { type: "integer", minimum: 1, maximum: 30, description: "Cuántos días completos promediar (por defecto 3)." } },
      required: ["viaje", "moneda"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const codigo = String(parametros["moneda"]).toUpperCase();
    const m = d.viaje.monedas.find((x) => x.codigo === codigo && x.habilitada);
    if (m === undefined) return { error: `No hay efectivo en esa moneda; las monedas son ${d.viaje.monedas.filter((x) => x.habilitada).map((x) => x.codigo).join(", ")}.` };
    const s = saldoDe(d, m);
    const base = { viaje: cabecera(d), moneda: codigo, saldo: texto(s.saldo, codigo, d) };
    if (s.base === "ninguna") return { resultado: { ...base, no_se_puede: "No hay efectivo inicial ni un ajuste: no se sabe cuánto se tiene." } };
    if (s.saldo <= 0) return { resultado: { ...base, dias: 0 } };
    const hoy = diaEnLaZona(contexto.ahora, d.viaje.zonaHoraria);
    const ventana = typeof parametros["ventana_dias"] === "number" ? parametros["ventana_dias"] : 3;
    const { fechaInicio, fechaFin } = d.viaje;
    if (fechaInicio !== null && hoy < fechaInicio) return { resultado: { ...base, no_se_puede: "El viaje todavía no empezó: no hay gasto diario que promediar." } };
    if (terminado(d, hoy)) return { resultado: { ...base, no_se_puede: "El viaje ya terminó." } };
    const enEfectivo = d.gastos.filter((g) => !g.eliminado && g.metodoPago === "EFECTIVO" && g.moneda === codigo);
    // los últimos días completos del viaje; sin fecha de inicio, desde el primer gasto en efectivo
    const primero = fechaInicio ?? enEfectivo.map((g) => g.diaImputado).sort()[0] ?? hoy;
    const dias: string[] = [];
    for (let dia = primero; dia < hoy; dia = diaSiguiente(dia)) {
      if (fechaFin !== null && d.viaje.estadoManual !== "EN_CURSO" && dia > fechaFin) break;
      dias.push(dia);
      if (dias.length > ventana) dias.shift();
    }
    if (dias.length === 0) return { resultado: { ...base, no_se_puede: "Todavía no hay un día completo del viaje para promediar." } };
    const gastado = enEfectivo.filter((g) => dias.includes(g.diaImputado)).reduce((t, g) => t + g.montoMinor, 0);
    const media = Math.floor(gastado / dias.length);
    if (media <= 0) return { resultado: { ...base, no_se_puede: "No hubo gastos en efectivo en esos días." } };
    const alcanza = Math.floor(s.saldo / media);
    const quedan = fechaFin !== null && fechaFin >= hoy ? diasContandoAmbos(hoy, fechaFin) : null;
    return {
      resultado: {
        ...base,
        dias: alcanza,
        gasto_diario_medio: texto(media, codigo, d),
        supuesto: `Promedio de los gastos del día a día en efectivo de ${dias.length} día(s) completo(s), sin gastos fijos.`,
        ...(quedan === null ? {} : { dias_que_quedan_de_viaje: quedan, alcanza_hasta_el_final: alcanza >= quedan }),
      },
    };
  },
};
