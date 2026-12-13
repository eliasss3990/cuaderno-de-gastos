import { describe, expect, it } from "vitest";
import { metrosEntre } from "../../../../src/dominio/asistente/herramientas/gastos/distancia.js";
import { HERRAMIENTAS_DE_GASTOS } from "../../../../src/dominio/asistente/herramientas/gastos/index.js";
import { HERRAMIENTAS_DE_LUGAR } from "../../../../src/dominio/asistente/herramientas/lugar/index.js";
import { HERRAMIENTAS_DE_PRESUPUESTO } from "../../../../src/dominio/asistente/herramientas/presupuesto/index.js";
import { RegistroDeHerramientas } from "../../../../src/dominio/asistente/herramientas/registro.js";
import { HERRAMIENTAS_DE_VIAJES } from "../../../../src/dominio/asistente/herramientas/viajes.js";
import type { GastoVisto } from "../../../../src/dominio/asistente/vista.js";
import { detalleDe, gasto } from "../../../ayudas/detalleDeMentira.js";
import { alMediodiaDe, contexto } from "../../../ayudas/vistaDeMentira.js";

const registro = new RegistroDeHerramientas([...HERRAMIENTAS_DE_GASTOS, ...HERRAMIENTAS_DE_LUGAR]);

function con(gastos: GastoVisto[]) {
  const d = detalleDe(gastos, { fechaInicio: "2027-02-15", fechaFin: "2027-02-28" });
  const c = contexto([d.viaje], alMediodiaDe("2027-02-18"), ["t1"], [d]);
  // eslint-disable-next-line @typescript-eslint/no-explicit-any
  return (herramienta: string, parametros: object = {}): any => {
    const r = registro.ejecutar(herramienta, { viaje: "t1", ...parametros }, c);
    return "resultado" in r ? r.resultado : r;
  };
}
const T = alMediodiaDe("2027-02-16");
const MIN = 60_000;
/** A «metros» al norte de la Plaza. */
const a = (metros: number) => ({ lat: -25.28 + metros / 111_195, lon: -57.63 });
const ids = (r: { gastos: { id: string }[] }) => r.gastos.map((g) => g.id);

describe("distancia", () => {
  it("mide en metros sobre el mapa", () => {
    expect(Math.round(metrosEntre(a(0), a(1000)))).toBe(1000);
    // Asunción a Ciudad del Este: unos 290 km en línea recta
    const km = metrosEntre({ lat: -25.2637, lon: -57.5759 }, { lat: -25.5097, lon: -54.6111 }) / 1000;
    expect(km).toBeGreaterThan(285);
    expect(km).toBeLessThan(310);
  });
});

describe("cerca de", () => {
  const gastos = [gasto(1, { ...a(0), lugar: "Plaza" }), gasto(2, { ...a(900) }), gasto(3, { ...a(1100) }), gasto(4)];

  it("por un gasto de referencia, con 1 km por defecto, y dice cuántos no tienen ubicación", () => {
    const r = con(gastos)("buscar_gastos", { cerca_del_gasto: "g1" });
    expect([ids(r), r.sin_ubicacion]).toEqual([["g1", "g2"], 1]);
  });

  it("por un punto y un radio; vale también para sumar y agrupar", () => {
    const llamar = con(gastos);
    const punto = { cerca_lat: a(0).lat, cerca_lon: a(0).lon };
    expect(llamar("total_gastado", { ...punto, radio_m: 2000 })).toMatchObject({ cantidad: 3, sin_ubicacion: 1 });
    expect(llamar("gastos_agrupados", { ...punto, radio_m: 100, por: "categoria" }).grupos[0].cantidad).toBe(1);
  });

  it("pide lo que falta en vez de ignorarlo", () => {
    const llamar = con(gastos);
    expect(llamar("buscar_gastos", { cerca_lat: 1 }).error).toContain("van juntos");
    expect(llamar("buscar_gastos", { radio_m: 500 }).error).toContain("radio_m va con");
    expect(llamar("buscar_gastos", { cerca_del_gasto: "g4" }).error).toContain("no se sabe dónde se hizo");
    expect(llamar("buscar_gastos", { cerca_del_gasto: "nada" }).error).toContain("No hay un gasto");
    expect(llamar("buscar_gastos", { cerca_del_gasto: "g1", cerca_lat: 1, cerca_lon: 1 }).error).toContain("no los dos");
  });
});

