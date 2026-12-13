import { describe, expect, it } from "vitest";
import { RegistroDeHerramientas } from "../../../../src/dominio/asistente/herramientas/registro.js";
import { HERRAMIENTAS_DE_VIAJES } from "../../../../src/dominio/asistente/herramientas/viajes.js";
import { alMediodiaDe, contexto, vista } from "../../../ayudas/vistaDeMentira.js";

const registro = new RegistroDeHerramientas(HERRAMIENTAS_DE_VIAJES);
const listar = (vistas: Parameters<typeof contexto>[0], ahora: number, suyos?: readonly string[]) => registro.ejecutar("listar_viajes", {}, contexto(vistas, ahora, suyos));
const plan = (parametros: unknown, vistas = [vista()], ahora = alMediodiaDe("2027-02-18"), suyos?: readonly string[]) => registro.ejecutar("plan_del_viaje", parametros, contexto(vistas, ahora, suyos));
const filas = (r: ReturnType<typeof listar>) => (r as { resultado: { viajes: Record<string, unknown>[] } }).resultado.viajes;

describe("listar_viajes", () => {
  const brasil = vista({ id: "brasil", nombre: "Brasil 2027", fechaInicio: "2027-02-15", fechaFin: "2027-02-28" });
  const bariloche = vista({ id: "bariloche", nombre: "Bariloche 2026", fechaInicio: "2026-07-10", fechaFin: "2026-07-20", cantidadDeGastos: 9, integrantes: 2 });
  const futuro = vista({ id: "futuro", nombre: "Europa 2028", fechaInicio: "2028-06-01", fechaFin: "2028-06-20" });

  it("sin viajes lo dice, no devuelve una lista vacía muda", () => {
    expect(listar([], 0)).toEqual({ resultado: { total_encontrados: 0, mostrados: 0, pagina: 1, hay_mas: false, viajes: [], aviso: "La persona todavía no tiene viajes." } });
  });

  it("lista cada viaje con lo que hace falta para elegirlo, el más reciente primero", () => {
    const f = filas(listar([bariloche, brasil], alMediodiaDe("2027-02-18")));
    expect(f.map((x) => x["id"])).toEqual(["brasil", "bariloche"]);
    expect(f[0]).toEqual({
      id: "brasil", nombre: "Brasil 2027", estado: "en_curso", en_curso: true, ultimo: true, fecha_inicio: "2027-02-15", fecha_fin: "2027-02-28",
      monedas: ["BRL", "PYG"], cantidad_de_gastos: 42,
    });
    expect(f[1]).toMatchObject({ id: "bariloche", estado: "cerrado", en_curso: false, ultimo: false, cantidad_de_gastos: 9 });
  });

  it("un viaje armado de antemano no es «el último»: lo es el más reciente que ya empezó", () => {
    const f = filas(listar([futuro, bariloche, brasil], alMediodiaDe("2027-03-10")));
    expect(f.map((x) => [x["id"], x["estado"], x["ultimo"]])).toEqual([
      ["futuro", "planificado", false],
      ["brasil", "cerrado", true],
      ["bariloche", "cerrado", false],
    ]);
  });

  it("si no hay ninguno que haya empezado, ninguno es el último", () => {
    expect(filas(listar([futuro], alMediodiaDe("2027-03-10")))[0]).toMatchObject({ estado: "planificado", ultimo: false, en_curso: false });
  });

  it("varios en curso se marcan todos, y el estado manual manda sobre las fechas", () => {
    const manual = vista({ id: "manual", nombre: "Manual", fechaInicio: "2027-01-01", fechaFin: "2027-01-05", estadoManual: "EN_CURSO" });
    const f = filas(listar([brasil, manual], alMediodiaDe("2027-02-18")));
    expect(f.filter((x) => x["en_curso"]).map((x) => x["id"]).sort()).toEqual(["brasil", "manual"]);
  });

  it("los viajes sin fecha van al final, ordenados por nombre", () => {
    const sinFecha = vista({ id: "z", nombre: "Zeta", fechaInicio: null, fechaFin: null });
    const otro = vista({ id: "a", nombre: "Alfa", fechaInicio: null, fechaFin: null });
    expect(filas(listar([sinFecha, brasil, otro], alMediodiaDe("2027-02-18"))).map((x) => x["id"])).toEqual(["brasil", "a", "z"]);
  });

  it("solo muestra las monedas habilitadas", () => {
    const v = vista({ monedas: [{ codigo: "USD", simbolo: "$", decimales: 2, habilitada: false, topeMinor: null, efectivoInicialMinor: null }, { codigo: "PYG", simbolo: "₲", decimales: 0, habilitada: true, topeMinor: null, efectivoInicialMinor: null }] });
    expect(filas(listar([v], alMediodiaDe("2027-02-18")))[0]?.["monedas"]).toEqual(["PYG"]);
  });

  it("solo ve los viajes de la persona: uno que no es suyo no aparece aunque exista", () => {
    expect(filas(listar([brasil, bariloche], alMediodiaDe("2027-02-18"), ["bariloche"])).map((x) => x["id"])).toEqual(["bariloche"]);
  });

  it("un viaje que ya no existe se saltea", () => {
    expect(filas(listar([brasil], alMediodiaDe("2027-02-18"), ["brasil", "borrado"])).map((x) => x["id"])).toEqual(["brasil"]);
  });

  it("no acepta parámetros que no existen", () => {
    expect(registro.ejecutar("listar_viajes", { viaje: "x" }, contexto([brasil], 0))).toEqual({ error: "Parámetros inválidos: viaje: no existe ese parámetro." });
  });

  describe("cuando hay muchos viajes, se pagina y nunca se recorta en silencio", () => {
    // 60 viajes, del más nuevo (2030) al más viejo
    const muchos = Array.from({ length: 60 }, (_, i) => vista({ id: `v${String(i).padStart(2, "0")}`, nombre: `Viaje ${i}`, fechaInicio: `${2030 - Math.floor(i / 12)}-${String(12 - (i % 12)).padStart(2, "0")}-01`, fechaFin: null }));
    const pagina = (parametros: object) => (registro.ejecutar("listar_viajes", parametros, contexto(muchos, alMediodiaDe("2031-06-01"))) as { resultado: { total_encontrados: number; mostrados: number; pagina: number; hay_mas: boolean; viajes: { id: string; ultimo: boolean }[] } }).resultado;

    it("la primera página trae los 20 más recientes y dice cuántos hay en total", () => {
      const p = pagina({});
      expect([p.total_encontrados, p.mostrados, p.pagina, p.hay_mas, p.viajes.length]).toEqual([60, 20, 1, true, 20]);
      expect(p.viajes[0]?.id).toBe("v00");
    });

    it("las páginas siguientes siguen el orden y la última dice que no hay más", () => {
      expect(pagina({ pagina: 2 }).viajes[0]?.id).toBe("v20");
      const ultima = pagina({ pagina: 3 });
      expect([ultima.mostrados, ultima.hay_mas, ultima.viajes[0]?.id]).toEqual([20, false, "v40"]);
    });

    it("el límite se puede cambiar, y todas las páginas juntas son todos los viajes, sin repetir ni perder", () => {
      const ids = [1, 2, 3, 4, 5, 6].flatMap((n) => pagina({ limite: 10, pagina: n }).viajes.map((v) => v.id));
      expect(ids).toEqual(muchos.map((v) => v.id));
    });

    it("«el último» se marca bien aunque no esté en la página que se pide", () => {
      // al 2031-06 todos ya empezaron: el más reciente es v00
      expect(pagina({}).viajes[0]?.ultimo).toBe(true);
      expect(pagina({ pagina: 3 }).viajes.some((v) => v.ultimo)).toBe(false);
    });

    it("una página que no existe da la lista vacía con el total", () => {
      expect(pagina({ pagina: 9 })).toMatchObject({ total_encontrados: 60, mostrados: 0, hay_mas: false, viajes: [] });
    });

    it("los límites tienen tope", () => {
      for (const malo of [{ limite: 0 }, { limite: 41 }, { pagina: 0 }, { limite: 1.5 }, { pagina: "2" }]) {
        expect(registro.ejecutar("listar_viajes", malo, contexto(muchos, 0)), JSON.stringify(malo)).toEqual({ error: expect.stringContaining("Parámetros inválidos") });
      }
    });

    it("con el máximo de 40 por página, y con ids y nombres de verdad, el resultado entra en lo que se le manda al asistente", () => {
      const largos = muchos.map((v, i) => ({ ...v, id: `0190f3a6-1000-7000-8000-${String(i).padStart(12, "0")}`, nombre: `Vacaciones largas con la familia en el sur ${i}` }));
      const r = registro.ejecutar("listar_viajes", { limite: 40 }, contexto(largos, alMediodiaDe("2031-06-01")));
      expect(r).toHaveProperty("resultado");
    });
  });
});

