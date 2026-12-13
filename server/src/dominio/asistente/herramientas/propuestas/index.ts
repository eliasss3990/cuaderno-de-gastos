// Herramientas que PROPONEN un cambio en los gastos. Ninguna escribe: dejan una tarjeta que la persona confirma en su celular.

import { diaEnLaZona, estadoDelViaje } from "../../../base/estadoViaje.js";
import { uuidV7 } from "../../../identidad/credenciales.js";
import type { CamposPropuestos, PropuestaNueva } from "../../propuestas.js";
import type { DetalleDelViaje, GastoVisto } from "../../vista.js";
import { dinero, PARAMETRO_VIAJE } from "../comun.js";
import { elegirViajes, esFecha } from "../gastos/filtros.js";
import { categoriaDe, METODOS_DE_PAGO, monedaDe, nombreDelMetodo } from "../gastos/formato.js";
import type { ContextoDeHerramienta, Esquema, HerramientaDelAsistente, RespuestaDeHerramienta } from "../tipos.js";

/** El día completo, en los años que acepta el servidor. */
const FECHA = /^(19|2\d)\d{2}-\d{2}-\d{2}$/;
/** Los métodos con los que la app guarda un alias. */
const CON_TARJETA = new Set(["CREDITO", "DEBITO"]);
const SIN_TARJETA = "El alias solo va con tarjeta de crédito o débito.";
const MAX_MONTO_MENOR = 1_000_000_000_000;

const texto = (max: number, description?: string, minimo = 1): Esquema => ({ type: "string", minLength: minimo, maxLength: max, ...(description === undefined ? {} : { description }) });
const CAMPOS: Readonly<Record<string, Esquema>> = {
  monto: { type: "number", minimum: 0, description: "En la moneda (80 es 80)." },
  moneda: texto(8, "PYG, BRL… Si no está claro, preguntá."),
  categoria: texto(100, "Nombre de una categoría del viaje."),
  metodo_pago: { type: "string", enum: METODOS_DE_PAGO },
  lugar: texto(200, undefined, 0),
  concepto: texto(200, undefined, 0),
  alias_tarjeta: texto(200, "Solo con tarjeta.", 0),
  nota: texto(1000, undefined, 0),
  dia: texto(10, "AAAA-MM-DD; sin decirlo, hoy."),
};
const GASTO = texto(100, "Id del gasto.");

const AVISO = "Todavía NO se guardó. La persona ve abajo una tarjeta con los datos y los botones Confirmar y Cancelar: pedile en una línea que la revise, sin repetir los datos. Para cambiar algo, volvé a proponer.";

function abierto(d: DetalleDelViaje, ahora: number): boolean {
  return estadoDelViaje(d.viaje, ahora) !== "CERRADO";
}

/** Lo pedido, traducido a como se guarda un gasto. */
function traducir(p: Readonly<Record<string, unknown>>, d: DetalleDelViaje, moneda: string | null): { readonly datos: Record<string, string | number | null> } | { readonly error: string } {
  const datos: Record<string, string | number | null> = {};
  if (typeof p["moneda"] === "string") {
    const codigo = p["moneda"].toUpperCase();
    const habilitadas = d.viaje.monedas.filter((m) => m.habilitada).map((m) => m.codigo);
    if (!habilitadas.includes(codigo)) return { error: `El viaje no usa ${codigo.slice(0, 8)}; usa ${habilitadas.join(", ")}.` };
    datos["moneda"] = codigo;
    moneda = codigo;
  }
  if (typeof p["monto"] === "number") {
    if (moneda === null) return { error: "Falta la moneda: preguntá en cuál fue." };
    const m = monedaDe(d, moneda);
    const exacto = p["monto"] * 10 ** m.decimales;
    const menor = Math.round(exacto);
    if (Math.abs(exacto - menor) > 1e-6) return { error: m.decimales === 0 ? `En ${m.codigo} no van centavos.` : `El monto admite hasta ${m.decimales} decimales.` };
    if (menor <= 0 || menor > MAX_MONTO_MENOR) return { error: "El monto tiene que ser mayor que cero y razonable." };
    datos["monto_minor"] = menor;
  }
  if (typeof p["categoria"] === "string") {
    const pedida = p["categoria"].trim().toLowerCase();
    const c = d.categorias.find((x) => !x.archivada && (x.id === p["categoria"] || x.nombre.toLowerCase() === pedida));
    if (c === undefined) return { error: `No hay esa categoría. Las que hay: ${d.categorias.filter((x) => !x.archivada).map((x) => x.nombre).join(", ")}.` };
    datos["categoria_id"] = c.id;
  }
  if (typeof p["metodo_pago"] === "string") datos["metodo_pago"] = p["metodo_pago"];
  for (const campo of ["lugar", "concepto", "alias_tarjeta", "nota"] as const) {
    const v = p[campo];
    if (typeof v !== "string") continue;
    // sin caracteres de control, que el servidor rechaza al guardar; la nota conserva sus renglones
    const limpio = (campo === "nota" ? v.replaceAll("\r\n", "\n").replace(/[\u0000-\u0008\u000b-\u001f\u007f-\u009f]/g, " ") : v.replace(/[\u0000-\u001f\u007f-\u009f]/g, " ")).trim();
    datos[campo] = limpio === "" ? null : limpio;
  }
  if (typeof p["dia"] === "string") {
    if (!FECHA.test(p["dia"]) || !esFecha(p["dia"])) return { error: "Esa fecha no existe; va como AAAA-MM-DD." };
    if (d.viaje.fechaFin !== null && p["dia"] > d.viaje.fechaFin) return { error: `El viaje termina el ${d.viaje.fechaFin}: no se puede cargar después.` };
    datos["dia_imputado"] = p["dia"];
  }
  return { datos };
}