describe("zonas", () => {
  it("junta lo que está a 1 km o menos del primero, la nombra por el lugar más repetido y no pierde lo sin ubicación", () => {
    const g = [
      gasto(1, { ...a(5000) }),
      gasto(2, { ...a(800), lugar: "Plaza" }),
      gasto(3, { ...a(400), lugar: "Bar" }),
      gasto(4, { ...a(0), lugar: "plaza " }),
      gasto(5),
    ];
    const r = con(g)("gastos_agrupados", { por: "zona" });
    const grupos = Object.fromEntries(r.grupos.map((x: { nombre: string; cantidad: number }) => [x.nombre, x.cantidad]));
    expect(grupos).toEqual({ Plaza: 3, [`Zona sin nombre (${a(5000).lat.toFixed(3)}, -57.630)`]: 1, "Sin ubicación": 1 });
  });
});

describe("zonas: no se encadenan", () => {
  it("se mide contra el primer gasto de la zona, no contra el último: una caminata larga no es una sola zona", () => {
    // del más viejo (g3, en 0 m) al más nuevo (g1, en 1600 m)
    const r = con([gasto(1, { ...a(1600) }), gasto(2, { ...a(800) }), gasto(3, { ...a(0) })])("gastos_agrupados", { por: "zona" });
    expect(r.grupos.map((x: { cantidad: number }) => x.cantidad).sort()).toEqual([1, 2]);
  });
});

describe("recorrido y alrededores", () => {
  const g = [
    gasto(1, { ...a(0), cuandoOcurrio: T }),
    gasto(2, { cuandoOcurrio: T + 10 * MIN }),
    gasto(3, { ...a(500), cuandoOcurrio: T + 30 * MIN }),
    gasto(4, { cuandoOcurrio: T + 50 * MIN, eliminado: true }),
    gasto(5, { cuandoOcurrio: T + 24 * 60 * MIN, diaImputado: "2027-02-17" }),
  ];

  it("el recorrido va en orden de hora y mide desde el anterior con ubicación", () => {
    const r = con(g)("recorrido_del_dia", { dia: "2027-02-16" });
    expect([ids(r), r.dia_semana]).toEqual([["g1", "g2", "g3"], "martes"]);
    expect(r.gastos[2]).toMatchObject({ metros_desde_el_anterior: 500, minutos_desde_el_anterior: 30 });
    expect(r.gastos[1]).not.toHaveProperty("metros_desde_el_anterior");
    expect(con(g)("recorrido_del_dia", { dia: "2027-02-30" }).error).toContain("no existe");
  });

  it("alrededor de un gasto: los de antes y después, sin la papelera", () => {
    const r = con(g)("gastos_alrededor_de", { gasto: "g3", antes: 1, despues: 3 });
    expect(ids(r)).toEqual(["g2", "g3", "g5"]);
    expect(r.gastos.map((x: { minutos_de_diferencia?: number }) => x.minutos_de_diferencia)).toEqual([-20, undefined, 24 * 60 - 30]);
    expect(con(g)("gastos_alrededor_de", { gasto: "g4" }).error).toContain("No hay un gasto activo");
  });
});

