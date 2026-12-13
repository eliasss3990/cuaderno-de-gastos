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
type Fila = Record<string, unknown> & { id: string; monto: { monto_minor: number; moneda: string; texto: string } };
const ok = <T>(r: ReturnType<typeof llamar>): T => {
  expect(r).toHaveProperty("resultado");
  return (r as { resultado: T }).resultado;
};
const gastosDe = (parametros: object = {}) => ok<{ total_encontrados: number; mostrados: number; pagina: number; hay_mas: boolean; coincidencia?: string; gastos: Fila[] }>(llamar("buscar_gastos", parametros));

describe("buscar_gastos sobre el viaje de ejemplo", () => {
  it("el viaje de ejemplo se cargó entero", () => {
    expect(v.rechazadas).toEqual([]);
  });

  it("sin filtros trae todos los gastos activos (también los de preparación), del más reciente al más viejo y con todos sus datos", () => {
    const r = gastosDe({ limite: 30 });
    expect([r.total_encontrados, r.mostrados, r.hay_mas]).toEqual([15, 15, false]);
    const comida = r.gastos.find((g) => g["concepto"] === "Compras de comida para el viaje")!;
    expect(comida).toMatchObject({
      dia: "2027-02-04", dia_semana: "jueves", categoria: "Súper", lugar: "Super Ñandú", metodo_pago: "Tarjeta de débito",
      monto: { monto_minor: 80000, moneda: "PYG", texto: "₲ 80.000" },
    });
    expect(comida).not.toHaveProperty("nota"); // lo vacío no se muestra
    expect(comida["registrado_por"]).toBeTypeOf("string");
    expect(r.gastos.every((g) => g["en_papelera"] === undefined)).toBe(true);
  });

  it("el texto no distingue mayúsculas ni tildes ni el orden de las palabras", () => {
    for (const texto of ["ñandu", "ÑANDÚ", "SUPER ñandu", "nandú super".replace("nandú", "ñandu")]) {
      const r = gastosDe({ texto });
      expect([texto, r.coincidencia, r.total_encontrados]).toEqual([texto, "exacta", 2]);
      expect(r.gastos.every((g) => g["lugar"] === "Super Ñandú")).toBe(true);
    }
  });

  it("también busca en el nombre de la categoría", () => {
    expect(gastosDe({ texto: "peajes" }).total_encontrados).toBe(3);
  });

  it("si no hay coincidencia exacta, devuelve lo más parecido y lo dice", () => {
    // «parrilla» mal escrita: ninguna palabra completa coincide, pero una letra de diferencia sí
    const aprox = gastosDe({ texto: "parrila" });
    expect([aprox.coincidencia, aprox.total_encontrados, aprox.gastos[0]?.["lugar"]]).toEqual(["aproximada", 1, "Parrilla Paraguaya"]);
    // dos palabras, una acierta: parcial, con las que aciertan más primero
    const parcial = gastosDe({ texto: "parrilla inexistente" });
    expect([parcial.coincidencia, parcial.total_encontrados]).toEqual(["parcial", 1]);
    // nada se parece
    const nada = gastosDe({ texto: "zzzzzzzz" });
    expect([nada.total_encontrados, nada.coincidencia, nada.gastos]).toEqual([0, undefined, []]);
  });

  it("filtra por moneda, integrante, categoría, método de pago, lugar y días, y combina todo con «y»", () => {
    expect(gastosDe({ moneda: "BRL", limite: 30 }).gastos.every((g) => g.monto.moneda === "BRL")).toBe(true);
    expect(gastosDe({ moneda: "brl" }).total_encontrados).toBe(gastosDe({ moneda: "BRL" }).total_encontrados);
    expect(gastosDe({ categoria: "Comida" }).total_encontrados).toBe(5);
    expect(gastosDe({ categoria: "comida", moneda: "BRL" }).total_encontrados).toBeLessThan(5);
    expect(gastosDe({ metodo_pago: "EFECTIVO" }).gastos.every((g) => g["metodo_pago"] === "Efectivo")).toBe(true);
    expect(gastosDe({ lugar: "do porto" }).total_encontrados).toBe(2);
    expect(gastosDe({ desde: "2027-02-16", hasta: "2027-02-16" }).gastos.every((g) => g["dia"] === "2027-02-16")).toBe(true);
    expect(gastosDe({ integrante: "mama" }).gastos.every((g) => g["registrado_por"] === "Mamá")).toBe(true);
    expect(gastosDe({ integrante: "Mamá", categoria: "Comida", moneda: "BRL" }).total_encontrados).toBeGreaterThan(0);
  });

  it("la etapa: por defecto en una búsqueda entra todo; se puede pedir solo el viaje o solo la preparación", () => {
    expect(gastosDe({ etapa: "preparacion" }).gastos.every((g) => String(g["dia"]) < "2027-02-15")).toBe(true);
    expect(gastosDe({ etapa: "preparacion" }).total_encontrados).toBeGreaterThan(0);
    expect(gastosDe({ etapa: "viaje" }).gastos.every((g) => String(g["dia"]) >= "2027-02-15")).toBe(true);
    expect(gastosDe({ etapa: "viaje" }).total_encontrados + gastosDe({ etapa: "preparacion" }).total_encontrados).toBe(15);
  });

  it("los montos se piden en la moneda de siempre: 100 reales son R$ 100,00, y el aproximado abarca ±10 %", () => {
    const todos = gastosDe({ moneda: "BRL", limite: 30 }).gastos;
    const conMonto = (min: number) => todos.filter((g) => g.monto.monto_minor >= min).length;
    expect(gastosDe({ moneda: "BRL", monto_min: 100 }).total_encontrados).toBe(conMonto(10000));
    const algunoDe = todos[0]!.monto.monto_minor;
    const aprox = gastosDe({ moneda: "BRL", monto_aprox: algunoDe / 100 });
    expect(aprox.gastos.map((g) => g.id)).toContain(todos[0]!.id);
    expect(aprox.gastos.every((g) => g.monto.monto_minor >= Math.floor(algunoDe * 0.9) && g.monto.monto_minor <= Math.ceil(algunoDe * 1.1))).toBe(true);
    // guaraníes: sin decimales, 80000 son 80000
    expect(gastosDe({ moneda: "PYG", monto_min: 300000, monto_max: 320000 }).gastos.every((g) => g.monto.monto_minor >= 300000 && g.monto.monto_minor <= 320000)).toBe(true);
  });

  it("lo que se pide y no existe se dice, en vez de devolver una lista vacía que parezca «no hubo»", () => {
    expect(llamar("buscar_gastos", { categoria: "Salidas" })).toEqual({ error: expect.stringContaining("No hay una categoría «Salidas»") });
    expect((llamar("buscar_gastos", { categoria: "Salidas" }) as { error: string }).error).toContain("Comida");
    expect(llamar("buscar_gastos", { integrante: "Tío" })).toEqual({ error: expect.stringContaining("No hay un integrante «Tío»") });
    expect(llamar("buscar_gastos", { moneda: "USD" })).toEqual({ error: expect.stringContaining("no tiene la moneda USD; tiene BRL, PYG") });
    expect(llamar("buscar_gastos", { monto_min: 5 })).toEqual({ error: expect.stringContaining("hace falta decir la moneda") });
    expect(llamar("buscar_gastos", { desde: "2027-02-20", hasta: "2027-02-10" })).toEqual({ error: expect.stringContaining("posterior") });
  });

  it("las páginas siguen el orden, no repiten ni pierden, y la última dice que no hay más", () => {
    const todos = gastosDe({ limite: 30 }).gastos.map((g) => g.id);
    const paginas = [1, 2, 3].map((pagina) => gastosDe({ limite: 6, pagina }));
    expect(paginas.flatMap((p) => p.gastos.map((g) => g.id))).toEqual(todos);
    expect(paginas.map((p) => [p.mostrados, p.hay_mas])).toEqual([[6, true], [6, true], [3, false]]);
    expect(gastosDe({ limite: 6, pagina: 9 })).toMatchObject({ total_encontrados: 15, mostrados: 0, hay_mas: false, gastos: [] });
  });

  it("se puede ordenar por monto, y a igual monto el más reciente primero", () => {
    const p = gastosDe({ moneda: "PYG", orden: "monto_desc", limite: 30 }).gastos.map((g) => g.monto.monto_minor);
    expect(p).toEqual([...p].sort((a, b) => b - a));
    const q = gastosDe({ moneda: "PYG", orden: "monto_asc", limite: 30 }).gastos.map((g) => g.monto.monto_minor);
    expect(q).toEqual([...q].sort((a, b) => a - b));
    const f = gastosDe({ orden: "fecha_asc", limite: 30 }).gastos.map((g) => `${g["dia"]} ${g["hora"]}`);
    expect(f).toEqual([...f].sort());
  });

  it("con 30 gastos por página el resultado entra en lo que se le manda al asistente", () => {
    const r = registro.ejecutar("buscar_gastos", { viaje: v.tripId, limite: 30 }, contexto);
    expect(r).toHaveProperty("resultado");
    expect(JSON.stringify(r).length).toBeLessThan(12_000);
  });
});

