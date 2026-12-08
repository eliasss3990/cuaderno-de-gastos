// Páginas públicas, sin autenticación ni versión de la app: la de invitación (/unirse) y la verificación de enlaces de
// Android (/.well-known/assetlinks.json). El código de la invitación va en el fragmento (#) del enlace: el navegador no
// lo manda al servidor, así que nunca queda en un registro; solo lo lee el script de la página.
// Lo que depende del despliegue (paquete, huellas del certificado, esquema propio, URL de descarga) llega por configuración.

import type { FastifyInstance } from "fastify";
import type { EnlacesDeApp } from "../configuracion.js";
import { ALFABETO_CODIGO, LARGO_CODIGO } from "../dominio/identidad/credenciales.js";

/** El nombre de la invitación en la ruta del servidor (/unirse) y en el esquema de la app (cuaderno://unirse): es parte del protocolo, no del despliegue. */
export const RUTA_DE_INVITACION = "unirse";

const escaparHtml = (texto: string): string =>
  texto.replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;").replaceAll('"', "&quot;").replaceAll("'", "&#39;");

/** La página de invitación. */
export function paginaDe(enlaces: EnlacesDeApp): string {
  const descarga =
    enlaces.descarga === undefined
      ? ""
      : `\n  <p>¿Todavía no tenés la app? <a href="${escaparHtml(enlaces.descarga)}">Bajá Cuaderno de Gastos</a> (Android) y volvé a tocar este enlace.</p>`;
  return `<!doctype html>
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
  <noscript><p>Para ver tu código aquí hace falta activar JavaScript.</p></noscript>${descarga}
</main>
<script src="/${RUTA_DE_INVITACION}.js"></script>
</body>
</html>
`;
}

/**
 * El script de la página: lee el código del fragmento con las mismas reglas que normalizarCodigo del servidor (separadores, solo ASCII, largo y
 * alfabeto) y lo escribe con textContent (nunca como HTML). Se genera con el alfabeto y el largo del servidor: no pueden divergir.
 */
export function scriptDe(enlaces: EnlacesDeApp): string {
  return String.raw`(function () {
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
  if (abrir !== null) abrir.href = ${JSON.stringify(`${enlaces.esquema}://${RUTA_DE_INVITACION}#`)} + codigo;
  var codigoVisible = ver("codigo");
  if (codigoVisible !== null) codigoVisible.textContent = codigo.slice(0, LARGO / 2) + "-" + codigo.slice(LARGO / 2);
  mostrar("con-codigo");
})();
`;
}

const POLITICA = "default-src 'none'; script-src 'self'; style-src 'unsafe-inline'; base-uri 'none'; form-action 'none'; frame-ancestors 'none'";

export function rutasPublicas(app: FastifyInstance, enlaces: EnlacesDeApp): void {
  const estatico = { "cache-control": "public, max-age=60", "x-content-type-options": "nosniff", "referrer-policy": "no-referrer" } as const;
  const pagina = paginaDe(enlaces);
  const script = scriptDe(enlaces);

  // con y sin barra final: algunos chats agregan una al pegar el enlace
  for (const ruta of [`/${RUTA_DE_INVITACION}`, `/${RUTA_DE_INVITACION}/`]) {
    app.get(ruta, (_request, reply) => reply.headers({ ...estatico, "content-security-policy": POLITICA }).type("text/html; charset=utf-8").send(pagina));
  }
  app.get(`/${RUTA_DE_INVITACION}.js`, (_request, reply) => reply.headers(estatico).type("text/javascript; charset=utf-8").send(script));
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