describe("calidad", () => {
  it("lo que falta: categoría en «Otro», lugar, ubicación, comprobante o concepto", () => {
    const llamar = con([gasto(1, { categoriaId: "comida", lugar: "x", ...a(0), comprobantes: 1, concepto: "y" }), gasto(2, { lugar: " " })]);
    for (const falta of ["categoria", "lugar", "ubicacion", "comprobante", "concepto"]) {
      expect(ids(llamar("gastos_sin_completar", { falta })), falta).toEqual(["g2"]);
    }
  });

  it("duplicados: mismo monto y moneda hasta 5 minutos justos, de cualquiera, sin la papelera", () => {
    const r = con([
      gasto(1, { cuandoOcurrio: T, autor: "ana", ...a(0) }),
      gasto(2, { cuandoOcurrio: T + 5 * MIN, autor: "beto", ...a(300) }),
      gasto(3, { cuandoOcurrio: T + 10 * MIN + 1 }),
      gasto(4, { cuandoOcurrio: T, moneda: "BRL" }),
      gasto(5, { cuandoOcurrio: T, montoMinor: 1 }),
      gasto(6, { cuandoOcurrio: T, eliminado: true }),
    ])("posibles_duplicados");
    expect(r.pares).toEqual([expect.objectContaining({ minutos_entre_los_dos: 5, metros_entre_los_dos: 300 })]);
    expect(r.pares[0].gastos.map((x: { id: string }) => x.id)).toEqual(["g1", "g2"]);
  });

  it("con muchísimos iguales corta y avisa", () => {
    const r = con(Array.from({ length: 60 }, (_, i) => gasto(i + 1, { cuandoOcurrio: T })))("posibles_duplicados");
    expect(r.total_encontrados).toBe(500);
    expect(r.aviso).toContain("más de 500");
  });
});

describe("el tamaño de todo lo que se le publica al asistente", () => {
  it("las 25 herramientas entran en el presupuesto de contexto", () => {
    const todas = [...HERRAMIENTAS_DE_VIAJES, ...HERRAMIENTAS_DE_GASTOS, ...HERRAMIENTAS_DE_PRESUPUESTO, ...HERRAMIENTAS_DE_LUGAR];
    expect(todas).toHaveLength(25);
    expect(JSON.stringify(todas.map((h) => h.definicion)).length).toBeLessThan(22_000);
  });
});

describe("un gasto cargado otro día", () => {
  const gps = { precisionM: 10 };
  const gastos = [
    gasto(1, { ...a(0), ...gps, cuandoOcurrio: T }),
    // cargado al día siguiente, lejos, con el GPS de ese momento
    gasto(2, { ...a(300_000), ...gps, cuandoOcurrio: T + 24 * 60 * MIN, diaImputado: "2027-02-16" }),
    // también cargado después, pero con el punto elegido en el mapa: ese sí vale
    gasto(3, { ...a(200), precisionM: null, cuandoOcurrio: T + 25 * 60 * MIN, diaImputado: "2027-02-16" }),
  ];

  it("su GPS no cuenta como lugar, y el punto elegido en el mapa sí", () => {
    const llamar = con(gastos);
    expect(llamar("total_gastado", { cerca_del_gasto: "g1", radio_m: 50000 })).toMatchObject({ cantidad: 2, sin_ubicacion: 1 });
    expect(llamar("buscar_gastos", { cerca_del_gasto: "g2" }).error).toContain("cargado otro día");
    expect(llamar("gastos_agrupados", { por: "zona" }).grupos.map((x: { nombre: string }) => x.nombre)).toContain("Sin ubicación");
  });

  it("en el recorrido va al final y sin distancia; alrededor de otro no aparece", () => {
    const r = con(gastos)("recorrido_del_dia", { dia: "2027-02-16" });
    expect(ids(r)).toEqual(["g1", "g2", "g3"]);
    expect(r.gastos.slice(1).map((x: { cargado_otro_dia?: boolean }) => x.cargado_otro_dia)).toEqual([true, true]);
    expect(r.gastos[1]).not.toHaveProperty("metros_desde_el_anterior");
    expect(ids(con(gastos)("gastos_alrededor_de", { gasto: "g1" }))).toEqual(["g1"]);
    expect(con(gastos)("gastos_alrededor_de", { gasto: "g2" }).error).toContain("se cargó otro día");
  });
});

