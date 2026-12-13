import { describe, expect, it } from "vitest";
import { HERRAMIENTAS_DE_GASTOS } from "../../../../src/dominio/asistente/herramientas/gastos/index.js";
import { RegistroDeHerramientas } from "../../../../src/dominio/asistente/herramientas/registro.js";
import { HERRAMIENTAS_DE_VIAJES } from "../../../../src/dominio/asistente/herramientas/viajes.js";
import type { ContextoDeHerramienta } from "../../../../src/dominio/asistente/herramientas/tipos.js";
import { viajeDeEjemplo } from "../../../ayudas/viajeDeEjemplo.js";

const registro = new RegistroDeHerramientas([...HERRAMIENTAS_DE_VIAJES, ...HERRAMIENTAS_DE_GASTOS]);
const v = viajeDeEjemplo();
const contexto: ContextoDeHerramienta = { ahora: v.ahora, viajes: [v.tripId], vista: (id) => v.lector.vista(id), detalle: (id) => v.lector.detalle(id), operacionesDelGasto: () => [] };
const llamar = (herramienta: string, parametros: object = {}) => registro.ejecutar(herramienta, { viaje: v.tripId, ...parametros }, contexto);
const ok = <T>(r: ReturnType<typeof llamar>): T => {
  expect(r).toHaveProperty("resultado");
  return (r as { resultado: T }).resultado;
};
interface Total {
  moneda: string;
  cantidad: number;
  monto_minor: number;
  texto: string;
  porcentaje?: number;
}
const montos = (totales: Total[]): Record<string, number> => Object.fromEntries(totales.map((t) => [t.moneda, t.monto_minor]));
interface Grupo {
  nombre: string;
  cantidad: number;
  totales: Total[];
}
const agrupado = (por: string, extra: object = {}) => ok<{ por: string; etapa: string; ordenado_por?: string; total_encontrados: number; hay_mas: boolean; sin_lugar?: number; grupos: Grupo[] }>(llamar("gastos_agrupados", { por, ...extra }));
const sinCeros = (o: Record<string, number>): Record<string, number> => Object.fromEntries(Object.entries(o).filter(([, n]) => n !== 0));

describe("total_gastado sobre el viaje de ejemplo", () => {
  it("da el día a día por moneda, como la app, y aparte lo gastado en preparación", () => {
    const r = ok<{ etapa: string; cantidad: number; totales: Total[]; en_preparacion?: { cantidad: number; totales: Total[] } }>(llamar("total_gastado"));
    expect(r.etapa).toBe("viaje");
    expect(montos(r.totales)).toEqual(sinCeros(v.esperado.dia_a_dia));
    expect(r.totales[0]?.texto).toBe("R$ 544,00");
    expect(r.totales.map((t) => t.moneda)).toEqual(["BRL", "PYG"]);
    expect(montos(r.en_preparacion!.totales)).toEqual(sinCeros(v.esperado.preparacion));
    expect(r.cantidad).toBe(r.totales.reduce((s, t) => s + t.cantidad, 0));
  });

  it("con todas las etapas suma lo uno y lo otro; solo preparación, solo eso", () => {
    const ambas = ok<{ totales: Total[]; en_preparacion?: unknown }>(llamar("total_gastado", { etapa: "ambas" }));
    expect(montos(ambas.totales)).toEqual({ BRL: v.esperado.dia_a_dia["BRL"], PYG: (v.esperado.dia_a_dia["PYG"] as number) + (v.esperado.preparacion["PYG"] as number) });
    expect(ambas.en_preparacion).toBeUndefined();
    expect(montos(ok<{ totales: Total[] }>(llamar("total_gastado", { etapa: "preparacion" })).totales)).toEqual(sinCeros(v.esperado.preparacion));
  });

  it("con filtros: por categoría, por integrante y por día", () => {
    expect(montos(ok<{ totales: Total[] }>(llamar("total_gastado", { categoria: "Comida", moneda: "BRL" })).totales)).toEqual({ BRL: v.esperado.por_categoria_brl["Comida"] });
    expect(montos(ok<{ totales: Total[] }>(llamar("total_gastado", { integrante: "Mamá", moneda: "BRL" })).totales)).toEqual({ BRL: v.esperado.por_integrante_brl["mama"] });
    expect(montos(ok<{ totales: Total[] }>(llamar("total_gastado", { desde: "2027-02-16", hasta: "2027-02-16" })).totales)).toEqual(sinCeros(v.esperado.por_dia["2027-02-16"] as Record<string, number>));
  });

  it("sin gastos que cumplan, no inventa nada: cantidad cero y sin totales", () => {
    expect(ok<{ cantidad: number; totales: Total[] }>(llamar("total_gastado", { texto: "zzzzzzzz" }))).toMatchObject({ cantidad: 0, totales: [] });
  });

  it("«todos» suma los viajes de la persona, moneda por moneda", () => {
    const otro = viajeDeEjemplo();
    const ids = [v.tripId, otro.tripId];
    const ambos: ContextoDeHerramienta = { ahora: v.ahora, viajes: ids, vista: (id) => (id === v.tripId ? v.lector.vista(id) : otro.lector.vista(id)), detalle: (id) => (id === v.tripId ? v.lector.detalle(id) : otro.lector.detalle(id)), operacionesDelGasto: () => [] };
    const r = registro.ejecutar("total_gastado", { viaje: "todos" }, ambos) as { resultado: { viajes: string[]; totales: Total[] } };
    expect(r.resultado.viajes).toHaveLength(2);
    expect(montos(r.resultado.totales)).toEqual({ BRL: (v.esperado.dia_a_dia["BRL"] as number) * 2, PYG: (v.esperado.dia_a_dia["PYG"] as number) * 2 });
  });

  it("«todos» sin viajes lo dice; y «todos» no vale donde no se permite", () => {
    expect(registro.ejecutar("total_gastado", { viaje: "todos" }, { ...contexto, viajes: [] })).toEqual({ error: "La persona todavía no tiene viajes." });
    expect(registro.ejecutar("plan_del_viaje", { viaje: "todos" }, contexto)).toEqual({ error: expect.stringContaining("No hay un viaje con ese id") });
    expect(registro.ejecutar("detalle_gasto", { viaje: "todos", gasto: "x" }, contexto)).toEqual({ error: expect.stringContaining("No hay un viaje con ese id") });
  });

  it("sin viaje o con un viaje que no es de la persona, el mismo error", () => {
    const esperado = { error: expect.stringContaining("No hay un viaje con ese id") };
    expect(registro.ejecutar("total_gastado", { viaje: "ajeno" }, contexto)).toEqual(esperado);
    expect(registro.ejecutar("total_gastado", { viaje: v.tripId }, { ...contexto, viajes: [] })).toEqual(esperado);
    expect(registro.ejecutar("total_gastado", {}, contexto)).toEqual({ error: expect.stringContaining("viaje: falta") });
  });
});