const actuales = (g: GastoVisto): Record<string, string | number | null> => ({
  monto_minor: g.montoMinor,
  moneda: g.moneda,
  categoria_id: g.categoriaId,
  dia_imputado: g.diaImputado,
  concepto: g.concepto,
  lugar: g.lugar,
  metodo_pago: g.metodoPago,
  alias_tarjeta: g.aliasTarjeta,
  nota: g.nota,
});

/** «R$ 150,00 · Comida · Do Porto · 2027-02-16». */
function describir(c: CamposPropuestos, d: DetalleDelViaje): string {
  const moneda = String(c["moneda"]);
  return [
    dinero(Number(c["monto_minor"]), monedaDe(d, moneda)).texto,
    categoriaDe(d, String(c["categoria_id"])),
    c["concepto"],
    c["lugar"],
    typeof c["metodo_pago"] === "string" ? nombreDelMetodo(c["metodo_pago"]) : null,
    c["dia_imputado"],
    c["alias_tarjeta"],
    typeof c["nota"] === "string" ? `nota: ${c["nota"]}` : null,
  ]
    .filter((x) => x !== null && x !== undefined && x !== "")
    // corto: se le recuerda al asistente en cada mensaje
    .map((x) => String(x).slice(0, 40))
    .join(" · ");
}

function proponer(contexto: ContextoDeHerramienta, nueva: PropuestaNueva): RespuestaDeHerramienta {
  return contexto.proponer?.(nueva) === true ? { resultado: { propuesta: nueva.resumen, aviso: AVISO } } : { error: "Ahora no se puede proponer el cambio." };
}

/** El viaje (tiene que estar abierto) y, si se pide, el gasto. */
function ubicar(parametros: Readonly<Record<string, unknown>>, contexto: ContextoDeHerramienta): { readonly d: DetalleDelViaje } | { readonly error: string } {
  const v = elegirViajes(parametros, contexto, false);
  if ("error" in v) return v;
  const d = v.detalles[0] as DetalleDelViaje;
  return abierto(d, contexto.ahora) ? { d } : { error: "Ese viaje está cerrado: para cambiar gastos hay que reabrirlo en la app." };
}

const definicion = (nombre: string, descripcion: string, propiedades: Readonly<Record<string, Esquema>>, obligatorios: string[]): HerramientaDelAsistente["definicion"] => ({
  nombre,
  descripcion,
  parametros: { type: "object", properties: { viaje: PARAMETRO_VIAJE, ...propiedades }, required: ["viaje", ...obligatorios], additionalProperties: false },
});

const SIN_UBICACION: Esquema = { type: "boolean", description: "true solo si piden no guardar la ubicación." };

