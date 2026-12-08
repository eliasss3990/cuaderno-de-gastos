import { describe, expect, it } from "vitest";
import { readFileSync } from "node:fs";
import type { EnlacesDeApp } from "../../src/configuracion.js";
import { paginaDe, scriptDe } from "../../src/http/rutasPublicas.js";
import { ENLACES_DE_PRUEBA, entornoApi } from "../ayudas/entornoApi.js";

// los mismos vectores que prueban normalizarCodigo del servidor y la lectura de la app
const vectores = JSON.parse(readFileSync(new URL("../../../conformance/codigos.json", import.meta.url), "utf8")) as { normalizacion: { entrada: string; codigo: string | null }[] };
const PAGINA = paginaDe(ENLACES_DE_PRUEBA);
const SCRIPT = scriptDe(ENLACES_DE_PRUEBA);

/** Corre el script de la página con un fragmento y un DOM mínimo; devuelve lo que dejó en cada elemento. */
function correrScript(fragmento: string, script = SCRIPT) {
  const elementos = {
    "con-codigo": { hidden: true, textContent: "", href: "#" },
    "sin-codigo": { hidden: true, textContent: "", href: "#" },
    abrir: { hidden: false, textContent: "", href: "#" },
    codigo: { hidden: false, textContent: "", href: "#" },
  };
  const document = { getElementById: (id: keyof typeof elementos) => elementos[id] };
  new Function("document", "location", script)(document, { hash: fragmento });
  return elementos;
}

describe("la página de invitación", () => {
  it("se sirve sin autenticación ni versión de la app, aunque se exija una mínima", async () => {
    const { app } = entornoApi({ versionMinima: "9.0.0" });
    const r = await app.inject({ method: "GET", url: "/unirse" });
    expect(r.statusCode).toBe(200);
    expect(r.headers["content-type"]).toContain("text/html");
    expect(r.payload).toContain("Abrir en la app");
  });

  it("no lleva scripts en línea (el proxy solo deja los del propio origen) y su política es estricta", async () => {
    const { app } = entornoApi();
    const r = await app.inject({ method: "GET", url: "/unirse" });
    expect(r.payload).toContain('<script src="/unirse.js"></script>');
    expect(r.payload.match(/<script(?![^>]*\bsrc=)/g)).toBeNull();
    const politica = String(r.headers["content-security-policy"]);
    expect(politica).toContain("script-src 'self'");
    expect(politica).toContain("default-src 'none'");
    expect(politica).toContain("frame-ancestors 'none'");
    expect([r.headers["x-content-type-options"], r.headers["referrer-policy"]]).toEqual(["nosniff", "no-referrer"]);
  });

  it("también se sirve con la barra final que algunos chats agregan al enlace", async () => {
    const { app } = entornoApi();
    const r = await app.inject({ method: "GET", url: "/unirse/" });
    expect([r.statusCode, r.payload]).toEqual([200, PAGINA]);
  });

  it("el script se sirve como JavaScript del propio origen", async () => {
    const { app } = entornoApi();
    const r = await app.inject({ method: "GET", url: "/unirse.js" });
    expect(r.statusCode).toBe(200);
    expect(r.headers["content-type"]).toContain("text/javascript");
    expect(r.payload).toBe(SCRIPT);
  });

  it("ofrece bajar la app desde la dirección configurada, y sin ella no ofrece nada", () => {
    expect(PAGINA).toContain('href="https://descargas.ejemplo.org/app"');
    const sinDescarga: EnlacesDeApp = { paquete: ENLACES_DE_PRUEBA.paquete, huellas: ENLACES_DE_PRUEBA.huellas, esquema: ENLACES_DE_PRUEBA.esquema };
    expect(paginaDe(sinDescarga)).not.toContain("Bajá Cuaderno de Gastos");
    expect(paginaDe(sinDescarga)).not.toContain("github");
  });

  it("escapa la dirección de descarga como HTML", () => {
    const p = paginaDe({ ...ENLACES_DE_PRUEBA, descarga: 'https://ejemplo.org/a?x=1&y="><script>alert(1)</script>' });
    expect(p).not.toContain("<script>alert(1)</script>");
    expect(p).toContain("&amp;y=&quot;&gt;&lt;script&gt;");
  });

  it("no lleva ningún dato de producción escrito en el código: todo sale de la configuración recibida", () => {
    for (const texto of [PAGINA, SCRIPT]) {
      expect(texto).not.toMatch(/eliasg|eliasss|github\.com|com\.eliasgonzalez|3B:E3/i);
    }
  });
});

