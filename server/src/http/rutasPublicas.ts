// Páginas públicas, sin autenticación ni versión de la app: la de invitación (/unirse) y la verificación de enlaces de
// Android (/.well-known/assetlinks.json). El código de la invitación va en el fragmento (#) del enlace: el navegador no
// lo manda al servidor, así que nunca queda en un registro; solo lo lee el script de la página.

import type { FastifyInstance } from "fastify";
import { ALFABETO_CODIGO, LARGO_CODIGO } from "../dominio/identidad/credenciales.js";

export interface EnlacesDeApp {
  /** El paquete de la app que se abre con los enlaces de https://cuaderno.eliasg.uk/unirse. */
  readonly paquete: string;
  /** Huellas SHA-256 públicas del certificado con el que se firma la app (las ve cualquiera en el APK publicado). */
  readonly huellas: readonly string[];
}

/**
 * La huella de las versiones publicadas (la de app-v0.6.0 según apksigner). Las compilaciones de depuración usan otro paquete y otra clave:
 * no se verifican. Si la app pasa a otra clave, se suma su huella a la lista sin quitar la anterior (y hay que desplegar el servidor).
 */
export const ENLACES_DE_APP: EnlacesDeApp = {
  paquete: "com.eliasgonzalez.cuadernodegastos",
  huellas: ["3B:E3:77:37:9D:E8:82:E3:DC:63:E5:AF:78:5B:1A:CA:05:B6:B7:4B:EF:75:1F:BA:8D:27:70:61:74:CA:74:B9"],
};

const DESCARGA = "https://github.com/eliasss3990/cuaderno-de-gastos/releases/latest";

const PAGINA = `<!doctype html>
<html lang="es">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="referrer" content="no-referrer">
<meta name="robots" content="noindex">
<title>Te invitaron a un viaje · Cuaderno de Gastos</title>
<style>
  body { font-family: system-ui, sans-serif; background: #FBF7F0; color: #1B2A41; margin: 0; padding: 24px; line-height: 1.45; }
  main { max-width: 480px; margin: 0 auto; }
  h1 { font-size: 1.6rem; }
  .boton { display: block; box-sizing: border-box; width: 100%; padding: 16px; margin: 20px 0; border-radius: 28px; background: #1F4E79; color: #fff;
    text-align: center; font-size: 1.15rem; font-weight: 600; text-decoration: none; }
  .codigo { font-size: 1.8rem; font-weight: 700; letter-spacing: 0.08em; }
  .apagado { color: #5B6475; font-size: 0.95rem; }
  a { color: #1F4E79; }
</style>
</head>
<body>
<main>
  <h1>Te invitaron a un viaje</h1>
  <div id="con-codigo" hidden>
    <a id="abrir" class="boton" href="#">Abrir en la app</a>
    <p class="apagado">Si el botón no hace nada, puede que tengas que actualizar la app.</p>
    <p>Tu código de invitación:</p>
    <p class="codigo" id="codigo"></p>
    <p class="apagado">Sirve una sola vez y vence pronto.</p>
  </div>
  <div id="sin-codigo" hidden>
    <p>Este enlace no trae un código de invitación válido. Pedile a quien organiza el viaje que te mande uno nuevo.</p>
  </div>
  <p>También podés abrir la app, tocar «Unirme a un viaje con un código» (con viajes, está en «Tus viajes») y escribir el código.</p>
  <noscript><p>Para ver tu código aquí hace falta activar JavaScript.</p></noscript>
  <p>¿Todavía no tenés la app? <a href="${DESCARGA}">Bajá Cuaderno de Gastos</a> (Android) y volvé a tocar este enlace.</p>
</main>
<script src="/unirse.js"></script>
</body>
</html>
`;

// Lee el código del fragmento con las mismas reglas que normalizarCodigo del servidor (separadores, solo ASCII, largo y
// alfabeto) y lo escribe con textContent (nunca como HTML). Se genera con el alfabeto y el largo del servidor: no pueden divergir.
const SCRIPT = String.raw`(function () {
  var ALFABETO = "${ALFABETO_CODIGO}";
  var LARGO = ${LARGO_CODIGO};
  function ver(id) { return document.getElementById(id); }
  function mostrar(id, texto, href) {
    var e = ver(id);
    if (e === null) return;
    if (texto !== undefined) e.textContent = texto;
    if (href !== undefined) e.href = href;
    e.hidden = false;
  }
  function normalizar(texto) {
    var s = texto.replace(/[\s\u2010-\u2015\u2212-]/g, "");
    if (/[^\x00-\x7f]/.test(s)) return null;
    s = s.toUpperCase();
    if (s.length !== LARGO) return null;
    for (var i = 0; i < s.length; i++) if (ALFABETO.indexOf(s.charAt(i)) < 0) return null;
    return s;
  }
  var crudo = "";
  try { crudo = decodeURIComponent((location.hash || "").slice(1)); } catch (e) { crudo = ""; }
  var codigo = normalizar(crudo);
  if (codigo === null) { mostrar("sin-codigo"); return; }
  var abrir = ver("abrir");
  if (abrir !== null) abrir.href = "cuaderno://unirse#" + codigo;
  var codigoVisible = ver("codigo");
  if (codigoVisible !== null) codigoVisible.textContent = codigo.slice(0, LARGO / 2) + "-" + codigo.slice(LARGO / 2);
  mostrar("con-codigo");
})();
`;

const POLITICA = "default-src 'none'; script-src 'self'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";

/** Los contenidos, para que las pruebas los lean sin pasar por HTTP. */
export const CONTENIDO_PUBLICO = { pagina: PAGINA, script: SCRIPT } as const;

export function rutasPublicas(app: FastifyInstance, enlaces: EnlacesDeApp = ENLACES_DE_APP): void {
  const estatico = { "cache-control": "public, max-age=60", "x-content-type-options": "nosniff", "referrer-policy": "no-referrer" } as const;

  // con y sin barra final: algunos chats agregan una al pegar el enlace
  for (const ruta of ["/unirse", "/unirse/"]) {
    app.get(ruta, (_request, reply) =>
      reply.headers({ ...estatico, "content-security-policy": POLITICA }).type("text/html; charset=utf-8").send(PAGINA),
    );
  }
  app.get("/unirse.js", (_request, reply) => reply.headers(estatico).type("text/javascript; charset=utf-8").send(SCRIPT));
  app.get("/.well-known/assetlinks.json", (_request, reply) =>
    reply
      .headers({ ...estatico, "cache-control": "public, max-age=3600" })
      .type("application/json; charset=utf-8")
      .send([
        {
          relation: ["delegate_permission/common.handle_all_urls"],
          target: { namespace: "android_app", package_name: enlaces.paquete, sha256_cert_fingerprints: enlaces.huellas },
        },
      ]),
  );
}
