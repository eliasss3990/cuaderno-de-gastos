import { readFileSync } from "node:fs";
import { describe, expect, it } from "vitest";
import { HERRAMIENTAS_DE_GASTOS } from "../../src/dominio/asistente/herramientas/gastos/index.js";
import { HERRAMIENTAS_DE_LUGAR } from "../../src/dominio/asistente/herramientas/lugar/index.js";
import { HERRAMIENTAS_DE_PRESUPUESTO } from "../../src/dominio/asistente/herramientas/presupuesto/index.js";
import { HERRAMIENTAS_DE_VIAJES } from "../../src/dominio/asistente/herramientas/viajes.js";

describe("lista compartida de herramientas", () => {
  it("es la misma que conoce la app", () => {
    const vector = JSON.parse(readFileSync(new URL("../../../conformance/asistente-herramientas.json", import.meta.url), "utf8")) as { herramientas: string[] };
    const publicadas = [...HERRAMIENTAS_DE_VIAJES, ...HERRAMIENTAS_DE_GASTOS, ...HERRAMIENTAS_DE_PRESUPUESTO, ...HERRAMIENTAS_DE_LUGAR].map((h) => h.definicion.nombre);
    expect([...publicadas].sort()).toEqual([...vector.herramientas].sort());
  });
});