describe("plan_del_viaje", () => {
  const resultado = (r: ReturnType<typeof plan>) => (r as { resultado: Record<string, unknown> }).resultado;

  it("en pleno viaje: estado, días, topes y efectivo inicial ya formateados", () => {
    expect(resultado(plan({ viaje: "t1" }))).toEqual({
      viaje: { id: "t1", nombre: "Brasil 2027" },
      estado: "en_curso",
      estado_manual: null,
      hoy: "2027-02-18",
      fecha_inicio: "2027-02-15",
      fecha_fin: "2027-02-28",
      zona_horaria: "America/Asuncion",
      objetivos: null,
      dias_totales: 14,
      dias_transcurridos: 4,
      dias_restantes: 10,
      faltan_para_empezar: null,
      monedas: [
        { codigo: "BRL", habilitada: true, tope: { monto_minor: 560_000, moneda: "BRL", texto: "R$ 5.600,00" }, efectivo_inicial: null },
        { codigo: "PYG", habilitada: true, tope: { monto_minor: 10_000_000, moneda: "PYG", texto: "₲ 10.000.000" }, efectivo_inicial: { monto_minor: 2_000_000, moneda: "PYG", texto: "₲ 2.000.000" } },
      ],
      integrantes: 3,
    });
  });

  it("«hoy» es el de la zona del viaje, no el de UTC", () => {
    // a las 02:00 UTC del 19 todavía es el 18 a la noche en Asunción
    expect(resultado(plan({ viaje: "t1" }, [vista()], Date.parse("2027-02-19T02:00:00Z")))["hoy"]).toBe("2027-02-18");
  });

  it("antes de empezar: planificado y cuántos días faltan (del 10 al 15 son 5)", () => {
    const r = resultado(plan({ viaje: "t1" }, [vista()], alMediodiaDe("2027-02-10")));
    expect(r).toMatchObject({ estado: "planificado", dias_transcurridos: 0, dias_restantes: 14, faltan_para_empezar: 5 });
  });

  it("el primer día ya cuenta como el día 1, y el último como el 14", () => {
    expect(resultado(plan({ viaje: "t1" }, [vista()], alMediodiaDe("2027-02-15")))).toMatchObject({ dias_transcurridos: 1, dias_restantes: 13, faltan_para_empezar: null });
    expect(resultado(plan({ viaje: "t1" }, [vista()], alMediodiaDe("2027-02-28")))).toMatchObject({ estado: "en_curso", dias_transcurridos: 14, dias_restantes: 0 });
  });

  it("pasado el fin: cerrado y los días no se pasan del total", () => {
    expect(resultado(plan({ viaje: "t1" }, [vista()], alMediodiaDe("2027-03-05")))).toMatchObject({ estado: "cerrado", dias_transcurridos: 14, dias_restantes: 0 });
  });

  it("sin fecha de fin no hay total ni restantes, pero sí cuántos días lleva", () => {
    const v = vista({ fechaFin: null });
    expect(resultado(plan({ viaje: "t1" }, [v]))).toMatchObject({ dias_totales: null, dias_transcurridos: 4, dias_restantes: null });
  });

  it("sin fechas no hay ningún conteo", () => {
    expect(resultado(plan({ viaje: "t1" }, [vista({ fechaInicio: null, fechaFin: null })]))).toMatchObject({ estado: "planificado", dias_totales: null, dias_transcurridos: null, dias_restantes: null, faltan_para_empezar: null });
  });

  it("un fin anterior al inicio no inventa un total", () => {
    expect(resultado(plan({ viaje: "t1" }, [vista({ fechaInicio: "2027-02-20", fechaFin: "2027-02-10" })]))["dias_totales"]).toBeNull();
  });

  it("el estado manual se informa y manda sobre las fechas", () => {
    expect(resultado(plan({ viaje: "t1" }, [vista({ estadoManual: "CERRADO" })]))).toMatchObject({ estado: "cerrado", estado_manual: "cerrado" });
  });

  it("sin tope ni efectivo inicial, esos campos son null", () => {
    const v = vista({ monedas: [{ codigo: "PYG", simbolo: "₲", decimales: 0, habilitada: false, topeMinor: null, efectivoInicialMinor: null }], objetivos: "Conocer las cataratas" });
    expect(resultado(plan({ viaje: "t1" }, [v]))).toMatchObject({ objetivos: "Conocer las cataratas", monedas: [{ codigo: "PYG", habilitada: false, tope: null, efectivo_inicial: null }] });
  });

  it("sin viaje, con un viaje que no existe o con uno de otra persona: el mismo error, sin revelar cuál", () => {
    const otra = vista({ id: "ajeno", nombre: "Viaje ajeno" });
    const esperado = { error: "No hay un viaje con ese id entre los de esta persona. Usá listar_viajes para ver los que tiene." };
    expect(plan({ viaje: "no-existe" })).toEqual(esperado);
    expect(plan({ viaje: "ajeno" }, [vista(), otra], alMediodiaDe("2027-02-18"), ["t1"])).toEqual(esperado);
    expect(plan({ viaje: "t1" }, [vista()], alMediodiaDe("2027-02-18"), [])).toEqual(esperado);
    expect(plan({})).toEqual({ error: expect.stringContaining("viaje: falta") });
  });

  it("un viaje que figura como suyo pero ya no existe da el mismo error que cualquier otro", () => {
    const esperado = { error: "No hay un viaje con ese id entre los de esta persona. Usá listar_viajes para ver los que tiene." };
    expect(plan({ viaje: "borrado" }, [vista()], alMediodiaDe("2027-02-18"), ["t1", "borrado"])).toEqual(esperado);
  });

  it("un parámetro raro no pasa", () => {
    expect(plan({ viaje: 5 })).toEqual({ error: expect.stringContaining("viaje: tiene que ser un texto") });
    expect(plan({ viaje: "t1", de_mas: 1 })).toEqual({ error: expect.stringContaining("de_mas: no existe") });
  });
});

describe("las descripciones", () => {
  it("dicen cuándo usar cada herramienta y cuándo no, y son cortas", () => {
    for (const h of HERRAMIENTAS_DE_VIAJES) {
      expect(h.definicion.descripcion, h.definicion.nombre).toMatch(/Usala/);
      expect(h.definicion.descripcion, h.definicion.nombre).toMatch(/No (da|sirve)/);
      expect(h.definicion.descripcion.length).toBeLessThan(600);
    }
  });
});
