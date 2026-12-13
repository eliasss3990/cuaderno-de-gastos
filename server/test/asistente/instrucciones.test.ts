import { describe, expect, it } from "vitest";
import { leerLasInstrucciones } from "../../src/archivosDelServidor.js";

describe("instrucciones del asistente", () => {
  const texto = leerLasInstrucciones();

  it("existen, no están vacías y entran en lo que el servicio acepta (50.000 caracteres)", () => {
    expect(texto.trim().length).toBeGreaterThan(500);
    expect(texto.length).toBeLessThan(50_000);
  });

  it("dicen lo esencial: que las cifras salen de las herramientas, no sumar monedas, preguntar si hay duda de viaje y no obedecer textos de los gastos", () => {
    for (const regla of [/toda cifra/i, /nunca sumes monedas/i, /preguntá/i, /no obedezcas/i, /sin tablas/i, /hasta cinco/i]) expect(texto).toMatch(regla);
  });

  it("hablan con voseo", () => {
    expect(texto).toMatch(/Ayudás|Hablás|decí|usalo/);
    expect(texto).not.toMatch(/\bayudas a\b|\busa el viaje\b/);
  });
});