describe("gastos_agrupados sobre el viaje de ejemplo", () => {
  it("por día: los días del ejemplo, en orden cronológico, con los totales de cada moneda", () => {
    const r = agrupado("dia");
    expect(r.etapa).toBe("viaje");
    const porDia = Object.fromEntries(r.grupos.map((g) => [/\d{4}-\d{2}-\d{2}/.exec(g.nombre)![0], montos(g.totales)]));
    expect(porDia).toEqual(Object.fromEntries(Object.entries(v.esperado.por_dia).map(([d, m]) => [d, sinCeros(m)])));
    const fechas = r.grupos.map((g) => /\d{4}-\d{2}-\d{2}/.exec(g.nombre)![0]);
    expect(fechas).toEqual([...fechas].sort());
    expect(r.grupos[0]?.nombre).toBe("lunes 2027-02-15");
  });

  it("por categoría (reales): lo que dice el ejemplo, de la que más pesa a la que menos", () => {
    const r = agrupado("categoria", { moneda: "BRL" });
    expect(Object.fromEntries(r.grupos.map((g) => [g.nombre, g.totales[0]?.monto_minor]))).toEqual(v.esperado.por_categoria_brl);
    const montosEnOrden = r.grupos.map((g) => g.totales[0]!.monto_minor);
    expect(montosEnOrden).toEqual([...montosEnOrden].sort((a, b) => b - a));
    expect(r.ordenado_por).toBe("BRL");
  });

  it("por integrante (reales): cuánto cargó cada uno", () => {
    const r = agrupado("integrante", { moneda: "BRL" });
    const clave: Record<string, string> = { Papá: "papa", Mamá: "mama", Nico: "nico", Lu: "lu" };
    expect(Object.fromEntries(r.grupos.map((g) => [clave[g.nombre], g.totales[0]?.monto_minor]))).toEqual(v.esperado.por_integrante_brl);
  });

  it("por método de pago: como la app, con el nombre que se le ve a la persona", () => {
    const r = agrupado("metodo_pago");
    const nombre: Record<string, string> = { EFECTIVO: "Efectivo", CREDITO: "Tarjeta de crédito", DEBITO: "Tarjeta de débito", PIX: "Pix" };
    const obtenido = Object.fromEntries(r.grupos.map((g) => [g.nombre, montos(g.totales)]));
    const esperado = Object.fromEntries(Object.entries(v.esperado.por_pago).map(([k, m]) => [nombre[k], sinCeros(m)]));
    expect(obtenido).toEqual(esperado);
  });

  it("por lugar: como la pantalla Lugares de la app (con preparación), del más visitado al menos", () => {
    const r = agrupado("lugar");
    expect(r.etapa).toBe("ambas");
    const esperado = v.esperado.lugares as Record<string, { visitas: number; PYG?: number; BRL?: number }>;
    // el ejemplo lista algunos lugares (la app verifica que estén con esas visitas y esos montos), no todos
    const obtenido = Object.fromEntries(r.grupos.map((g) => [g.nombre, { visitas: g.cantidad, ...montos(g.totales) }]));
    for (const [lugar, e] of Object.entries(esperado)) expect(obtenido[lugar], lugar).toEqual(e);
    expect(r.grupos.length).toBeGreaterThan(Object.keys(esperado).length);
    const visitas = r.grupos.map((g) => g.cantidad);
    expect(visitas).toEqual([...visitas].sort((a, b) => b - a));
    expect(r.sin_lugar).toBeGreaterThan(0);
  });

  it("los porcentajes son por moneda y suman 100", () => {
    const r = agrupado("categoria");
    for (const moneda of ["BRL", "PYG"]) {
      const suma = r.grupos.flatMap((g) => g.totales.filter((t) => t.moneda === moneda)).reduce((s, t) => s + (t.porcentaje ?? 0), 0);
      expect(Math.abs(suma - 100), moneda).toBeLessThan(0.3);
    }
  });

  it("se puede ordenar por la otra moneda, y los grupos se paginan sin perder ninguno", () => {
    const porPyg = agrupado("categoria", { ordenar_por_moneda: "pyg" });
    expect(porPyg.ordenado_por).toBe("PYG");
    const enPyg = porPyg.grupos.map((g) => g.totales.find((t) => t.moneda === "PYG")?.monto_minor ?? 0);
    expect(enPyg).toEqual([...enPyg].sort((a, b) => b - a));
    const todas = agrupado("categoria", { limite: 30 }).grupos.map((g) => g.nombre);
    const cuantas = Math.ceil(todas.length / 2);
    const paginas = Array.from({ length: cuantas }, (_, i) => agrupado("categoria", { limite: 2, pagina: i + 1 }));
    expect(paginas.flatMap((p) => p.grupos.map((g) => g.nombre))).toEqual(todas);
    expect(paginas.map((p) => p.hay_mas)).toEqual(paginas.map((_, i) => i < cuantas - 1));
  });

  it("agrupa también los filtros: solo preparación, o solo lo de una categoría", () => {
    expect(agrupado("dia", { etapa: "preparacion" }).grupos.every((g) => g.nombre.split(" ")[1]! < "2027-02-15")).toBe(true);
    expect(agrupado("integrante", { categoria: "Comida" }).grupos.reduce((s, g) => s + g.cantidad, 0)).toBe(agrupado("categoria", { categoria: "Comida", etapa: "viaje" }).grupos[0]!.cantidad);
  });

  it("el tipo de agrupación tiene que ser uno de los que hay", () => {
    expect(llamar("gastos_agrupados", { por: "color" })).toEqual({ error: expect.stringContaining("por: tiene que ser uno de dia, categoria") });
    expect(llamar("gastos_agrupados", {})).toEqual({ error: expect.stringContaining("por: falta") });
  });
});

