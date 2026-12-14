import { readdirSync, readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { formatear, PREFIJOS } from "../../../src/dominio/base/dinero.js";

const vectores = JSON.parse(readFileSync(new URL("../../../../conformance/monedas.json", import.meta.url), "utf8")) as { prefijos: Record<string, string> };

describe("el prefijo de cada moneda", () => {
  it("la tabla es la compartida con la app", () => {
    expect(PREFIJOS).toEqual(vectores.prefijos);
  });

  it("manda la tabla sobre lo guardado, que queda de respaldo", () => {
    expect(formatear(500, { codigo: "BRL", decimales: 2, simbolo: "X" })).toBe(`${vectores.prefijos.BRL} 5,00`);
    expect(formatear(500, { codigo: "USD", decimales: 2, simbolo: "US$" })).toBe("US$ 5,00");
  });

  it("ninguna otra fuente escribe un prefijo a mano", () => {
    const raiz = new URL("../../../src/", import.meta.url);
    const sueltos = readdirSync(raiz, { recursive: true, encoding: "utf8" })
      .filter((f) => f.endsWith(".ts") && !f.endsWith("base/dinero.ts"))
      .filter((f) => Object.values(vectores.prefijos).some((p) => [`"${p}"`, `'${p}'`].some((l) => readFileSync(new URL(f, raiz), "utf8").includes(l))));
    expect(sueltos).toEqual([]);
  });
});
