import { describe, expect, it } from "vitest";
import { validarEsquema } from "../../../../src/dominio/asistente/herramientas/esquema.js";

const ESQUEMA = {
  type: "object",
  required: ["viaje"],
  additionalProperties: false,
  properties: {
    viaje: { type: "string", minLength: 1, maxLength: 5 },
    dia: { type: "string", pattern: "^\\d{4}-\\d{2}-\\d{2}$" },
    limite: { type: "integer", minimum: 1, maximum: 40 },
    monto: { type: "number", minimum: 0 },
    orden: { type: "string", enum: ["fecha_desc", "monto_desc"] },
    con_ubicacion: { type: "boolean" },
    cerca: { type: "object", required: ["lat"], properties: { lat: { type: "number", minimum: -90, maximum: 90 } } },
    ids: { type: "array", maxItems: 2, items: { type: "string" } },
  },
};
const ok = (v: unknown) => validarEsquema(ESQUEMA, v);

describe("validarEsquema", () => {
  it("acepta lo que cumple y los opcionales ausentes", () => {
    expect(ok({ viaje: "a" })).toBeNull();
    expect(ok({ viaje: "abcde", dia: "2027-02-18", limite: 40, monto: 0, orden: "monto_desc", con_ubicacion: false, cerca: { lat: 90 }, ids: ["a", "b"] })).toBeNull();
  });

  it.each<[string, unknown, string]>([
    ["algo que no es un objeto", "x", "parámetros: tiene que ser un objeto"],
    ["una lista", [], "parámetros: tiene que ser un objeto"],
    ["null", null, "parámetros: tiene que ser un objeto"],
    ["sin lo obligatorio", {}, "viaje: falta"],
    ["un campo de más", { viaje: "a", extra: 1 }, "extra: no existe ese parámetro"],
    ["un texto que no es un texto", { viaje: 5 }, "viaje: tiene que ser un texto"],
    ["un texto vacío", { viaje: "" }, "viaje: es demasiado corto"],
    ["un texto larguísimo", { viaje: "abcdef" }, "viaje: es demasiado largo"],
    ["un formato roto", { viaje: "a", dia: "18/02/2027" }, "dia: no tiene el formato esperado"],
    ["un entero con decimales", { viaje: "a", limite: 1.5 }, "limite: tiene que ser un número entero"],
    ["un entero como texto", { viaje: "a", limite: "5" }, "limite: tiene que ser un número"],
    ["un número por debajo del mínimo", { viaje: "a", limite: 0 }, "limite: tiene que ser al menos 1"],
    ["un número por encima del máximo", { viaje: "a", limite: 41 }, "limite: tiene que ser como mucho 40"],
    ["un número infinito", { viaje: "a", monto: Number.POSITIVE_INFINITY }, "monto: tiene que ser un número"],
    ["un valor fuera de la lista", { viaje: "a", orden: "al_azar" }, "orden: tiene que ser uno de fecha_desc, monto_desc"],
    ["un booleano como texto", { viaje: "a", con_ubicacion: "si" }, "con_ubicacion: tiene que ser verdadero o falso"],
    ["un objeto anidado sin lo obligatorio", { viaje: "a", cerca: {} }, "cerca.lat: falta"],
    ["un campo anidado fuera de rango", { viaje: "a", cerca: { lat: 91 } }, "cerca.lat: tiene que ser como mucho 90"],
    ["una lista con demasiados elementos", { viaje: "a", ids: ["a", "b", "c"] }, "ids: tiene demasiados elementos"],
    ["una lista con un elemento malo", { viaje: "a", ids: ["a", 5] }, "ids[1]: tiene que ser un texto"],
    ["una lista que no es una lista", { viaje: "a", ids: "a" }, "ids: tiene que ser una lista"],
  ])("rechaza %s", (_caso, valor, mensaje) => {
    expect(ok(valor)).toBe(mensaje);
  });

  it("un campo sin definir se acepta si el esquema no prohíbe los de más", () => {
    expect(validarEsquema({ type: "object", properties: {} }, { cualquiera: 1 })).toBeNull();
  });

  it("los nombres del prototipo no cuentan como parámetros conocidos ni como presentes", () => {
    for (const clave of ["constructor", "toString", "hasOwnProperty", "valueOf", "__proto__"]) {
      // JSON.parse crea la propiedad propia, como llegaría de un pedido
      expect(ok(JSON.parse(`{"viaje":"a","${clave}":1}`)), clave).toBe(`${clave}: no existe ese parámetro`);
    }
    // un obligatorio llamado como algo del prototipo no se da por presente
    const raro = { type: "object", required: ["toString"], properties: { toString: { type: "string" } } };
    expect(validarEsquema(raro, {})).toBe("toString: falta");
    expect(validarEsquema(raro, { toString: "x" })).toBeNull();
  });

  it("el mensaje nunca repite el valor que llegó", () => {
    expect(ok({ viaje: "a", dia: "secreto-raro" })).not.toContain("secreto-raro");
    expect(ok({ viaje: "a", orden: "secreto-raro" })).not.toContain("secreto-raro");
  });
});
