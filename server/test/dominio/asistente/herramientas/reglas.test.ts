import { describe, expect, it } from "vitest";
import { HERRAMIENTAS_DE_GASTOS } from "../../../../src/dominio/asistente/herramientas/gastos/index.js";
import { TOPE_DE_FILAS } from "../../../../src/dominio/asistente/herramientas/gastos/paginas.js";
import { RegistroDeHerramientas } from "../../../../src/dominio/asistente/herramientas/registro.js";
import type { DetalleDelViaje, GastoVisto } from "../../../../src/dominio/asistente/vista.js";
import { detalleDe, gasto } from "../../../ayudas/detalleDeMentira.js";
import { alMediodiaDe, contexto } from "../../../ayudas/vistaDeMentira.js";

const registro = new RegistroDeHerramientas(HERRAMIENTAS_DE_GASTOS);
const PYG = { codigo: "PYG", simbolo: "₲", decimales: 0, habilitada: true, topeMinor: null, efectivoInicialMinor: null };
const BRL = { ...PYG, codigo: "BRL", simbolo: "R$", decimales: 2 };
const PLAN = { fechaInicio: "2027-02-15", fechaFin: "2027-02-28", monedas: [BRL, PYG] };

function con(detalles: DetalleDelViaje[], hoy = "2027-02-18") {
  const vistas = detalles.map((d) => d.viaje);
  const c = contexto(vistas, alMediodiaDe(hoy), vistas.map((v) => v.id), detalles);
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  return (herramienta: string, parametros: object = {}): any => {
    const r = registro.ejecutar(herramienta, { viaje: detalles.length > 1 ? "todos" : detalles[0]!.viaje.id, ...parametros }, c);
    return "resultado" in r ? r.resultado : r;
  };
}
const uno = (gastos: GastoVisto[], extra: Partial<DetalleDelViaje> = {}, viaje = {}, hoy?: string) => con([{ ...detalleDe(gastos, { ...PLAN, ...viaje }), ...extra }], hoy);
const dos = (a: GastoVisto[], b: GastoVisto[], viajeB = {}) => con([detalleDe(a, PLAN), detalleDe(b, { ...PLAN, id: "t2", nombre: "Dos", ...viajeB })]);
const idsDe = (r: { gastos: { id: string }[] }): string[] => r.gastos.map((g) => g.id);

describe("lo que se suma es solo lo que coincide entero", () => {
  const gastos = [gasto(1, { concepto: "asado", montoMinor: 500 })];

  it("total_gastado no suma parecidos y avisa que los hay", () => {
    const r = uno(gastos)("total_gastado", { texto: "asado artesanal" });
    expect([r.cantidad, r.totales]).toEqual([0, []]);
    expect(r.aviso).toContain("parecidos");
  });

  it("gastos_agrupados tampoco", () => {
    const r = uno(gastos)("gastos_agrupados", { por: "categoria", texto: "asado artesanal" });
    expect(r.grupos).toEqual([]);
    expect(r.aviso).toContain("parecidos");
  });
});

describe("con «todos» los viajes", () => {
  it("lo exacto de un viaje manda: lo parcial de otro no se presenta como exacto", () => {
    const r = dos([gasto(1, { concepto: "cerveza artesanal" })], [gasto(2, { concepto: "cerveza" })])("buscar_gastos", { texto: "cerveza artesanal" });
    expect([r.coincidencia, idsDe(r)]).toEqual(["exacta", ["g1"]]);
  });

  it("un viaje sin la moneda pedida queda afuera, no es un error; una que no tiene ninguno sí", () => {
    const llamar = dos([gasto(1, { moneda: "BRL" })], [gasto(2)], { monedas: [PYG] });
    expect(llamar("total_gastado", { moneda: "BRL" }).cantidad).toBe(1);
    expect(llamar("total_gastado", { moneda: "USD" })).toEqual({ error: expect.stringContaining("tiene BRL, PYG") });
    expect(llamar("gastos_agrupados", { por: "dia", ordenar_por_moneda: "USD" })).toEqual({ error: expect.stringContaining("No existe la moneda USD") });
  });

  it("una categoría o un integrante que solo existen en un viaje filtran ese, sin error", () => {
    const solo = { ...detalleDe([gasto(2)], { ...PLAN, id: "t2", nombre: "Dos" }), categorias: [], integrantes: [] };
    const llamar = con([detalleDe([gasto(1, { autor: "ana" })], PLAN), solo]);
    expect(llamar("total_gastado", { categoria: "Otro" }).cantidad).toBe(1);
    expect(llamar("total_gastado", { integrante: "Ana" }).cantidad).toBe(1);
  });

  it("el nombre de un lugar es el del gasto más nuevo, sea del viaje que sea", () => {
    const r = dos([gasto(2, { lugar: "bar uno" })], [gasto(1, { lugar: "Bar Uno" })])("gastos_agrupados", { por: "lugar" });
    expect(r.grupos.map((g: { nombre: string }) => g.nombre)).toEqual(["Bar Uno"]);
  });
});

