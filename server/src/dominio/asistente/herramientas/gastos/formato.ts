// Cómo se le muestra un gasto al asistente: los montos ya formateados, los nombres en lugar de los ids y sin los campos vacíos.

import { diaDeLaSemana, diaEnLaZona, horaEnLaZona } from "../../../base/estadoViaje.js";
import type { DetalleDelViaje, GastoVisto, MonedaDelViaje } from "../../vista.js";
import { dinero } from "../comun.js";
import { cargadoEseDia, puntoDe } from "./distancia.js";

const METODOS: Readonly<Record<string, string>> = {
  EFECTIVO: "Efectivo",
  CREDITO: "Tarjeta de crédito",
  DEBITO: "Tarjeta de débito",
  PIX: "Pix",
  TRANSFERENCIA: "Transferencia o QR",
  OTRO: "Otro",
};
/** El orden en que la app muestra las formas de pago. */
export const ORDEN_DE_METODOS = Object.keys(METODOS);
export const METODOS_DE_PAGO = ORDEN_DE_METODOS;
export const nombreDelMetodo = (codigo: string): string => METODOS[codigo] ?? codigo;

/** La moneda como la configuró el viaje; si ya no está, solo con su código. */
export function monedaDe(detalle: DetalleDelViaje, codigo: string): Pick<MonedaDelViaje, "codigo" | "simbolo" | "decimales"> {
  return detalle.viaje.monedas.find((m) => m.codigo === codigo) ?? { codigo, simbolo: codigo, decimales: 0 };
}

export const categoriaDe = (detalle: DetalleDelViaje, id: string): string => detalle.categorias.find((c) => c.id === id)?.nombre ?? "Otro";
/** A quiénes se nombra como parte del viaje: los sacados solo si cargaron algún gasto (cuenta la papelera). */
export const integrantesALaVista = (detalle: DetalleDelViaje) =>
  detalle.integrantes.filter((i) => i.yaNoEsta !== true || detalle.gastos.some((g) => g.autor === i.id));

/** El apodo para listas y sumas por persona: a quien se sacó se le dice. */
export const apodoConSituacion = (i: { readonly apodo: string; readonly yaNoEsta?: boolean }): string => (i.yaNoEsta === true ? `${i.apodo} (ya no está)` : i.apodo);

export const integranteDe = (detalle: DetalleDelViaje, id: string | null): string | null => (id === null ? null : (detalle.integrantes.find((i) => i.id === id)?.apodo ?? null));

/** Un gasto con todos sus datos; lo que no tiene valor no se muestra. */
export function filaDeGasto(g: GastoVisto, d: DetalleDelViaje, conViaje = false): Record<string, unknown> {
  const zona = d.viaje.zonaHoraria;
  const ocurrio = diaEnLaZona(g.cuandoOcurrio, zona);
  const fila: Record<string, unknown> = {
    id: g.id,
    ...(conViaje ? { viaje: d.viaje.nombre } : {}),
    dia: g.diaImputado,
    dia_semana: diaDeLaSemana(g.diaImputado),
    hora: horaEnLaZona(g.cuandoOcurrio, zona),
    // cuenta para un día distinto del de su hora (una cena pasada la medianoche, o algo anotado después): se dice de qué día es la hora
    ...(cargadoEseDia(g, zona) ? {} : { hora_registrada_el: ocurrio, cargado_otro_dia: true }),
    monto: dinero(g.montoMinor, monedaDe(d, g.moneda)),
    categoria: categoriaDe(d, g.categoriaId),
    ...(g.concepto === null ? {} : { concepto: g.concepto }),
    ...(g.lugar === null ? {} : { lugar: g.lugar }),
    ...(g.metodoPago === null ? {} : { metodo_pago: nombreDelMetodo(g.metodoPago) }),
    ...(g.aliasTarjeta === null ? {} : { alias_tarjeta: g.aliasTarjeta }),
    ...(g.nota === null ? {} : { nota: g.nota }),
  };
  const quien = integranteDe(d, g.autor);
  if (quien !== null) fila["registrado_por"] = quien;
  // un GPS que no dice dónde fue no se entrega
  if (puntoDe(g, zona) !== null) fila["ubicacion"] = { lat: g.lat, lon: g.lon, ...(g.precisionM === null ? {} : { precision_m: g.precisionM }) };
  if (g.comprobantes > 0) fila["comprobantes"] = g.comprobantes;
  if (g.eliminado) fila["en_papelera"] = true;
  return fila;
}
