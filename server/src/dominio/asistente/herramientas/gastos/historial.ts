// El historial de un gasto: quién cambió qué y cuándo, reconstruido de sus operaciones como lo hace la app en el celular.

import { diaEnLaZona, horaEnLaZona } from "../../../base/estadoViaje.js";
import { formatear } from "../../../base/dinero.js";
import { compararHlc, parsearHlc, type Hlc } from "../../../base/reloj.js";
import type { DetalleDelViaje, OperacionDeGasto } from "../../vista.js";
import { PARAMETRO_VIAJE } from "../comun.js";
import type { HerramientaDelAsistente } from "../tipos.js";
import { elegirViajes } from "./filtros.js";
import { categoriaDe, integranteDe, monedaDe, nombreDelMetodo } from "./formato.js";
import { PARAMETROS_DE_PAGINA, paginar } from "./paginas.js";

/** Los campos que se cuentan, con cómo se nombran y con qué artículo. */
const CAMPOS: Readonly<Record<string, string>> = {
  monto_minor: "el monto",
  moneda: "la moneda",
  categoria_id: "la categoría",
  cuando_ocurrio: "cuándo ocurrió",
  dia_imputado: "el día al que cuenta",
  concepto: "el concepto",
  lugar: "el lugar",
  metodo_pago: "el método de pago",
  alias_tarjeta: "el alias de la tarjeta",
  nota: "la nota",
};

export interface Cambio {
  readonly cuando: string;
  readonly quien: string | null;
  readonly cambio: string;
  readonly antes?: string;
  readonly despues?: string;
}

/** En el orden en que valen (la marca), no en el que llegaron: así «antes» es lo que de verdad había. */
function enOrden(operaciones: readonly OperacionDeGasto[]): { readonly op: OperacionDeGasto; readonly marca: Hlc }[] {
  const conMarca = operaciones.flatMap((op) => {
    const r = parsearHlc(op.marca);
    return r.ok ? [{ op, marca: r.hlc }] : [];
  });
  return conMarca.sort((a, b) => compararHlc(a.marca, b.marca));
}

function decir(campo: string, valor: unknown, moneda: unknown, d: DetalleDelViaje): string {
  if (campo === "monto_minor" && typeof valor === "number") return formatear(valor, monedaDe(d, typeof moneda === "string" ? moneda : ""));
  if (campo === "categoria_id" && typeof valor === "string") return categoriaDe(d, valor);
  if (campo === "metodo_pago" && typeof valor === "string") return nombreDelMetodo(valor);
  if (campo === "cuando_ocurrio" && typeof valor === "number") return `${diaEnLaZona(valor, d.viaje.zonaHoraria)} ${horaEnLaZona(valor, d.viaje.zonaHoraria)}`;
  return String(valor);
}

/** Del más reciente al más viejo. */
export function armarHistorial(operaciones: readonly OperacionDeGasto[], d: DetalleDelViaje): Cambio[] {
  const estado = new Map<string, unknown>();
  const cambios: Cambio[] = [];
  for (const { op, marca } of enOrden(operaciones)) {
    const anotar = (cambio: string, extra: { antes?: string; despues?: string } = {}): void => {
      cambios.push({ cuando: `${diaEnLaZona(marca.ms, d.viaje.zonaHoraria)} ${horaEnLaZona(marca.ms, d.viaje.zonaHoraria)}`, quien: integranteDe(d, op.autor), cambio, ...extra });
    };
    const p = op.payload;
    switch (op.tipo) {
      case "expense.create":
        for (const [k, v] of Object.entries(p ?? {})) estado.set(k, v);
        anotar("creó el gasto");
        break;
      case "expense.update": {
        if (p === null) {
          anotar("cambió algo (el detalle ya no está)");
          break;
        }
        // la moneda con la que se dice un monto: la que trae este cambio o, si no, la que había
        const moneda = p["moneda"] ?? estado.get("moneda");
        for (const [campo, nombre] of Object.entries(CAMPOS)) {
          if (!Object.hasOwn(p, campo)) continue;
          const antes = estado.get(campo) ?? null;
          const despues = p[campo] ?? null;
          if (antes === despues) continue;
          const verbo = antes === null ? "agregó" : despues === null ? "quitó" : "cambió";
          anotar(`${verbo} ${nombre}`, {
            // el monto de antes se dice con la moneda que tenía entonces
            ...(antes === null ? {} : { antes: decir(campo, antes, estado.get("moneda"), d) }),
            ...(despues === null ? {} : { despues: decir(campo, despues, moneda, d) }),
          });
        }
        if (Object.hasOwn(p, "lat")) {
          const habia = (estado.get("lat") ?? null) !== null;
          if (p["lat"] === null) {
            if (habia) anotar("quitó la ubicación");
          } else {
            const precision = typeof p["precision_m"] === "number" ? ` (±${Math.round(p["precision_m"])} m)` : "";
            anotar(`${habia ? "cambió" : "agregó"} la ubicación${precision}`);
          }
        }
        for (const [k, v] of Object.entries(p)) estado.set(k, v);
        break;
      }
      case "expense.delete":
        anotar("lo mandó a la papelera");
        break;
      case "expense.restore":
        anotar("lo restauró");
        break;
      case "attachment.add":
        anotar("agregó un comprobante");
        break;
      case "attachment.remove":
        anotar("quitó un comprobante");
        break;
    }
  }
  return cambios.reverse();
}

export const historialGasto: HerramientaDelAsistente = {
  definicion: {
    nombre: "historial_gasto",
    descripcion:
      "Quién cambió qué y cuándo en un gasto (alta, cada cambio con su antes y después, ubicación, papelera y comprobantes), del más reciente al más viejo. " +
      "Usala para «¿quién cambió este gasto?» o «¿cuánto decía antes?». No sirve para ver cómo está hoy: para eso usá detalle_gasto.",
    parametros: {
      type: "object",
      properties: { viaje: PARAMETRO_VIAJE, gasto: { type: "string", minLength: 1, maxLength: 100, description: "Id del gasto." }, ...PARAMETROS_DE_PAGINA },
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
    const p = paginar(armarHistorial(contexto.operacionesDelGasto(d.viaje.id, g.id), d), parametros, (c) => c);
    return { resultado: { viaje: { id: d.viaje.id, nombre: d.viaje.nombre }, gasto: g.id, ...p.resumen, cambios: p.items } };
  },
};
