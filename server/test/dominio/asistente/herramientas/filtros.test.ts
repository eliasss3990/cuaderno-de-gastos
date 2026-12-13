import { describe, expect, it } from "vitest";
import { filtrar as filtrarViajes } from "../../../../src/dominio/asistente/herramientas/gastos/filtros.js";
import { aProximadamente, normalizarBusqueda, normalizarLugar } from "../../../../src/dominio/asistente/herramientas/gastos/texto.js";
import { HERRAMIENTAS_DE_GASTOS } from "../../../../src/dominio/asistente/herramientas/gastos/index.js";
import { RegistroDeHerramientas } from "../../../../src/dominio/asistente/herramientas/registro.js";
import { alMediodiaDe, contexto } from "../../../ayudas/vistaDeMentira.js";
import { detalleDe, gasto } from "../../../ayudas/detalleDeMentira.js";

const ids = (r: ReturnType<typeof filtrarViajes>): string[] => ("error" in r ? [`ERROR ${r.error}`] : r.items.map((i) => i.g.id));
const filtrar = (gastos: ReturnType<typeof gasto>[], p: Record<string, unknown>, viaje = {}, papelera = false) => filtrarViajes([detalleDe(gastos, viaje)], p, { etapaPorDefecto: "ambas", papelera });

describe("texto: las dos formas de comparar de la app", () => {
  it("la búsqueda pasa a minúsculas y quita las tildes, sin tocar los espacios", () => {
    expect(normalizarBusqueda("Super ÑANDÚ")).toBe("super nandu");
    expect(normalizarBusqueda("  A  B ")).toBe("  a  b ");
  });

  it("el lugar también colapsa espacios (también los duros), recorta y baja a minúsculas", () => {
    expect(normalizarLugar("  Super   Ñandú \n")).toBe("super nandu");
    expect(normalizarLugar("DO   Porto")).toBe("do porto");
    expect(normalizarLugar("   ")).toBe("");
  });

  it("palabras parecidas: una letra de más, de menos o cambiada, nada más", () => {
    for (const [a, b] of [["parrilla", "parrilla"], ["parrilla", "parrila"], ["parrila", "parrilla"], ["parrilla", "parrulla"], ["casa", "casas"], ["casas", "casa"]]) expect(aProximadamente(a!, b!), `${a} ~ ${b}`).toBe(true);
    for (const [a, b] of [["parrilla", "parrull"], ["casa", "casaxx"], ["casaxx", "casa"], ["casa", "cosas"], ["abc", "xyz"], ["", "ab"]]) expect(aProximadamente(a!, b!), `${a} !~ ${b}`).toBe(false);
  });
});

describe("filtros con datos armados a medida", () => {
  it("«lugar» ignora mayúsculas, tildes y espacios de más al comparar", () => {
    const g = [gasto(1, { lugar: "Do  Porto" }), gasto(2, { lugar: "DO PORTO" }), gasto(3, { lugar: "Otro sitio" })];
    expect(ids(filtrar(g, { lugar: "do porto" }))).toEqual(["g1", "g2"]);
  });

  it("el monto aproximado abarca del 90 % al 110 %, bordes incluidos", () => {
    const g = [gasto(1, { montoMinor: 89_999 }), gasto(2, { montoMinor: 90_000 }), gasto(3, { montoMinor: 100_000 }), gasto(4, { montoMinor: 110_000 }), gasto(5, { montoMinor: 110_001 })];
    expect(ids(filtrar(g, { moneda: "PYG", monto_aprox: 100_000 }))).toEqual(["g2", "g3", "g4"]);
  });

  it("el mínimo y el máximo incluyen el borde, y en reales se piden en reales", () => {
    const g = [gasto(1, { montoMinor: 9_999, moneda: "BRL" }), gasto(2, { montoMinor: 10_000, moneda: "BRL" }), gasto(3, { montoMinor: 20_000, moneda: "BRL" }), gasto(4, { montoMinor: 20_001, moneda: "BRL" })];
    expect(ids(filtrar(g, { moneda: "BRL", monto_min: 100, monto_max: 200 }))).toEqual(["g2", "g3"]);
  });

  it("sin fecha de inicio no hay preparación: todo es del viaje", () => {
    const g = [gasto(1, { diaImputado: "2027-01-01" }), gasto(2, { diaImputado: "2027-02-16" })];
    const sinInicio = { fechaInicio: null, fechaFin: null };
    expect(ids(filtrarViajes([detalleDe(g, sinInicio)], { etapa: "viaje" }, { etapaPorDefecto: "ambas", papelera: false }))).toEqual(["g1", "g2"]);
    expect(ids(filtrarViajes([detalleDe(g, sinInicio)], { etapa: "preparacion" }, { etapaPorDefecto: "ambas", papelera: false }))).toEqual([]);
  });

  it("con fecha de inicio, un gasto del mismo día de inicio es del viaje y uno anterior es de preparación", () => {
    const g = [gasto(1, { diaImputado: "2027-02-14" }), gasto(2, { diaImputado: "2027-02-15" })];
    expect(ids(filtrarViajes([detalleDe(g)], { etapa: "preparacion" }, { etapaPorDefecto: "ambas", papelera: false }))).toEqual(["g1"]);
    expect(ids(filtrarViajes([detalleDe(g)], { etapa: "viaje" }, { etapaPorDefecto: "ambas", papelera: false }))).toEqual(["g2"]);
  });

  it("la búsqueda aproximada solo vale para palabras de 5 letras o más", () => {
    const g = [gasto(1, { concepto: "casa" }), gasto(2, { concepto: "parrilla" })];
    expect(ids(filtrar(g, { texto: "caso" }))).toEqual([]);
    expect(ids(filtrar(g, { texto: "parrila" }))).toEqual(["g2"]);
  });

  it("en una búsqueda parcial van primero los gastos que aciertan más palabras, aunque sean más viejos", () => {
    // g1 (más reciente) acierta una palabra; g2 (más viejo) acierta dos pero no las tres
    const g = [gasto(1, { concepto: "cena" }), gasto(2, { concepto: "cena con vino", cuandoOcurrio: 1 })];
    const r = filtrar(g, { texto: "cena vino helado" });
    expect(ids(r)).toEqual(["g2", "g1"]);
    expect((r as { coincidencia: string }).coincidencia).toBe("parcial");
  });

  it("la papelera y los gastos activos nunca se mezclan", () => {
    const g = [gasto(1), gasto(2, { eliminado: true })];
    expect(ids(filtrar(g, {}))).toEqual(["g1"]);
    expect(ids(filtrar(g, {}, {}, true))).toEqual(["g2"]);
  });

  it("una categoría o un integrante se eligen por nombre sin importar mayúsculas ni tildes, o por id", () => {
    const g = [gasto(1, { categoriaId: "comida", autor: "ana" }), gasto(2, { autor: "beto" })];
    expect(ids(filtrar(g, { categoria: "COMIDA" }))).toEqual(["g1"]);
    expect(ids(filtrar(g, { categoria: "comida" }))).toEqual(["g1"]);
    expect(ids(filtrar(g, { integrante: "ANA" }))).toEqual(["g1"]);
    expect(ids(filtrar(g, { integrante: "beto" }))).toEqual(["g2"]);
  });
});

