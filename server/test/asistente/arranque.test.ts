import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { afterEach, describe, expect, it } from "vitest";
import { abrirBase } from "../../src/almacen/base/base.js";
import { InterruptorSqlite } from "../../src/almacen/asistente/asistenteSqlite.js";
import { arrancar, NOMBRE_DE_LA_BASE, type Servidor } from "../../src/arranque.js";
import { ErrorDeConfiguracion, type Configuracion } from "../../src/configuracion.js";
import { personaDe } from "../../src/dominio/asistente/persona.js";
import { VIAJE } from "../ayudas/entornoApi.js";
import { RegistroDeMemoria } from "../ayudas/registroDeMemoria.js";
import { abrirSse, responderError, ServicioDeMentira } from "../ayudas/servicioDeMentira.js";

const CREDENCIAL = "credencial-del-asistente-0123456789";
const SECRETO_HERRAMIENTAS = "secreto-de-herramientas-0123456789";
const SECRETO_DE_PERSONA = "P".repeat(43);

const carpetas: string[] = [];
const servidores: Servidor[] = [];
const servicios: ServicioDeMentira[] = [];
afterEach(async () => {
  for (const s of servidores.splice(0)) await s.detener();
  for (const s of servicios.splice(0)) await s.detener();
  for (const c of carpetas.splice(0)) rmSync(c, { recursive: true, force: true });
});

async function montar(opciones: { servicio?: boolean; credencial?: string | null } = {}) {
  const dir = mkdtempSync(join(tmpdir(), "asistente-arranque-"));
  carpetas.push(dir);
  const datos = join(dir, "datos");
  const adjuntos = join(dir, "adjuntos");
  mkdirSync(datos);
  mkdirSync(adjuntos);
  const archivo = (nombre: string, contenido: string): string => {
    const ruta = join(dir, nombre);
    writeFileSync(ruta, contenido);
    return ruta;
  };
  const servicio = new ServicioDeMentira();
  servicios.push(servicio);
  const url = await servicio.iniciar();
  if (opciones.servicio === false) await servicio.detener();
  const config: Configuracion = {
    puerto: 0,
    dirDatos: datos,
    dirAdjuntos: adjuntos,
    archivoPepper: archivo("pepper", "a".repeat(64)),
    nivelDeLog: "silent",
    aceptarPepperNuevo: false,
    asistente: {
      url,
      archivoCredencial: opciones.credencial === null ? join(dir, "no-existe") : archivo("credencial", `${opciones.credencial ?? CREDENCIAL}\n`),
      archivoSecretoDeHerramientas: archivo("herramientas", `${SECRETO_HERRAMIENTAS}\n`),
      urlDeHerramientas: "http://cuaderno-server:8094/interno/asistente/herramientas",
      perfil: "estandar",
    },
  };
  const registro = new RegistroDeMemoria();
  return { config, servicio, registro, datos, arrancar: async () => {
    const s = await arrancar(config, { registro });
    servidores.push(s);
    return { servidor: s, url: `http://127.0.0.1:${s.puerto}` };
  } };
}
const esperar = async (condicion: () => boolean, ms = 3000): Promise<void> => {
  for (let i = 0; i < ms / 10 && !condicion(); i++) await new Promise((r) => setTimeout(r, 10));
  expect(condicion()).toBe(true);
};
const crearViaje = async (url: string): Promise<string> => {
  const r = await fetch(`${url}/v1/trips`, { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(VIAJE) });
  return ((await r.json()) as { token: string }).token;
};