export const proponerGasto: HerramientaDelAsistente = {
  definicion: definicion(
    "proponer_gasto",
    "Propone cargar un gasto nuevo; la persona lo confirma. Usala cuando cuentan un gasto para anotar. Sin monto o sin moneda no la llames: preguntá. No inventes datos. Elegí la categoría del viaje que mejor vaya con el gasto (mirá «categorias»); «Otro» solo si ninguna va.",
    { ...CAMPOS, sin_ubicacion: SIN_UBICACION },
    ["monto", "moneda"],
  ),
  ejecutar(parametros, contexto) {
    const u = ubicar(parametros, contexto);
    if ("error" in u) return u;
    const { d } = u;
    const t = traducir(parametros, d, null);
    if ("error" in t) return t;
    if (typeof t.datos["alias_tarjeta"] === "string" && !CON_TARJETA.has(String(t.datos["metodo_pago"]))) return { error: SIN_TARJETA };
    const hoy = diaEnLaZona(contexto.ahora, d.viaje.zonaHoraria);
    const datos: CamposPropuestos = {
      categoria_id: "otro",
      // pasado el fin, el día propuesto es el último, como en la pantalla de cargar
      dia_imputado: d.viaje.fechaFin !== null && hoy > d.viaje.fechaFin ? d.viaje.fechaFin : hoy,
      concepto: null,
      lugar: null,
      metodo_pago: null,
      alias_tarjeta: null,
      nota: null,
      ...t.datos,
    };
    return proponer(contexto, {
      tipo: "cargar",
      viajeId: d.viaje.id,
      gastoId: uuidV7(contexto.ahora),
      datos,
      antes: {},
      sinUbicacion: parametros["sin_ubicacion"] === true,
      resumen: `cargar ${describir(datos, d)}`,
    });
  },
};

export const proponerCambio: HerramientaDelAsistente = {
  definicion: definicion("proponer_cambio_de_gasto", "Propone cambiar datos de un gasto ya cargado; mandá solo lo que cambia (vacío borra un texto). Buscá antes el id; si hay varios posibles, preguntá cuál.", { gasto: GASTO, ...CAMPOS }, ["gasto"]),
  ejecutar(parametros, contexto) {
    const u = ubicar(parametros, contexto);
    if ("error" in u) return u;
    const { d } = u;
    const g = d.gastos.find((x) => x.id === parametros["gasto"] && !x.eliminado);
    if (g === undefined) return { error: "No hay un gasto activo con ese id en ese viaje. Buscalo con buscar_gastos." };
    if (typeof parametros["moneda"] === "string" && parametros["moneda"].toUpperCase() !== g.moneda && typeof parametros["monto"] !== "number") return { error: "Al cambiar la moneda hace falta decir el monto en la nueva." };
    const t = traducir(parametros, d, g.moneda);
    if ("error" in t) return t;
    const antes = actuales(g);
    const metodo = String(t.datos["metodo_pago"] ?? g.metodoPago);
    if (typeof t.datos["alias_tarjeta"] === "string" && !CON_TARJETA.has(metodo)) return { error: SIN_TARJETA };
    // al dejar de pagar con tarjeta la app borra el alias: la tarjeta de confirmación lo muestra
    if (!CON_TARJETA.has(metodo) && g.aliasTarjeta !== null) t.datos["alias_tarjeta"] = null;
    const datos = Object.fromEntries(Object.entries(t.datos).filter(([campo, valor]) => antes[campo] !== valor));
    if (Object.keys(datos).length === 0) return { error: "Con eso el gasto queda igual: no hay nada que cambiar." };
    return proponer(contexto, {
      tipo: "editar",
      viajeId: d.viaje.id,
      gastoId: g.id,
      datos,
      antes,
      sinUbicacion: false,
      resumen: `cambiar ${describir(antes, d)} a ${describir({ ...antes, ...datos }, d)}`,
    });
  },
};

/** Mandar a la papelera o restaurar: solo cambia dónde está el gasto. */
function deLaPapelera(tipo: "papelera" | "restaurar", nombre: string, descripcion: string): HerramientaDelAsistente {
  return {
    definicion: definicion(nombre, descripcion, { gasto: GASTO }, ["gasto"]),
    ejecutar(parametros, contexto) {
      const u = ubicar(parametros, contexto);
      if ("error" in u) return u;
      const { d } = u;
      const g = d.gastos.find((x) => x.id === parametros["gasto"] && x.eliminado === (tipo === "restaurar"));
      if (g === undefined) return { error: tipo === "papelera" ? "No hay un gasto activo con ese id en ese viaje." : "Ese gasto no está en la papelera." };
      const antes = actuales(g);
      return proponer(contexto, {
        tipo,
        viajeId: d.viaje.id,
        gastoId: g.id,
        datos: {},
        antes,
        sinUbicacion: false,
        resumen: `${tipo === "papelera" ? "mandar a la papelera" : "restaurar"} ${describir(antes, d)}`,
      });
    },
  };
}

export const HERRAMIENTAS_DE_PROPUESTAS: readonly HerramientaDelAsistente[] = [
  proponerGasto,
  proponerCambio,
  deLaPapelera("papelera", "proponer_borrar_gasto", "Propone mandar un gasto a la papelera (se puede restaurar). No existe borrar para siempre."),
  deLaPapelera("restaurar", "proponer_restaurar_gasto", "Propone sacar un gasto de la papelera."),
];
