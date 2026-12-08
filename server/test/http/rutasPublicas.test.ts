import { describe, expect, it } from "vitest";
import { normalizarCodigo } from "../../src/dominio/identidad/credenciales.js";
import { CONTENIDO_PUBLICO, ENLACES_DE_APP } from "../../src/http/rutasPublicas.js";
import { entornoApi } from "../ayudas/entornoApi.js";

/** Corre el script de la página con un fragmento y un DOM mínimo; devuelve lo que dejó en cada elemento. */
function correrScript(fragmento: string) {
  const elementos = {
    "con-codigo": { hidden: true, textContent: "", href: "#" },
    "sin-codigo": { hidden: true, textContent: "", href: "#" },
    abrir: { hidden: false, textContent: "", href: "#" },
    codigo: { hidden: false, textContent: "", href: "#" },
  };
  const document = { getElementById: (id: keyof typeof elementos) => elementos[id] };
  new Function("document", "location", CONTENIDO_PUBLICO.script)(document, { hash: fragmento });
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

  it("enlaza a la última versión de la app para quien todavía no la tiene", () => {
    expect(CONTENIDO_PUBLICO.pagina).toContain("https://github.com/eliasss3990/cuaderno-de-gastos/releases/latest");
  });

  it("también se sirve con la barra final que algunos chats agregan al enlace", async () => {
    const { app } = entornoApi();
    const r = await app.inject({ method: "GET", url: "/unirse/" });
    expect([r.statusCode, r.payload]).toEqual([200, CONTENIDO_PUBLICO.pagina]);
  });

  it("el script se sirve como JavaScript del propio origen", async () => {
    const { app } = entornoApi();
    const r = await app.inject({ method: "GET", url: "/unirse.js" });
    expect(r.statusCode).toBe(200);
    expect(r.headers["content-type"]).toContain("text/javascript");
    expect(r.payload).toBe(CONTENIDO_PUBLICO.script);
  });
});

describe("el script de la página lee el código del fragmento", () => {
  it("con un código válido arma el botón y muestra el código para escribir", () => {
    const e = correrScript("#K7M49XQ2");
    expect([e.abrir.href, e.codigo.textContent, e["con-codigo"].hidden, e["sin-codigo"].hidden]).toEqual(["cuaderno://unirse#K7M49XQ2", "K7M4-9XQ2", false, true]);
  });

  it("acepta el código en minúsculas y con guion", () => {
    const e = correrScript("#k7m4-9xq2");
    expect([e.abrir.href, e.codigo.textContent]).toEqual(["cuaderno://unirse#K7M49XQ2", "K7M4-9XQ2"]);
  });

  it("ignora los espacios y separadores codificados", () => {
    expect(correrScript("#K7M4%209XQ2%20%20").abrir.href).toBe("cuaderno://unirse#K7M49XQ2");
  });

  // 0, 1, I, L y O no están en el alfabeto del servidor; «ß» y «ı» pasan a ASCII al subir a mayúsculas pero el servidor las rechaza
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

  it("acepta exactamente los códigos que acepta el servidor (misma normalización, mismo alfabeto)", () => {
    const entradas = [
      "K7M49XQ2",
      "k7m4-9xq2",
      "K7M4 9XQ2",
      "K7M4\u20109XQ2",
      "K7M4\u22129XQ2",
      "K7M49XQ",
      "K7M49XQ22",
      "K7M49XQ0",
      "K7M49XQI",
      "23456789",
      "ABCDEFGH",
      "ILO01234",
      "K7M49XQß",
      "K7M4\u200B9XQ2",
      "ＫＭ４９ＸＱ２Ｋ",
      "",
      "-",
      "   ",
    ];
    for (const entrada of entradas) {
      const esperado = normalizarCodigo(entrada);
      const e = correrScript("#" + encodeURIComponent(entrada));
      expect([entrada, esperado === null ? null : e.abrir.href]).toEqual([entrada, esperado === null ? null : "cuaderno://unirse#" + esperado]);
      expect([entrada, e["con-codigo"].hidden]).toEqual([entrada, esperado === null]);
    }
  });

  it("sigue andando si faltan elementos en la página (HTML y script de versiones distintas en la caché)", () => {
    const document = { getElementById: () => null };
    expect(() => new Function("document", "location", CONTENIDO_PUBLICO.script)(document, { hash: "#K7M49XQ2" })).not.toThrow();
    expect(() => new Function("document", "location", CONTENIDO_PUBLICO.script)(document, { hash: "#nada" })).not.toThrow();
  });

  it("nunca escribe lo que llegó como HTML ni lo lleva a otro destino", () => {
    expect(CONTENIDO_PUBLICO.script).not.toMatch(/innerHTML|document\.write|eval\(|location\.(href|replace|assign)\s*=/);
  });
});

describe("la verificación de enlaces de Android", () => {
  it("dice qué app abre los enlaces del dominio y con qué certificado se firma", async () => {
    const { app } = entornoApi();
    const r = await app.inject({ method: "GET", url: "/.well-known/assetlinks.json" });
    expect(r.statusCode).toBe(200);
    expect(r.headers["content-type"]).toContain("application/json");
    expect(r.json()).toEqual([
      {
        relation: ["delegate_permission/common.handle_all_urls"],
        target: { namespace: "android_app", package_name: "com.eliasgonzalez.cuadernodegastos", sha256_cert_fingerprints: ENLACES_DE_APP.huellas },
      },
    ]);
  });

  it("las huellas son SHA-256 en mayúsculas separadas por dos puntos", () => {
    for (const h of ENLACES_DE_APP.huellas) expect(h).toMatch(/^([0-9A-F]{2}:){31}[0-9A-F]{2}$/);
  });
});