describe("detalles de la cercanía, las zonas y los duplicados", () => {
  it("«sin ubicación» cuenta solo los que coinciden con el resto de lo pedido, también en la preparación", () => {
    const g = [gasto(1, { ...a(0), concepto: "helado" }), gasto(2, { concepto: "nafta" }), gasto(3, { concepto: "helado", diaImputado: "2027-02-10" })];
    const punto = { cerca_lat: a(0).lat, cerca_lon: a(0).lon };
    expect(con(g)("total_gastado", { ...punto, texto: "helado" })).toMatchObject({ cantidad: 1, en_preparacion: { cantidad: 0, sin_ubicacion: 1 } });
  });

  it("dos zonas con el mismo nombre se distinguen por dónde están", () => {
    const r = con([gasto(1, { ...a(0), lugar: "Shell" }), gasto(2, { ...a(9000), lugar: "Shell" })])("gastos_agrupados", { por: "zona" });
    expect(new Set(r.grupos.map((x: { nombre: string }) => x.nombre)).size).toBe(2);
  });

  it("alrededor con notas larguísimas: se recortan los lejanos y el pedido queda, con vecinos de los dos lados", () => {
    const g = Array.from({ length: 21 }, (_, i) => gasto(i + 1, { cuandoOcurrio: T + i * MIN, nota: "n".repeat(1500) }));
    const r = con(g)("gastos_alrededor_de", { gasto: "g11", antes: 10, despues: 10 });
    const lista = ids(r);
    expect(lista).toContain("g11");
    expect(lista.indexOf("g11")).toBeGreaterThan(0);
    expect(lista.indexOf("g11")).toBeLessThan(lista.length - 1);
    expect(JSON.stringify(r).length).toBeLessThan(12_000);
    expect(r.aviso).toContain("más cercanos");
  });

  it("acotar por día no separa un par: basta que uno caiga en el tramo", () => {
    const g = [gasto(1, { cuandoOcurrio: T, diaImputado: "2027-02-16" }), gasto(2, { cuandoOcurrio: T + MIN, diaImputado: "2027-02-15" })];
    expect(con(g)("posibles_duplicados", { desde: "2027-02-16" }).total_encontrados).toBe(1);
    expect(con(g)("posibles_duplicados", { desde: "2027-02-17" }).total_encontrados).toBe(0);
  });
});

describe("lo que no se sabe no se entrega como si se supiera", () => {
  const gps = { precisionM: 10 };
  const tarde = { cuandoOcurrio: T + 24 * 60 * MIN, diaImputado: "2027-02-16" };
  const gastos = [gasto(1, { ...a(0), ...gps, cuandoOcurrio: T }), gasto(2, { ...a(50), ...gps, ...tarde })];

  it("un GPS que no vale no sale en ninguna lista y cuenta como ubicación faltante", () => {
    const llamar = con(gastos);
    const filas = llamar("buscar_gastos").gastos as { id: string; ubicacion?: object; cargado_otro_dia?: boolean }[];
    const g2 = filas.find((f) => f.id === "g2")!;
    expect(g2).not.toHaveProperty("ubicacion");
    expect(g2.cargado_otro_dia).toBe(true);
    expect(filas.find((f) => f.id === "g1")).toHaveProperty("ubicacion");
    expect(ids(llamar("gastos_sin_completar", { falta: "ubicacion" }))).toEqual(["g2"]);
  });

  it("alrededor de un gasto dice cuántos de ese día no tienen hora", () => {
    expect(con(gastos)("gastos_alrededor_de", { gasto: "g1" }).sin_hora).toBe(1);
  });

  it("en un par cargado otro día, los minutos son entre las cargas", () => {
    const r = con([gasto(1, { ...tarde }), gasto(2, { ...tarde, cuandoOcurrio: tarde.cuandoOcurrio + MIN })])("posibles_duplicados");
    expect(r.pares[0]).toMatchObject({ minutos_entre_las_cargas: 1 });
    expect(r.pares[0]).not.toHaveProperty("minutos_entre_los_dos");
  });

  it("el aviso de parecidos solo sale si lo parecido también está cerca", () => {
    const g = [gasto(1, { ...a(0), concepto: "nafta" }), gasto(2, { ...a(200_000), concepto: "helado de coco" })];
    const r = con(g)("total_gastado", { texto: "helado artesanal", cerca_lat: a(0).lat, cerca_lon: a(0).lon });
    expect(r.cantidad).toBe(0);
    expect(r).not.toHaveProperty("aviso");
  });
});
