import { mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { afterEach, describe, expect, it } from "vitest";
import { leerSecretoDelAsistente } from "../src/archivosDelServidor.js";
import { ErrorDeConfiguracion } from "../src/configuracion.js";

const carpetas: string[] = [];
afterEach(() => {
  for (const c of carpetas.splice(0)) rmSync(c, { recursive: true, force: true });
});
const archivo = (contenido: string): string => {
  const dir = mkdtempSync(join(tmpdir(), "cuaderno-secreto-"));
  carpetas.push(dir);
  const ruta = join(dir, "secreto");
  writeFileSync(ruta, contenido);
  return ruta;
};
const mensaje = (ruta: string): string => {
  try {
    leerSecretoDelAsistente(ruta, "la credencial");
  } catch (e) {
    expect(e).toBeInstanceOf(ErrorDeConfiguracion);
    return (e as Error).message;
  }
  return "sin error";
};

describe("leerSecretoDelAsistente", () => {
  const SECRETO = "abcdefghij0123456789_-ABCDEFGHIJ";

  it("lee el secreto y le saca el salto de línea de alrededor", () => {
    expect(leerSecretoDelAsistente(archivo(`${SECRETO}\n`), "la credencial")).toBe(SECRETO);
    expect(leerSecretoDelAsistente(archivo(`  ${SECRETO} \r\n`), "la credencial")).toBe(SECRETO);
  });

  it("no sirve vacío, corto, con espacios en el medio ni larguísimo, y el error nunca muestra el contenido", () => {
    for (const malo of ["", "   \n", "corto", `${SECRETO} ${SECRETO}`, "x".repeat(513)]) {
      const m = mensaje(archivo(malo));
      expect(m).toContain("el archivo de la credencial no sirve");
      expect(m).not.toContain("xxxxx");
      expect(m).not.toContain("corto");
      expect(m).not.toContain(SECRETO);
    }
  });

  it("acepta los extremos: 20 y 512 caracteres", () => {
    expect(leerSecretoDelAsistente(archivo("a".repeat(20)), "x")).toHaveLength(20);
    expect(leerSecretoDelAsistente(archivo("a".repeat(512)), "x")).toHaveLength(512);
    expect(mensaje(archivo("a".repeat(19)))).toContain("no sirve");
  });

  it("si el archivo no existe, dice el motivo sin inventar contenido", () => {
    expect(mensaje("/no/existe/secreto")).toBe("no se puede leer el archivo de la credencial (/no/existe/secreto): ENOENT");
  });
});
