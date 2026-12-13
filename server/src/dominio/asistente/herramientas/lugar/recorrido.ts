// Por dónde anduvimos: el recorrido de un día y lo que pasó alrededor de un gasto.

import { diaDeLaSemana, horaEnLaZona, diaEnLaZona } from "../../../base/estadoViaje.js";
import type { DetalleDelViaje, GastoVisto } from "../../vista.js";
import { PARAMETRO_VIAJE } from "../comun.js";
import { cargadoEseDia, metrosEntre, puntoDe } from "../gastos/distancia.js";
import { elegirViajes, esFecha, PARAMETROS_DE_FILTRO } from "../gastos/filtros.js";
import { filaDeGasto } from "../gastos/formato.js";
import { PARAMETROS_DE_PAGINA, paginar, TOPE_DE_FILAS } from "../gastos/paginas.js";
import type { HerramientaDelAsistente } from "../tipos.js";

/** Del más viejo al más nuevo, sin la papelera. */
const enOrdenDeHora = (d: DetalleDelViaje): GastoVisto[] => d.gastos.filter((g) => !g.eliminado).reverse();
const cabecera = (d: DetalleDelViaje) => ({ id: d.viaje.id, nombre: d.viaje.nombre });
const minutosEntre = (a: GastoVisto, b: GastoVisto): number => Math.round((b.cuandoOcurrio - a.cuandoOcurrio) / 60_000);

export const recorridoDelDia: HerramientaDelAsistente = {
  definicion: {
    nombre: "recorrido_del_dia",
    descripcion:
      "Los gastos de un día en orden de hora, con los metros y minutos desde el anterior que tiene ubicación. Usala para «¿por dónde anduvimos el martes?». No sirve para sumar: usá total_gastado.",
    parametros: {
      type: "object",
      properties: { viaje: PARAMETRO_VIAJE, dia: PARAMETROS_DE_FILTRO["desde"] as Record<string, unknown>, ...PARAMETROS_DE_PAGINA },
      required: ["viaje", "dia"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const dia = String(parametros["dia"]);
    if (!esFecha(dia)) return { error: "Esa fecha no existe; va como AAAA-MM-DD." };
    const zona = d.viaje.zonaHoraria;
    const delDia = enOrdenDeHora(d).filter((g) => g.diaImputado === dia);
    let anterior: GastoVisto | null = null;
    // se arma todo de una vez: la distancia de cada uno depende del anterior con ubicación
    const filas: Record<string, unknown>[] = delDia
      .filter((g) => cargadoEseDia(g, zona))
      .map((g) => {
        const punto = puntoDe(g, zona);
        const previo = anterior === null ? null : puntoDe(anterior, zona);
        const fila = {
          ...filaDeGasto(g, d),
          ...(punto !== null && previo !== null && anterior !== null ? { metros_desde_el_anterior: Math.round(metrosEntre(previo, punto)), minutos_desde_el_anterior: minutosEntre(anterior, g) } : {}),
        };
        if (punto !== null) anterior = g;
        return fila;
      });
    // los cargados otro día van al final: su hora y su GPS son los de cuando se anotaron
    filas.push(...delDia.filter((g) => !cargadoEseDia(g, zona)).map((g) => filaDeGasto(g, d)));
    const p = paginar(filas, parametros, (f) => f);
    return { resultado: { viaje: cabecera(d), dia, dia_semana: diaDeLaSemana(dia), ...p.resumen, gastos: p.items } };
  },
};

export const gastosAlrededorDe: HerramientaDelAsistente = {
  definicion: {
    nombre: "gastos_alrededor_de",
    descripcion:
      "Un gasto y los que hizo la familia justo antes y después (de cualquiera), con los minutos de diferencia. Usala para «¿qué hicimos antes de la cena?». No busca por distancia: para eso usá buscar_gastos con cerca_del_gasto.",
    parametros: {
      type: "object",
      properties: {
        viaje: PARAMETRO_VIAJE,
        gasto: { type: "string", minLength: 1, maxLength: 100, description: "Id del gasto." },
        antes: { type: "integer", minimum: 0, maximum: 10, description: "Cuántos antes (por defecto 3)." },
        despues: { type: "integer", minimum: 0, maximum: 10, description: "Cuántos después (por defecto 3)." },
      },
      required: ["viaje", "gasto"],
      additionalProperties: false,
    },
  },
  ejecutar(parametros, contexto) {
    const v = elegirViajes(parametros, contexto, false);
    if ("error" in v) return v;
    const d = v.detalles[0] as DetalleDelViaje;
    const activos = enOrdenDeHora(d);
    const ancla = activos.find((g) => g.id === parametros["gasto"]);
    if (ancla === undefined) return { error: "No hay un gasto activo con ese id en ese viaje. Buscalo con buscar_gastos." };
    const zona = d.viaje.zonaHoraria;
    if (!cargadoEseDia(ancla, zona)) return { error: "Ese gasto se cargó otro día: no se sabe a qué hora fue ni qué hubo antes o después. Usá recorrido_del_dia." };
    // solo los que tienen una hora que dice algo
    const todos = activos.filter((g) => cargadoEseDia(g, zona));
    const i = todos.indexOf(ancla);
    const antes = typeof parametros["antes"] === "number" ? parametros["antes"] : 3;
    const despues = typeof parametros["despues"] === "number" ? parametros["despues"] : 3;
    const gastos = todos.slice(Math.max(0, i - antes), i + despues + 1).map((g) => ({
      ...filaDeGasto(g, d),
      ...(g === ancla ? { es_el_pedido: true } : { minutos_de_diferencia: minutosEntre(ancla, g) }),
    }));
    // si pesan demasiado se sacan los más lejanos al pedido, de un lado y del otro
    let centro = i - Math.max(0, i - antes);
    let recortado = false;
    while (gastos.length > 1 && JSON.stringify(gastos).length > TOPE_DE_FILAS) {
      recortado = true;
      if (centro > gastos.length - 1 - centro) {
        gastos.shift();
        centro -= 1;
      } else gastos.pop();
    }
    const sinHora = activos.filter((g) => g.diaImputado === ancla.diaImputado && !cargadoEseDia(g, zona)).length;
    return { resultado: { viaje: cabecera(d), ...(sinHora > 0 ? { sin_hora: sinHora, sobre_sin_hora: "Gastos de ese día cargados después: no se sabe si fueron antes o después." } : {}), hora_del_pedido: `${diaEnLaZona(ancla.cuandoOcurrio, d.viaje.zonaHoraria)} ${horaEnLaZona(ancla.cuandoOcurrio, d.viaje.zonaHoraria)}`, ...(recortado ? { aviso: "No entraban todos: quedaron los más cercanos en el tiempo." } : {}), gastos } };
  },
};