describe("el asistente al arrancar el servidor", () => {
  it("publica en el servicio sus instrucciones y su dirección de herramientas, con la credencial", async () => {
    const m = await montar();
    await m.arrancar();
    await esperar(() => m.servicio.pedidos.some((p) => p.metodo === "PUT"));
    const publicacion = m.servicio.pedidos.find((p) => p.metodo === "PUT")!;
    expect([publicacion.ruta, publicacion.autorizacion]).toEqual(["/v1/config", `Bearer ${CREDENCIAL}`]);
    const cuerpo = JSON.parse(publicacion.cuerpo) as Record<string, unknown>;
    expect(cuerpo).toMatchObject({ url_herramientas: m.config.asistente!.urlDeHerramientas, modelo: "estandar" });
    expect((cuerpo["herramientas"] as { nombre: string }[]).map((h) => h.nombre)).toEqual(["listar_viajes", "plan_del_viaje", "buscar_gastos", "total_gastado", "gastos_agrupados", "gasto_por_dia", "detalle_gasto", "historial_gasto", "gastos_en_papelera", "leer_gastos", "integrantes", "categorias", "uso_del_tope", "promedio_diario_sugerido", "ritmo_de_gasto", "hoy_contra_lo_previsto", "gastos_fijos", "saldo_de_efectivo", "movimientos_de_efectivo", "cotizaciones_de_cambios", "dias_de_efectivo_restantes", "recorrido_del_dia", "gastos_alrededor_de", "gastos_sin_completar", "posibles_duplicados", "proponer_gasto", "proponer_cambio_de_gasto", "proponer_borrar_gasto", "proponer_restaurar_gasto"]);
    expect(String(cuerpo["instrucciones"])).toContain("Asistente de Cuaderno de Gastos");
    expect(String(cuerpo["version"])).toMatch(/^[0-9a-f]{16}$/);
    // el secreto de las herramientas es para verificar las llamadas de vuelta: no se publica
    expect(publicacion.cuerpo).not.toContain(SECRETO_HERRAMIENTAS);
    await esperar(() => m.registro.entradas.some((e) => e.evento === "asistente_publicado"));
  });

  it("si el servicio no está, el servidor arranca igual y avisa; el estado dice que hay asistente apagado", async () => {
    const m = await montar({ servicio: false });
    const { url } = await m.arrancar();
    await esperar(() => m.registro.entradas.some((e) => e.evento === "asistente_publicacion_fallo"));
    const token = await crearViaje(url);
    const r = await fetch(`${url}/v1/asistente/estado`, { headers: { authorization: `Bearer ${token}` } });
    expect(await r.json()).toEqual({ habilitado: false, persona_ligada: false });
    expect((await fetch(`${url}/healthz`)).status).toBe(200);
  });

  it("sin los datos del asistente, no se publica nada y el estado dice que no hay", async () => {
    const m = await montar();
    delete (m.config as { asistente?: unknown }).asistente;
    const { url } = await m.arrancar();
    const token = await crearViaje(url);
    expect(await (await fetch(`${url}/v1/asistente/estado`, { headers: { authorization: `Bearer ${token}` } })).json()).toEqual({ habilitado: false, persona_ligada: false });
    expect(m.servicio.pedidos).toEqual([]);
  });

  it("si falta el archivo de la credencial no arranca, y lo dice sin mostrar secretos", async () => {
    const m = await montar({ credencial: null });
    const error = await m.arrancar().catch((e: unknown) => e);
    expect(error).toBeInstanceOf(ErrorDeConfiguracion);
    expect((error as Error).message).toContain("la credencial del asistente");
    expect((error as Error).message).not.toContain(SECRETO_HERRAMIENTAS);
  });

  it("de punta a punta: se enciende desde la administración y el celular conversa a través del servidor", async () => {
    const m = await montar();
    m.servicio.atender = (pedido, r) => {
      if (pedido.metodo === "PUT") {
        r.statusCode = 204;
        r.end();
        return;
      }
      const escribir = abrirSse(r);
      escribir('event: texto\ndata: {"parte":"Vas bien."}\n\n');
      escribir('event: fin\ndata: {"orden":2}\n\n');
      r.end();
    };
    const { url } = await m.arrancar();
    const token = await crearViaje(url);
    const cabeceras = { authorization: `Bearer ${token}`, "x-persona": SECRETO_DE_PERSONA, "content-type": "application/json" };
    // apagado: no hay asistente
    expect((await fetch(`${url}/v1/asistente/mensajes`, { method: "POST", headers: cabeceras, body: JSON.stringify({ id_cliente: "m1", texto: "hola" }) })).status).toBe(404);
    // la administración corre en otro proceso sobre la misma base
    const db = abrirBase(join(m.datos, NOMBRE_DE_LA_BASE));
    new InterruptorSqlite(db).fijar(true);
    db.close();
    expect(await (await fetch(`${url}/v1/asistente/estado`, { headers: cabeceras })).json()).toEqual({ habilitado: true, persona_ligada: false });
    const r = await fetch(`${url}/v1/asistente/mensajes`, { method: "POST", headers: cabeceras, body: JSON.stringify({ id_cliente: "m1", texto: "¿Cómo vamos?", datos: { integrante: "Ana" } }) });
    expect(await r.text()).toBe('event: texto\ndata: {"parte":"Vas bien."}\n\nevent: fin\ndata: {"orden":2}\n\n');
    const enviado = m.servicio.pedidos.find((p) => p.metodo === "POST")!;
    expect(enviado.ruta).toBe(`/v1/chats/${personaDe(SECRETO_DE_PERSONA)}/mensajes`);
    expect(enviado.autorizacion).toBe(`Bearer ${CREDENCIAL}`);
    expect(JSON.parse(enviado.cuerpo)).toEqual({ id_cliente: "m1", texto: "¿Cómo vamos?", datos: { integrante: "Ana" } });
    expect(await (await fetch(`${url}/v1/asistente/estado`, { headers: cabeceras })).json()).toEqual({ habilitado: true, persona_ligada: true });
  });

  it("el servicio consulta datos de vuelta con el secreto de las herramientas, y solo ve los viajes de esa persona", async () => {
    const m = await montar();
    const { url } = await m.arrancar();
    const token = await crearViaje(url);
    const db = abrirBase(join(m.datos, NOMBRE_DE_LA_BASE));
    new InterruptorSqlite(db).fijar(true);
    db.close();
    // el celular liga su viaje a su persona; el servicio lo consulta por la huella de esa persona
    await fetch(`${url}/v1/asistente/persona`, { method: "PUT", headers: { authorization: `Bearer ${token}`, "x-persona": SECRETO_DE_PERSONA } });
    const consulta = (usuario: string, secreto = SECRETO_HERRAMIENTAS) =>
      fetch(`${url}/interno/asistente/herramientas`, { method: "POST", headers: { authorization: `Bearer ${secreto}`, "content-type": "application/json" }, body: JSON.stringify({ usuario, id_turno: "t", id_llamada: "c", herramienta: "listar_viajes", parametros: {} }) });
    const suyo = (await (await consulta(personaDe(SECRETO_DE_PERSONA))).json()) as { resultado: { viajes: { nombre: string }[] } };
    expect(suyo.resultado.viajes.map((v) => v.nombre)).toEqual([VIAJE.nombre]);
    expect(((await (await consulta(personaDe("Q".repeat(43)))).json()) as { resultado: { viajes: unknown[] } }).resultado.viajes).toEqual([]);
    expect((await consulta(personaDe(SECRETO_DE_PERSONA), "otro-secreto-de-herramientas-123")).status).toBe(401);
    // el secreto de la credencial no sirve para las herramientas, ni al revés
    expect((await consulta(personaDe(SECRETO_DE_PERSONA), CREDENCIAL)).status).toBe(401);
  });

  it("si el servicio olvidó la configuración (por ejemplo, se rotaron sus claves), el servidor la publica de nuevo y el mensaje sale", async () => {
    const m = await montar();
    let perdida = true;
    m.servicio.atender = (pedido, r) => {
      if (pedido.metodo === "PUT") {
        perdida = false;
        r.statusCode = 204;
        r.end();
      } else if (perdida) responderError(r, 409, "sin_configuracion");
      else {
        const escribir = abrirSse(r);
        escribir('event: fin\ndata: {"orden":2}\n\n');
        r.end();
      }
    };
    const { url } = await m.arrancar();
    await esperar(() => !perdida);
    // se rotan las claves: la configuración publicada se pierde
    perdida = true;
    const token = await crearViaje(url);
    const db = abrirBase(join(m.datos, NOMBRE_DE_LA_BASE));
    new InterruptorSqlite(db).fijar(true);
    db.close();
    const r = await fetch(`${url}/v1/asistente/mensajes`, { method: "POST", headers: { authorization: `Bearer ${token}`, "x-persona": SECRETO_DE_PERSONA, "content-type": "application/json" }, body: JSON.stringify({ id_cliente: "m1", texto: "hola" }) });
    expect([r.status, await r.text()]).toEqual([200, 'event: fin\ndata: {"orden":2}\n\n']);
    expect(m.servicio.pedidos.filter((p) => p.metodo === "PUT").length).toBeGreaterThanOrEqual(2);
  });
});
