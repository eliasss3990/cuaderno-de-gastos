import { describe, expect, it } from "vitest";
import { leerSecretoDePersona, personaDe } from "../../../src/dominio/asistente/persona.js";

const SECRETO = "A".repeat(43);

describe("secreto de persona", () => {
  it("acepta 32 bytes aleatorios en base64 de URL (43 caracteres)", () => {
    expect(leerSecretoDePersona(SECRETO)).toBe(SECRETO);
    expect(leerSecretoDePersona("abcDEF0123-_".repeat(3) + "abcdefg")).toHaveLength(43);
  });

  it.each([
    ["ausente", undefined],
    ["vacío", ""],
    ["corto", "A".repeat(42)],
    ["largo", "A".repeat(44)],
    ["con espacios", ` ${"A".repeat(41)} `],
    ["con relleno", `${"A".repeat(42)}=`],
    ["con caracteres de otra base", `${"A".repeat(42)}+`],
    ["con un byte nulo", `${"A".repeat(42)}\0`],
    ["con letras que no son ASCII", `${"A".repeat(42)}ñ`],
    ["con un salto de línea", `${"A".repeat(42)}\n`],
  ])("rechaza uno %s", (_caso, valor) => {
    expect(leerSecretoDePersona(valor)).toBeNull();
  });

  it("no acepta una lista de valores (la misma cabecera repetida)", () => {
    expect(leerSecretoDePersona([SECRETO, SECRETO])).toBeNull();
    // ni siquiera una lista de uno: la cabecera es un solo valor
    expect(leerSecretoDePersona([SECRETO])).toBeNull();
  });
});

describe("persona", () => {
  it("es el SHA-256 del secreto con una etiqueta propia, en 64 hexadecimales: nunca el secreto", () => {
    // vector fijo: si cambia, los chats existentes quedarían huérfanos
    expect(personaDe(SECRETO)).toBe("4198060cc21a2b8f4909b716cf5230e97042c2ab0c714c32992ec154116db65d");
    expect(personaDe(SECRETO)).toMatch(/^[0-9a-f]{64}$/);
    expect(personaDe(SECRETO)).not.toContain(SECRETO);
  });

  it("es la misma para el mismo secreto y distinta para otro", () => {
    expect(personaDe(SECRETO)).toBe(personaDe(SECRETO));
    expect(personaDe("B".repeat(43))).not.toBe(personaDe(SECRETO));
  });
});