describe("herramientas con datos armados a medida", () => {
  const registro = new RegistroDeHerramientas(HERRAMIENTAS_DE_GASTOS);
  const ver = (gastos: ReturnType<typeof gasto>[], ahora: string, herramienta: string, p: object, viaje = {}) => {
    const d = detalleDe(gastos, viaje);
    return registro.ejecutar(herramienta, { viaje: "t1", ...p }, contexto([d.viaje], alMediodiaDe(ahora), ["t1"], [d]));
  };

  it("buscar_gastos devuelve primero lo que más se parece, aunque sea más viejo, y respeta el orden si se pide otro", () => {
    // g2 es más viejo pero acierta dos palabras; g1 es más nuevo y acierta una
    const g = [gasto(1, { concepto: "cena", montoMinor: 9000 }), gasto(2, { concepto: "cena con vino", cuandoOcurrio: 1, montoMinor: 1000 })];
    const buscar = (p: object) => (ver(g, "2027-02-18", "buscar_gastos", { texto: "cena vino helado", ...p }) as { resultado: { coincidencia: string; gastos: { id: string }[] } }).resultado;
    expect(buscar({}).gastos.map((x) => x.id)).toEqual(["g2", "g1"]);
    expect(buscar({}).coincidencia).toBe("parcial");
    expect(buscar({ orden: "monto_desc", moneda: "PYG" }).gastos.map((x) => x.id)).toEqual(["g1", "g2"]);
  });

  it("gasto_por_dia: con el viaje ya terminado, por defecto llega hasta el último día del viaje y no hasta hoy", () => {
    const r = ver([gasto(1)], "2027-03-10", "gasto_por_dia", {}) as { resultado: { desde: string; hasta: string; dias: unknown[] } };
    expect([r.resultado.desde, r.resultado.hasta, r.resultado.dias.length]).toEqual(["2027-02-15", "2027-02-28", 14]);
  });

  it("gasto_por_dia: da 45 días y dice desde dónde seguir", () => {
    const largo = { fechaInicio: "2027-01-01", fechaFin: "2027-02-28" };
    const r = ver([], "2027-04-30", "gasto_por_dia", {}, largo) as { resultado: { dias: unknown[]; siguiente_desde?: string } };
    expect([r.resultado.dias.length, r.resultado.siguiente_desde]).toEqual([45, "2027-02-15"]);
    const resto = ver([], "2027-04-30", "gasto_por_dia", { desde: "2027-02-15" }, largo) as { resultado: { dias: unknown[]; siguiente_desde?: string } };
    expect([resto.resultado.dias.length, resto.resultado.siguiente_desde]).toEqual([14, undefined]);
  });

  it("gastos_agrupados: los porcentajes son del total de esa moneda con un decimal", () => {
    const g = [gasto(1, { montoMinor: 34_000, moneda: "BRL", categoriaId: "comida" }), gasto(2, { montoMinor: 20_400, moneda: "BRL" })];
    const r = ver(g, "2027-02-18", "gastos_agrupados", { por: "categoria" }) as { resultado: { grupos: { nombre: string; totales: { porcentaje: number }[] }[] } };
    expect(Object.fromEntries(r.resultado.grupos.map((x) => [x.nombre, x.totales[0]?.porcentaje]))).toEqual({ Comida: 62.5, Otro: 37.5 });
  });

  it("gastos_agrupados por lugar: dos escrituras del mismo lugar son un grupo y se muestra como se escribió la última vez", () => {
    const g = [gasto(1, { lugar: "Do  Porto" }), gasto(2, { lugar: "do porto " }), gasto(3, { lugar: "Otro" })];
    const r = ver(g, "2027-02-18", "gastos_agrupados", { por: "lugar" }) as { resultado: { grupos: { nombre: string; cantidad: number }[] } };
    expect(r.resultado.grupos).toMatchObject([{ nombre: "Do Porto", cantidad: 2 }, { nombre: "Otro", cantidad: 1 }]);
  });
});