describe("nombres repetidos", () => {
  const extra = { categorias: [{ id: "vieja", nombre: "Nafta", emoji: "", archivada: true }, { id: "nueva", nombre: "Nafta", emoji: "", archivada: false }] };
  const gastos = [gasto(1, { categoriaId: "vieja", montoMinor: 100 }), gasto(2, { categoriaId: "nueva", montoMinor: 1900 })];

  it("filtrar por el nombre junta todas las que se llaman así", () => {
    expect(uno(gastos, extra)("total_gastado", { categoria: "nafta" }).totales[0].monto_minor).toBe(2000);
  });

  it("agrupar las separa, como la app, y marca la archivada", () => {
    const r = uno(gastos, extra)("gastos_agrupados", { por: "categoria" });
    expect(r.grupos.map((g: { nombre: string }) => g.nombre)).toEqual(["Nafta", "Nafta (archivada)"]);
  });

  it("dos integrantes con el mismo apodo son dos grupos, y el filtro junta los dos", () => {
    const integrantes = [{ id: "a1", apodo: "Ana", emoji: "", esOrganizador: true }, { id: "a2", apodo: "ana", emoji: "", esOrganizador: false }];
    const llamar = uno([gasto(1, { autor: "a1" }), gasto(2, { autor: "a2" })], { integrantes });
    expect(llamar("gastos_agrupados", { por: "integrante" }).grupos).toHaveLength(2);
    expect(llamar("total_gastado", { integrante: "Ana" }).cantidad).toBe(2);
  });
});

describe("órdenes", () => {
  const mezcla = [gasto(1, { montoMinor: 50_000 }), gasto(2, { montoMinor: 40_000, moneda: "BRL" })];

  it("por monto no compara monedas distintas", () => {
    expect(uno(mezcla)("buscar_gastos", { orden: "monto_desc" })).toEqual({ error: expect.stringContaining("BRL y PYG") });
    expect(idsDe(uno(mezcla)("buscar_gastos", { orden: "monto_desc", moneda: "BRL" }))).toEqual(["g2"]);
  });

  it("si se pide un orden, se respeta aunque la búsqueda sea parcial", () => {
    const llamar = uno([gasto(1, { concepto: "pan" }), gasto(2, { concepto: "pan queso" })]);
    expect(idsDe(llamar("buscar_gastos", { texto: "pan queso jamón" }))).toEqual(["g2", "g1"]);
    expect(idsDe(llamar("buscar_gastos", { texto: "pan queso jamón", orden: "fecha_desc" }))).toEqual(["g1", "g2"]);
  });

  it("la papelera va de lo borrado más recientemente a lo más viejo, con quién y cuándo", () => {
    const borrado = (n: number, ms: number) => gasto(n, { eliminado: true, borrado: { marca: `${ms.toString(16).padStart(13, "0")}-0000-018f3a6e-0000-7000-8000-000000000001`, por: "beto" } });
    const r = uno([borrado(1, alMediodiaDe("2027-02-16")), borrado(2, alMediodiaDe("2027-02-17"))])("gastos_en_papelera");
    expect(idsDe(r)).toEqual(["g2", "g1"]);
    expect(r.gastos[0]).toMatchObject({ borrado_por: "Beto", borrado_el: "2027-02-17 15:00" });
  });
});