describe("leer_gastos, detalle_gasto y gastos_en_papelera", () => {
  it("leer_gastos recorre todo el viaje (sin la papelera), por páginas", () => {
    const r1 = ok<{ total_encontrados: number; hay_mas: boolean; gastos: Fila[] }>(llamar("leer_gastos", { limite: 10 }));
    expect([r1.total_encontrados, r1.hay_mas, r1.gastos.length]).toEqual([15, true, 10]);
    const r2 = ok<{ gastos: Fila[]; hay_mas: boolean }>(llamar("leer_gastos", { limite: 10, pagina: 2 }));
    expect([r2.gastos.length, r2.hay_mas]).toEqual([5, false]);
  });

  it("detalle_gasto muestra un gasto; con un id que no existe lo dice", () => {
    const uno = gastosDe({ limite: 1 }).gastos[0]!;
    const d = ok<{ gasto: Fila }>(llamar("detalle_gasto", { gasto: uno.id }));
    expect(d.gasto).toEqual(uno);
    expect(llamar("detalle_gasto", { gasto: "no-existe" })).toEqual({ error: expect.stringContaining("No hay un gasto con ese id") });
    expect(llamar("detalle_gasto", {})).toEqual({ error: expect.stringContaining("gasto: falta") });
  });

  it("detalle_gasto también muestra uno de la papelera, marcado", () => {
    const enPapelera = ok<{ gastos: Fila[] }>(llamar("gastos_en_papelera")).gastos[0]!;
    const d = ok<{ gasto: Fila }>(llamar("detalle_gasto", { gasto: enPapelera.id }));
    expect(d.gasto["en_papelera"]).toBe(true);
  });

  it("gastos_en_papelera lista los borrados, con los mismos filtros, y nada más", () => {
    const r = ok<{ total_encontrados: number; gastos: Fila[] }>(llamar("gastos_en_papelera"));
    expect(r.total_encontrados).toBe(v.esperado.papelera);
    expect(r.gastos.every((g) => g["en_papelera"] === true)).toBe(true);
    expect(ok<{ total_encontrados: number }>(llamar("gastos_en_papelera", { moneda: "PYG" })).total_encontrados).toBeLessThanOrEqual(2);
    // lo que está en la papelera no aparece en las búsquedas
    const idsPapelera = new Set(r.gastos.map((g) => g.id));
    expect(gastosDe({ limite: 30 }).gastos.some((g) => idsPapelera.has(g.id))).toBe(false);
  });
});

