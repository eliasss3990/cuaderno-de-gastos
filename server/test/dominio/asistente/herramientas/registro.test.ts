import { describe, expect, it } from "vitest";
import { MAX_HERRAMIENTAS, MAX_RESULTADO, RegistroDeHerramientas } from "../../../../src/dominio/asistente/herramientas/registro.js";
import type { HerramientaDelAsistente } from "../../../../src/dominio/asistente/herramientas/tipos.js";
import { contexto, vista } from "../../../ayudas/vistaDeMentira.js";

const CTX = contexto([vista()], 0);
const herramienta = (nombre: string, ejecutar: HerramientaDelAsistente["ejecutar"] = () => ({ resultado: { ok: true } }), parametros: Record<string, unknown> = { type: "object", properties: { n: { type: "integer" } }, required: ["n"], additionalProperties: false }): HerramientaDelAsistente => ({
  definicion: { nombre, descripcion: `Hace ${nombre}`, parametros },
  ejecutar,
});

describe("RegistroDeHerramientas: armado", () => {
  it("publica las definiciones en el orden registrado y dice los nombres", () => {
    const r = new RegistroDeHerramientas([herramienta("b_dos"), herramienta("a_uno")]);
    expect(r.definiciones().map((d) => d.nombre)).toEqual(["b_dos", "a_uno"]);
    expect(r.nombres()).toEqual(["b_dos", "a_uno"]);
  });

  it.each([
    ["un nombre con mayúsculas", [herramienta("MiHerramienta")]],
    ["un nombre con espacios", [herramienta("dos palabras")]],
    ["un nombre que empieza con número", [herramienta("1uno")]],
    ["un nombre de más de 54 caracteres", [herramienta("a".repeat(55))]],
    ["un nombre repetido", [herramienta("a"), herramienta("a")]],
    ["una descripción vacía", [{ ...herramienta("a"), definicion: { nombre: "a", descripcion: "  ", parametros: { type: "object" } } }]],
    ["parámetros que no son un objeto", [herramienta("a", undefined, { type: "string" })]],
    ["más herramientas de las que acepta el servicio", Array.from({ length: MAX_HERRAMIENTAS + 1 }, (_, i) => herramienta(`h${i}`))],
  ])("no se arma con %s", (_caso, herramientas) => {
    expect(() => new RegistroDeHerramientas(herramientas)).toThrow(RangeError);
  });

  it("acepta justo el máximo y un nombre de 54 caracteres", () => {
    expect(new RegistroDeHerramientas(Array.from({ length: MAX_HERRAMIENTAS }, (_, i) => herramienta(`h${i}`))).nombres()).toHaveLength(MAX_HERRAMIENTAS);
    expect(() => new RegistroDeHerramientas([herramienta("a".repeat(54))])).not.toThrow();
  });
});

describe("RegistroDeHerramientas: ejecutar", () => {
  it("ejecuta la herramienta con sus parámetros y devuelve lo que responde", () => {
    const r = new RegistroDeHerramientas([herramienta("suma", (p) => ({ resultado: { doble: (p["n"] as number) * 2 } }))]);
    expect(r.ejecutar("suma", { n: 4 }, CTX)).toEqual({ resultado: { doble: 8 } });
  });

  it("una herramienta que no existe dice cuáles hay, sin repetir un nombre larguísimo", () => {
    const r = new RegistroDeHerramientas([herramienta("a_uno"), herramienta("b_dos")]);
    const e = r.ejecutar("x".repeat(500), {}, CTX);
    expect(e).toEqual({ error: `No existe la herramienta ${"x".repeat(60)}. Las que hay son: a_uno, b_dos.` });
  });

  it("parámetros inválidos son un error para el asistente, y la función ni se llama", () => {
    let llamadas = 0;
    const r = new RegistroDeHerramientas([herramienta("suma", () => (llamadas++, { resultado: 1 }))]);
    expect(r.ejecutar("suma", {}, CTX)).toEqual({ error: "Parámetros inválidos: n: falta." });
    expect(r.ejecutar("suma", { n: "4" }, CTX)).toEqual({ error: "Parámetros inválidos: n: tiene que ser un número." });
    expect(r.ejecutar("suma", { n: 1, otro: 2 }, CTX)).toEqual({ error: "Parámetros inválidos: otro: no existe ese parámetro." });
    expect(llamadas).toBe(0);
  });

  it("sin parámetros se toma como un objeto vacío", () => {
    const r = new RegistroDeHerramientas([herramienta("sin", () => ({ resultado: 1 }), { type: "object", properties: {} })]);
    expect(r.ejecutar("sin", undefined, CTX)).toEqual({ resultado: 1 });
    expect(r.ejecutar("sin", null, CTX)).toEqual({ resultado: 1 });
  });

  it("si falta el viaje, la pista dice cómo seguir", () => {
    const r = new RegistroDeHerramientas([herramienta("con_viaje", undefined, { type: "object", properties: { viaje: { type: "string" } }, required: ["viaje"] })]);
    const e = r.ejecutar("con_viaje", {}, CTX);
    expect(e).toEqual({ error: expect.stringContaining("viaje: falta.") });
    expect((e as { error: string }).error).toContain("usá listar_viajes");
  });

  it("una herramienta que falla no deja pasar el motivo: el asistente recibe un mensaje neutro", () => {
    const r = new RegistroDeHerramientas([herramienta("rota", () => { throw new Error("SQLITE_CORRUPT: /datos/cuaderno.db"); })]);
    const e = r.ejecutar("rota", { n: 1 }, CTX);
    expect(e).toEqual({ error: "No pude consultar eso ahora." });
  });

  it("un resultado más grande que el tope no se recorta en silencio: se pide pedir menos", () => {
    const r = new RegistroDeHerramientas([herramienta("grande", () => ({ resultado: "x".repeat(MAX_RESULTADO) }))]);
    expect(r.ejecutar("grande", { n: 1 }, CTX)).toEqual({ error: expect.stringContaining("demasiado grande") });
    // el texto serializado lleva dos comillas: con MAX_RESULTADO - 2 caracteres mide justo el tope, y con uno más ya no entra
    const justo = new RegistroDeHerramientas([herramienta("justo", () => ({ resultado: "x".repeat(MAX_RESULTADO - 2) }))]);
    expect(justo.ejecutar("justo", { n: 1 }, CTX)).toHaveProperty("resultado");
    const unoMas = new RegistroDeHerramientas([herramienta("uno_mas", () => ({ resultado: "x".repeat(MAX_RESULTADO - 1) }))]);
    expect(unoMas.ejecutar("uno_mas", { n: 1 }, CTX)).toEqual({ error: expect.stringContaining("demasiado grande") });
  });

  it("un error de la herramienta pasa tal cual", () => {
    const r = new RegistroDeHerramientas([herramienta("e", () => ({ error: "no hay datos" }))]);
    expect(r.ejecutar("e", { n: 1 }, CTX)).toEqual({ error: "no hay datos" });
  });
});
