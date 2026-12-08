import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { ALFABETO_CODIGO, LARGO_CODIGO, normalizarCodigo } from "../../../src/dominio/identidad/credenciales.js";

// Los mismos vectores que lee la app (CodigoQr.kt): si el alfabeto, el largo o la normalización cambian de un lado, falla el otro.
const vectores = JSON.parse(readFileSync(new URL("../../../../conformance/codigos.json", import.meta.url), "utf8")) as {
  alfabeto: string;
  largo: number;
  normalizacion: { entrada: string; codigo: string | null }[];
};

describe("el código de invitación contra los vectores compartidos", () => {
  it("el alfabeto y el largo son los de los vectores", () => {
    expect([ALFABETO_CODIGO, LARGO_CODIGO]).toEqual([vectores.alfabeto, vectores.largo]);
  });

  it.each(vectores.normalizacion.map((v) => [JSON.stringify(v.entrada), v] as const))("normaliza %s como dicen los vectores", (_nombre, v) => {
    expect(normalizarCodigo(v.entrada)).toBe(v.codigo);
  });
});