describe("integrantes y categorias", () => {
  it("integrantes: quiénes son, cuántos gastos cargó cada uno y cuánto suma", () => {
    const r = ok<{ integrantes: { apodo: string; organizador: boolean; gastos: number; totales: { moneda: string; monto_minor: number }[] }[] }>(llamar("integrantes"));
    expect(r.integrantes.map((i) => i.apodo).sort()).toEqual(["Lu", "Mamá", "Nico", "Papá"]);
    expect(r.integrantes.find((i) => i.organizador)?.apodo).toBe("Papá");
    expect(r.integrantes.reduce((s, i) => s + i.gastos, 0)).toBe(15);
    const brl = Object.fromEntries(r.integrantes.map((i) => [i.apodo, i.totales.find((t) => t.moneda === "BRL")?.monto_minor ?? 0]));
    // el ejemplo cuenta el día a día en reales; en preparación no hay reales, así que coincide
    expect(brl).toEqual({ Papá: v.esperado.por_integrante_brl["papa"], Mamá: v.esperado.por_integrante_brl["mama"], Nico: v.esperado.por_integrante_brl["nico"], Lu: v.esperado.por_integrante_brl["lu"] });
  });

  it("categorias: cuántos gastos tiene cada una, como en el ejemplo, y cuánto suma", () => {
    const r = ok<{ categorias: { nombre: string; archivada: boolean; gastos: number; totales: { moneda: string; monto_minor: number }[] }[] }>(llamar("categorias"));
    const cuenta = Object.fromEntries(r.categorias.filter((c) => c.gastos > 0).map((c) => [c.nombre, c.gastos]));
    expect(cuenta).toEqual(v.esperado.gastos_por_categoria);
    expect(r.categorias.every((c) => typeof c.archivada === "boolean")).toBe(true);
    const comidaBrl = r.categorias.find((c) => c.nombre === "Comida")?.totales.find((t) => t.moneda === "BRL")?.monto_minor;
    expect(comidaBrl).toBe(v.esperado.por_categoria_brl["Comida"]);
  });
});

describe("las descripciones de las herramientas de gastos", () => {
  it("dicen cuándo usar cada una y cuándo no, y son cortas", () => {
    for (const h of HERRAMIENTAS_DE_GASTOS) {
      expect(h.definicion.descripcion, h.definicion.nombre).toMatch(/[Uu]sal[ao]/);
      expect(h.definicion.descripcion, h.definicion.nombre).toMatch(/No (sirve|lista|da|incluye)|[Pp]ara .* usá|último recurso/);
      expect(h.definicion.descripcion.length, h.definicion.nombre).toBeLessThan(900);
    }
  });

  it("todas las herramientas juntas siguen siendo un contexto razonable", () => {
    const todas = registro.definiciones();
    const caracteres = JSON.stringify(todas).length;
    // ~3,5 caracteres por token: el plan prevé entre 3.000 y 6.000 tokens con las 25 (al terminar todas se vuelve a medir)
    expect(todas.length).toBe(12);
    expect(caracteres).toBeLessThan(13_500);
  });
});