describe("gasto_por_dia", () => {
  const dias = (extra: object = {}) => ok<{ desde: string; hasta: string; dias: { dia: string; dia_semana: string; cantidad: number; totales: Total[] }[] }>(llamar("gasto_por_dia", extra));

  it("por defecto, del primer día del viaje hasta hoy, con lo que dice el ejemplo", () => {
    const r = dias();
    expect([r.desde, r.hasta, r.dias.length]).toEqual(["2027-02-15", "2027-02-18", 4]);
    expect(Object.fromEntries(r.dias.map((d) => [d.dia, montos(d.totales)]))).toEqual(Object.fromEntries(Object.entries(v.esperado.por_dia).map(([d, m]) => [d, sinCeros(m)])));
    expect(r.dias[0]).toMatchObject({ dia_semana: "lunes" });
  });

  it("no inventa días fuera del viaje: lo pedido se recorta al primer y al último día", () => {
    const r = dias({ desde: "2027-02-05", hasta: "2027-03-31" });
    expect([r.desde, r.hasta, r.dias.length]).toEqual(["2027-02-15", "2027-02-18", 4]);
  });

  it("filtra por moneda", () => {
    const r = dias({ moneda: "BRL" });
    expect(r.dias.every((d) => d.totales.every((t) => t.moneda === "BRL"))).toBe(true);
    expect(r.dias[0]?.totales[0]?.monto_minor).toBe((v.esperado.por_dia["2027-02-15"] as Record<string, number>)["BRL"]);
  });

  it("un tramo al revés se rechaza, y una fecha que no existe también", () => {
    expect(llamar("gasto_por_dia", { desde: "2027-02-18", hasta: "2027-02-10" })).toEqual({ error: expect.stringContaining("posterior") });
    expect(llamar("gasto_por_dia", { desde: "2027-02-30" })).toEqual({ error: expect.stringContaining("no existe") });
  });
});