describe("el tamaño de lo que se devuelve", () => {
  const pesado = Array.from({ length: 30 }, (_, i) => gasto(i + 1, { concepto: "c".repeat(100), lugar: "l".repeat(100), nota: "n".repeat(300) }));

  it("una página que pesaría demasiado trae menos filas, y siguiendo las páginas están todas", () => {
    const llamar = uno(pesado);
    const vistas: string[] = [];
    for (let pagina = 1; pagina <= 30; pagina++) {
      const r = llamar("buscar_gastos", { limite: 30, pagina });
      expect(JSON.stringify(r.gastos).length).toBeLessThanOrEqual(TOPE_DE_FILAS + 2);
      expect(r.mostrados).toBeGreaterThan(0);
      vistas.push(...idsDe(r));
      if (!r.hay_mas) break;
    }
    expect(vistas).toHaveLength(30);
    expect(new Set(vistas).size).toBe(30);
    expect(llamar("buscar_gastos", { pagina: 99 })).toMatchObject({ mostrados: 0, hay_mas: false });
  });
});

describe("el día más caro y la serie de días", () => {
  const gastos = [gasto(1, { diaImputado: "2027-02-16", montoMinor: 100 }), gasto(2, { diaImputado: "2027-02-17", montoMinor: 900 }), gasto(3, { diaImputado: "2027-02-15", montoMinor: 900 })];
  const serie = (llamar: ReturnType<typeof uno>) => llamar("gasto_por_dia").dias.map((d: { dia: string }) => d.dia.slice(-2));

  it("agrupando por día se dice cuál fue el más caro (a igualdad, el primero), sin importar la página", () => {
    const r = uno(gastos)("gastos_agrupados", { por: "dia", limite: 1 });
    expect(r.dia_mas_caro).toEqual([expect.objectContaining({ dia: "2027-02-15", moneda: "PYG", monto_minor: 900 })]);
  });

  it("cerrado a mano, deja de sumar días ese día, y lo fechado después se dice aparte", () => {
    const llamar = uno(gastos, { cerradoAManoDesde: alMediodiaDe("2027-02-16") }, { estadoManual: "CERRADO" }, "2027-02-20");
    expect(serie(llamar)).toEqual(["15", "16"]);
    expect(llamar("gasto_por_dia").con_fecha_posterior.cantidad).toBe(1);
  });

  it("vuelto a poner en curso pasado el fin, sigue sumando días", () => {
    expect(serie(uno(gastos, {}, { fechaFin: "2027-02-16", estadoManual: "EN_CURSO" }, "2027-02-18"))).toEqual(["15", "16", "17", "18"]);
  });
});

describe("los días y la preparación, como el Resumen de la app", () => {
  // viaje del 15 al 20: uno el 16 y otro fechado el 25 (quedó después al acortar el viaje)
  const despues = [gasto(1, { diaImputado: "2027-02-16", montoMinor: 1000 }), gasto(2, { diaImputado: "2027-02-25", montoMinor: 9000 })];
  const llamar = () => uno(despues, {}, { fechaFin: "2027-02-20" }, "2027-02-28");

  it("el día más caro es un día del viaje, no uno fechado después", () => {
    expect(llamar()("gastos_agrupados", { por: "dia" }).dia_mas_caro).toEqual([expect.objectContaining({ dia: "2027-02-16", monto_minor: 1000 })]);
  });

  it("lo fechado después se dice también cuando se pide un tramo que lo incluye", () => {
    for (const tramo of [{ hasta: "2027-02-28" }, { desde: "2027-02-21" }, { desde: "2027-02-16", hasta: "2027-02-26" }]) {
      expect(llamar()("gasto_por_dia", tramo).con_fecha_posterior, JSON.stringify(tramo)).toMatchObject({ cantidad: 1 });
    }
    expect(llamar()("gasto_por_dia", { hasta: "2027-02-18" })).not.toHaveProperty("con_fecha_posterior");
  });

  it("categorias e integrantes cuentan el día a día y la preparación va aparte", () => {
    const l = uno([gasto(1, { diaImputado: "2027-02-01", montoMinor: 5000, autor: "ana" }), gasto(2, { diaImputado: "2027-02-16", montoMinor: 1000, autor: "ana" })]);
    for (const fila of [l("categorias").categorias[0], l("integrantes").integrantes[0]]) {
      expect(fila).toMatchObject({ gastos: 2, totales: [expect.objectContaining({ monto_minor: 1000 })], en_preparacion: [expect.objectContaining({ monto_minor: 5000 })] });
    }
    expect(l("integrantes").integrantes[1]).not.toHaveProperty("en_preparacion");
  });
});
