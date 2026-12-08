import { readdirSync, readFileSync } from "node:fs";
import { join } from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";

/** Todos los .ts de una carpeta, con su texto. */
function fuentes(dir: string): { ruta: string; texto: string }[] {
  return readdirSync(dir, { withFileTypes: true }).flatMap((e) => {
    const ruta = join(dir, e.name);
    return e.isDirectory() ? fuentes(ruta) : e.name.endsWith(".ts") ? [{ ruta, texto: readFileSync(ruta, "utf8") }] : [];
  });
}

describe("el código del servidor no lleva datos de un despliegue escritos a mano", () => {
  it("ni el dominio, ni el usuario de GitHub, ni el paquete o la huella de la app (salen de la configuración)", () => {
    const prohibidos = [/eliasg\.uk/i, /eliasss\d*/i, /github\.com\//i, /com\.eliasgonzalez/i, /\b3B:E3:/i];
    const encontrados = fuentes(fileURLToPath(new URL("../src", import.meta.url))).flatMap(({ ruta, texto }) =>
      prohibidos.filter((p) => p.test(texto)).map((p) => `${ruta}: ${String(p)}`),
    );
    expect(encontrados).toEqual([]);
  });
});