describe("sin datos de la app configurados", () => {
  it("la página, el script y assetlinks no existen (404)", async () => {
    const { app } = entornoApi({ enlacesDeApp: null });
    for (const url of ["/unirse", "/unirse/", "/unirse.js", "/.well-known/assetlinks.json"]) {
      const r = await app.inject({ method: "GET", url });
      expect([url, r.statusCode]).toEqual([url, 404]);
    }
  });
});

describe("el script de la página lee el código del fragmento", () => {
  it("con un código válido arma el botón con el esquema configurado y muestra el código para escribir", () => {
    const e = correrScript("#K7M49XQ2");
    expect([e.abrir.href, e.codigo.textContent, e["con-codigo"].hidden, e["sin-codigo"].hidden]).toEqual(["cuadernoprueba://unirse#K7M49XQ2", "K7M4-9XQ2", false, true]);
  });

  it("usa el esquema que le toque a cada despliegue", () => {
    const otro = scriptDe({ ...ENLACES_DE_PRUEBA, esquema: "otraapp" });
    expect(correrScript("#K7M49XQ2", otro).abrir.href).toBe("otraapp://unirse#K7M49XQ2");
  });

  it("acepta el código en minúsculas y con guion", () => {
    const e = correrScript("#k7m4-9xq2");
    expect([e.abrir.href, e.codigo.textContent]).toEqual(["cuadernoprueba://unirse#K7M49XQ2", "K7M4-9XQ2"]);
  });

  it("ignora los espacios y separadores codificados", () => {
    expect(correrScript("#K7M4%209XQ2%20%20").abrir.href).toBe("cuadernoprueba://unirse#K7M49XQ2");
  });

  it.each([
    "",
    "#",
    "#corto",
    "#K7M49XQ29",
    "#<script>alert(1)</script>",
    "#%E0%A4%A",
    "#K7M49XQ0",
    "#K7M49XQ1",
    "#K7M4ILO9",
    "#K7M49%C3%9FX",
    "#K7M4%C4%B1XQ2",
    "#K7M4\u200B9XQ2",
  ])("sin un código válido (%j) avisa y no arma el botón", (fragmento) => {
    const e = correrScript(fragmento);
    expect([e["sin-codigo"].hidden, e["con-codigo"].hidden, e.abrir.href]).toEqual([false, true, "#"]);
  });

  it.each(vectores.normalizacion.map((v) => [JSON.stringify(v.entrada), v] as const))("con los vectores compartidos: %s", (_nombre, v) => {
    const e = correrScript("#" + encodeURIComponent(v.entrada));
    expect([e["con-codigo"].hidden, e.abrir.href]).toEqual(v.codigo === null ? [true, "#"] : [false, `cuadernoprueba://unirse#${v.codigo}`]);
  });

  it("sigue andando si faltan elementos en la página (HTML y script de versiones distintas en la caché)", () => {
    const document = { getElementById: () => null };
    expect(() => new Function("document", "location", SCRIPT)(document, { hash: "#K7M49XQ2" })).not.toThrow();
    expect(() => new Function("document", "location", SCRIPT)(document, { hash: "#nada" })).not.toThrow();
  });

  it("nunca escribe lo que llegó como HTML ni lo lleva a otro destino", () => {
    expect(SCRIPT).not.toMatch(/innerHTML|document\.write|eval\(|location\.(href|replace|assign)\s*=/);
  });
});

describe("la verificación de enlaces de Android", () => {
  it("dice qué app abre los enlaces del dominio y con qué certificado se firma, según la configuración", async () => {
    const { app } = entornoApi();
    const r = await app.inject({ method: "GET", url: "/.well-known/assetlinks.json" });
    expect(r.statusCode).toBe(200);
    expect(r.headers["content-type"]).toContain("application/json");
    expect(r.json()).toEqual([
      {
        relation: ["delegate_permission/common.handle_all_urls"],
        target: { namespace: "android_app", package_name: "ar.ejemplo.cuadernoprueba", sha256_cert_fingerprints: ENLACES_DE_PRUEBA.huellas },
      },
    ]);
  });
});
