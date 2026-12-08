import { createHash } from "node:crypto";
import { chmodSync, existsSync, mkdirSync, mkdtempSync, readdirSync, rmSync, utimesSync, writeFileSync } from "node:fs";
import { connect } from "node:net";
import { tmpdir } from "node:os";
import { join } from "node:path";
import Database from "better-sqlite3";
import { afterEach, describe, expect, it, vi } from "vitest";
import { arrancar, CADA_DIEZ_MINUTOS_MS, iniciarMantenimiento, NOMBRE_DE_LA_BASE, PLAZO_DE_APAGADO_MS, type Servidor } from "../src/arranque.js";
import type { Configuracion } from "../src/configuracion.js";
import { ErrorDeConfiguracion } from "../src/configuracion.js";
import { RegistroDeMemoria } from "./ayudas/registroDeMemoria.js";
import { jpeg } from "./ayudas/adjuntos.js";
import { ENLACES_DE_PRUEBA, entornoApi, NUEVO, VIAJE } from "./ayudas/entornoApi.js";

const PEPPER_A = "a".repeat(64);
const PEPPER_B = "b".repeat(64);
const carpetas: string[] = [];
const servidores: Servidor[] = [];
afterEach(async () => {
  for (const s of servidores.splice(0)) await s.detener();
  for (const c of carpetas.splice(0)) rmSync(c, { recursive: true, force: true });
});

/** Una carpeta temporal con el archivo del pepper y, salvo que se pida lo contrario, la carpeta de datos creada. */
function entorno(pepper = PEPPER_A, conDatos = true) {
  const dir = mkdtempSync(join(tmpdir(), "arranque-"));
  carpetas.push(dir);
  const archivoPepper = join(dir, "pepper.txt");
  writeFileSync(archivoPepper, pepper);
  const datos = join(dir, "datos");
  if (conDatos) mkdirSync(datos);
  const adjuntos = join(dir, "adjuntos");
  mkdirSync(adjuntos);
  return { dir, datos, adjuntos, archivoPepper };
}
const configuracion = (e: ReturnType<typeof entorno>, extra: Partial<Configuracion> = {}): Configuracion => ({ puerto: 0, dirDatos: e.datos, dirAdjuntos: e.adjuntos, archivoPepper: e.archivoPepper, nivelDeLog: "silent", aceptarPepperNuevo: false, ...extra });
async function levantar(e: ReturnType<typeof entorno>, extra: Partial<Configuracion> = {}, registro = new RegistroDeMemoria()) {
  const servidor = await arrancar(configuracion(e, extra), { registro });
  servidores.push(servidor);
  return { servidor, registro, url: `http://127.0.0.1:${servidor.puerto}` };
}
const post = (url: string, cuerpo: object, cabeceras: Record<string, string> = {}) =>
  fetch(url, { method: "POST", headers: { "content-type": "application/json", ...cabeceras }, body: JSON.stringify(cuerpo) });

describe("arrancar", () => {
  it("con los datos de la app en la configuración sirve la página de invitación y assetlinks; sin ellos esas rutas no existen", async () => {
    const con = await levantar(entorno(), { enlacesDeApp: ENLACES_DE_PRUEBA });
    const assetlinks = await fetch(`${con.url}/.well-known/assetlinks.json`);
    expect([assetlinks.status, (await assetlinks.json() as { target: { package_name: string } }[])[0]?.target.package_name]).toEqual([200, ENLACES_DE_PRUEBA.paquete]);
    expect((await fetch(`${con.url}/unirse`)).status).toBe(200);
    expect(con.registro.entradas.find((x) => x.evento === "servidor_iniciado")?.campos.enlaces_de_app).toBe(true);
    const sin = await levantar(entorno());
    expect(sin.registro.entradas.some((e) => e.nivel === "warn" && e.evento === "enlaces_de_app_sin_configurar")).toBe(true);
    expect(con.registro.entradas.some((e) => e.evento === "enlaces_de_app_sin_configurar")).toBe(false);
    for (const ruta of ["/.well-known/assetlinks.json", "/unirse", "/unirse.js"]) expect([ruta, (await fetch(`${sin.url}${ruta}`)).status]).toEqual([ruta, 404]);
  });

  it("escucha de verdad en el puerto pedido, crea la base en DATA_DIR y atiende la salud", async () => {
    const e = entorno();
    const { servidor, url } = await levantar(e);
    expect(servidor.puerto).toBeGreaterThan(0);
    const r = await fetch(`${url}/healthz`);
    expect([r.status, await r.json()]).toEqual([200, { estado: "ok" }]);
    expect(NOMBRE_DE_LA_BASE).toBe("cuaderno.db");
    expect(existsSync(join(e.datos, "cuaderno.db"))).toBe(true);
  });

  it("registra que arrancó y que se detuvo, y detener es seguro de repetir", async () => {
    const e = entorno();
    const { servidor, registro, url } = await levantar(e, { versionMinima: "0.2.0" });
    expect(registro.entradas.find((x) => x.evento === "servidor_iniciado")?.campos).toMatchObject({ puerto: servidor.puerto, version_minima: "0.2.0" });
    const antes = registro.entradas.filter((x) => x.evento === "servidor_detenido").length;
    await servidor.detener();
    await servidor.detener();
    expect(registro.entradas.filter((x) => x.evento === "servidor_detenido").length - antes).toBe(1);
    await expect(fetch(`${url}/healthz`)).rejects.toThrow();
  });

  it("al detenerlo cancela sus cuatro temporizadores (el resumen, el mantenimiento, el barrido de adjuntos y la medición del disco) y cierra la base sin dejar archivos WAL", async () => {
    const e = entorno();
    const espia = vi.spyOn(globalThis, "clearInterval");
    const espiaDelPlazo = vi.spyOn(globalThis, "clearTimeout");
    try {
      const { servidor, url } = await levantar(e);
      await post(`${url}/v1/trips`, VIAJE);
      expect(existsSync(join(e.datos, `${NOMBRE_DE_LA_BASE}-wal`))).toBe(true); // abierta, con la escritura pendiente de checkpoint
      espia.mockClear();
      espiaDelPlazo.mockClear();
      await servidor.detener();
      expect(espia).toHaveBeenCalledTimes(4);
      expect(espiaDelPlazo).toHaveBeenCalled(); // y el temporizador del plazo de apagado
      expect(existsSync(join(e.datos, `${NOMBRE_DE_LA_BASE}-wal`))).toBe(false);
      expect(existsSync(join(e.datos, `${NOMBRE_DE_LA_BASE}-shm`))).toBe(false);
    } finally {
      espia.mockRestore();
      espiaDelPlazo.mockRestore();
    }
  });

  it("al detenerlo deja terminar el pedido que está en curso antes de cerrar la base (un pedido a medio enviar termina bien)", async () => {
    const e = entorno();
    const { servidor } = await levantar(e);
    const cuerpo = JSON.stringify(VIAJE);
    const socket = connect(servidor.puerto, "127.0.0.1");
    const respuesta = new Promise<string>((resolver, rechazar) => {
      let texto = "";
      socket.on("data", (d) => (texto += d.toString()));
      socket.on("end", () => resolver(texto));
      socket.on("error", rechazar);
    });
    await new Promise((resolver) => socket.once("connect", resolver));
    socket.write(`POST /v1/trips HTTP/1.1\r\nHost: x\r\nContent-Type: application/json\r\nContent-Length: ${Buffer.byteLength(cuerpo)}\r\nConnection: close\r\n\r\n${cuerpo.slice(0, 10)}`);
    await new Promise((resolver) => setTimeout(resolver, 100));
    const parada = servidor.detener(); // empieza a detenerse con el pedido a medio enviar
    await new Promise((resolver) => setTimeout(resolver, 150));
    socket.write(cuerpo.slice(10));
    expect((await respuesta).startsWith("HTTP/1.1 201")).toBe(true);
    await parada;
  });

  it("un cliente colgado con un pedido que nunca termina no impide apagar: pasado el plazo se cortan las conexiones", async () => {
    expect(PLAZO_DE_APAGADO_MS).toBe(8000);
    const e = entorno();
    const servidor = await arrancar(configuracion(e), { registro: new RegistroDeMemoria(), plazoDeApagadoMs: 300 });
    servidores.push(servidor);
    const socket = connect(servidor.puerto, "127.0.0.1");
    const cerrada = new Promise<void>((resolver) => socket.on("close", () => resolver()));
    socket.on("error", () => {});
    await new Promise((resolver) => socket.once("connect", resolver));
    socket.write("POST /v1/trips HTTP/1.1\r\nHost: x\r\nContent-Type: application/json\r\nContent-Length: 1000\r\nConnection: close\r\n\r\n{");
    await new Promise((resolver) => setTimeout(resolver, 100));
    const inicio = Date.now();
    await servidor.detener();
    expect(Date.now() - inicio).toBeLessThan(3000); // sin el plazo esperaría hasta el tiempo máximo de Node (300 s)
    await cerrada; // la conexión colgada fue cortada
    expect(existsSync(join(e.datos, `${NOMBRE_DE_LA_BASE}-wal`))).toBe(false); // y la base se cerró bien
  });

  it("sin versión mínima lo dice en el registro y no exige ninguna", async () => {
    const e = entorno();
    const { registro, url } = await levantar(e);
    expect(registro.entradas.find((x) => x.evento === "servidor_iniciado")?.campos.version_minima).toBe("ninguna");
    expect((await post(`${url}/v1/trips`, VIAJE, { "x-app-version": "0.0.1" })).status).toBe(201);
  });

  it("aplica la versión mínima configurada", async () => {
    const e = entorno();
    const { url } = await levantar(e, { versionMinima: "0.2.0" });
    expect((await post(`${url}/v1/trips`, VIAJE, { "x-app-version": "0.1.0" })).status).toBe(426);
    expect((await post(`${url}/v1/trips`, VIAJE, { "x-app-version": "0.2.0" })).status).toBe(201);
  });

  it("un adjunto subido queda en ADJUNTOS_DIR, sobrevive a un reinicio y no deja temporales", async () => {
    const e = entorno();
    const primero = await levantar(e);
    const alta = (await (await post(`${primero.url}/v1/trips`, VIAJE)).json()) as { trip_id: string; device_id: string; token: string };
    const auth = { authorization: `Bearer ${alta.token}` };
    const marca = (n: number) => `${(Date.now() - 20_000 + n).toString(16).padStart(13, "0")}-${n.toString(16).padStart(4, "0")}-${alta.device_id}`;
    const contenido = jpeg(1000);
    const gasto = "018f3a6e-2000-7000-8000-000000000001";
    const adjunto = "aaaaaaaa-0000-4000-8000-000000000001";
    const ops = [
      { op_id: "018f3a6e-9000-7000-8000-000000000001", type: "expense.create", entity_type: "expense", entity_id: gasto, hlc: marca(1), payload: { monto_minor: 1000, moneda: "BRL", categoria_id: "otro", cuando_ocurrio: Date.now() - 10_000, dia_imputado: "2027-02-18" } , schema_version: 1 },
      { op_id: "018f3a6e-9000-7000-8000-000000000002", type: "attachment.add", entity_type: "attachment", entity_id: adjunto, hlc: marca(2), payload: { owner_tipo: "EXPENSE", owner_id: gasto, mime: "image/jpeg", bytes: contenido.length, sha256: createHash("sha256").update(contenido).digest("hex"), tiene_miniatura: 0 } , schema_version: 1 },
    ];
    const subidas = (await (await post(`${primero.url}/v1/trips/${alta.trip_id}/ops`, { ops }, auth)).json()) as { resultados: { estado: string }[] };
    expect(subidas.resultados.map((r) => r.estado)).toEqual(["accepted", "accepted"]);
    const url = (base: string) => `${base}/v1/trips/${alta.trip_id}/attachments/${adjunto}`;
    expect((await fetch(url(primero.url), { method: "PUT", headers: { ...auth, "content-type": "image/jpeg" }, body: new Uint8Array(contenido) })).status).toBe(204);
    expect(readdirSync(join(e.adjuntos, alta.trip_id))).toEqual([`${adjunto}.jpg`]);
    await primero.servidor.detener();

    const segundo = await levantar(e);
    const r = await fetch(url(segundo.url), { headers: auth });
    expect(r.status).toBe(200);
    expect(Buffer.from(await r.arrayBuffer()).equals(contenido)).toBe(true);
    expect(readdirSync(join(e.adjuntos, alta.trip_id)).filter((n) => n.endsWith(".tmp"))).toEqual([]);
  });

  it("el servidor real barre solo los archivos de un adjunto purgado cuando pasa su gracia, y deja los de los adjuntos vivos", async () => {
    const e = entorno();
    const servidor = await arrancar(configuracion(e), { registro: new RegistroDeMemoria(), cadaMsDelBarrido: 25 });
    servidores.push(servidor);
    const url = `http://127.0.0.1:${servidor.puerto}`;
    const alta = (await (await post(`${url}/v1/trips`, VIAJE)).json()) as { trip_id: string; device_id: string; token: string };
    const auth = { authorization: `Bearer ${alta.token}` };
    let n = 0;
    const marca = () => `${(Date.now() - 20_000 + ++n).toString(16).padStart(13, "0")}-${n.toString(16).padStart(4, "0")}-${alta.device_id}`;
    const op = (tipo: string, entidad: string, id: string, payload: object) => ({ op_id: `018f3a6e-9000-7000-8000-${String(n + 1).padStart(12, "0")}`, type: tipo, entity_type: entidad, entity_id: id, hlc: marca(), payload, schema_version: 1 });
    const foto = jpeg(1000);
    const registrar = (id: string, dueno: string) => op("attachment.add", "attachment", id, { owner_tipo: "EXPENSE", owner_id: dueno, mime: "image/jpeg", bytes: foto.length, sha256: createHash("sha256").update(foto).digest("hex"), tiene_miniatura: 0 });
    const gasto = (id: string) => op("expense.create", "expense", id, { monto_minor: 1000, moneda: "BRL", categoria_id: "otro", cuando_ocurrio: Date.now() - 10_000, dia_imputado: "2027-02-18" });
    const G1 = "018f3a6e-2000-7000-8000-000000000001";
    const G2 = "018f3a6e-2000-7000-8000-000000000002";
    const VIVO = "aaaaaaaa-0000-4000-8000-000000000001";
    const PURGADO = "aaaaaaaa-0000-4000-8000-000000000002";
    const subirOps = async (ops: object[]) => ((await (await post(`${url}/v1/trips/${alta.trip_id}/ops`, { ops }, auth)).json()) as { resultados: { estado: string }[] }).resultados.map((r) => r.estado);
    expect(await subirOps([gasto(G1), gasto(G2), registrar(VIVO, G1), registrar(PURGADO, G2)])).toEqual(["accepted", "accepted", "accepted", "accepted"]);
    for (const id of [VIVO, PURGADO]) expect((await fetch(`${url}/v1/trips/${alta.trip_id}/attachments/${id}`, { method: "PUT", headers: { ...auth, "content-type": "image/jpeg" }, body: new Uint8Array(foto) })).status).toBe(204);
    expect(await subirOps([op("expense.purge", "expense", G2, {})])).toEqual(["accepted"]);
    const carpeta = join(e.adjuntos, alta.trip_id);
    expect(readdirSync(carpeta).sort()).toEqual([`${VIVO}.jpg`, `${PURGADO}.jpg`]);
    // los archivos son nuevos: el barrido todavía no los toca
    await new Promise((ok) => setTimeout(ok, 120));
    expect(readdirSync(carpeta)).toHaveLength(2);
    // al pasar la gracia (se simula con la hora de modificación) se borra solo el del adjunto purgado
    const hace = (Date.now() - 2 * 3_600_000) / 1000;
    for (const nombre of readdirSync(carpeta)) utimesSync(join(carpeta, nombre), hace, hace);
    for (let i = 0; i < 100 && readdirSync(carpeta).length > 1; i++) await new Promise((ok) => setTimeout(ok, 25));
    expect(readdirSync(carpeta)).toEqual([`${VIVO}.jpg`]);
  });

  it("mide el disco al arrancar: con poco espacio libre la salud responde alerta desde el principio", async () => {
    const e = entorno();
    const servidor = await arrancar(configuracion(e), { registro: new RegistroDeMemoria(), medirAlmacenamiento: async () => ({ baseBytes: 0, adjuntosBytes: 0, libreBytes: 1000 }) });
    servidores.push(servidor);
    const url = `http://127.0.0.1:${servidor.puerto}`;
    let cuerpo: unknown;
    for (let i = 0; i < 50; i++) {
      cuerpo = await (await fetch(`${url}/healthz`)).json();
      if ((cuerpo as { estado: string }).estado === "alerta") break;
      await new Promise((ok) => setTimeout(ok, 20));
    }
    expect(cuerpo).toEqual({ estado: "alerta" });
  });

  it("el servidor real mide el disco al arrancar, quieto no vuelve a medir y después de una escritura sí", async () => {
    const e = entorno();
    let mediciones = 0;
    const servidor = await arrancar(configuracion(e), {
      registro: new RegistroDeMemoria(),
      cadaMsDeLaMedicion: 25,
      medirAlmacenamiento: async () => (mediciones++, { baseBytes: 0, adjuntosBytes: 0, libreBytes: 5 * 1024 * 1024 * 1024 }),
    });
    servidores.push(servidor);
    const url = `http://127.0.0.1:${servidor.puerto}`;
    const esperar = (ms: number) => new Promise((ok) => setTimeout(ok, ms));
    for (let i = 0; i < 50 && mediciones === 0; i++) await esperar(20);
    expect(mediciones).toBe(1);
    await fetch(`${url}/healthz`); // una lectura no cuenta como cambio
    await esperar(150);
    expect(mediciones).toBe(1);
    expect((await post(`${url}/v1/trips`, VIAJE)).status).toBe(201);
    for (let i = 0; i < 50 && mediciones === 1; i++) await esperar(20);
    expect(mediciones).toBe(2);
    await esperar(150);
    expect(mediciones).toBe(2);
  });

  it("los datos sobreviven a un reinicio: el token de antes sigue sirviendo", async () => {
    const e = entorno();
    const primero = await levantar(e);
    const alta = (await (await post(`${primero.url}/v1/trips`, VIAJE)).json()) as { trip_id: string; token: string };
    await primero.servidor.detener();
    const segundo = await levantar(e);
    const r = await post(`${segundo.url}/v1/trips/${alta.trip_id}/invitations`, {}, { authorization: `Bearer ${alta.token}` });
    expect(r.status).toBe(201);
  });

  it("si ACEPTAR_PEPPER_NUEVO quedó puesto sin nada que reemplazar, el arranque lo advierte; al reemplazar, no", async () => {
    const e = entorno();
    const primero = await levantar(e, { aceptarPepperNuevo: true });
    expect(primero.registro.entradas.filter((x) => x.evento === "aceptar_pepper_nuevo_activo").map((x) => x.nivel)).toEqual(["warn"]);
    await primero.servidor.detener();
    writeFileSync(e.archivoPepper, PEPPER_B);
    const segundo = await levantar(e, { aceptarPepperNuevo: true });
    expect(segundo.registro.entradas.some((x) => x.evento === "aceptar_pepper_nuevo_activo")).toBe(false);
    await segundo.servidor.detener();
    const tercero = await levantar(e);
    expect(tercero.registro.entradas.some((x) => x.evento === "aceptar_pepper_nuevo_activo")).toBe(false);
  });

  it("una base con datos en una versión vieja de esquema se respalda antes de migrar (con BACKUP_DIR), y sin BACKUP_DIR se avisa", async () => {
    const e = entorno();
    const primero = await levantar(e);
    expect((await post(`${primero.url}/v1/trips`, VIAJE)).status).toBe(201);
    await primero.servidor.detener();
    // la base vuelve a la versión 3 (antes de la tabla de parámetros y del tope de invitaciones)
    const vieja = new Database(join(e.datos, NOMBRE_DE_LA_BASE));
    vieja.exec("DROP INDEX ix_invitation_pendiente; ALTER TABLE invitation DROP COLUMN por_administrador; DROP TABLE servidor_parametro; DROP TABLE alta_idempotente; DELETE FROM schema_migration WHERE version >= 4;");
    vieja.close();
    const respaldos = join(e.dir, "respaldos");
    mkdirSync(respaldos);
    const segundo = await levantar(e, { dirRespaldos: respaldos });
    const archivos = readdirSync(respaldos);
    expect(archivos).toHaveLength(1);
    expect(archivos[0]).toMatch(/^\d{4}-\d{2}-\d{2}T\d{6}-premigracion\.sqlite$/);
    const copia = new Database(join(respaldos, archivos[0] ?? ""), { readonly: true });
    expect(copia.prepare("SELECT MAX(version) AS v FROM schema_migration").get()).toEqual({ v: 3 });
    expect((copia.prepare("SELECT COUNT(*) AS n FROM entity WHERE tipo = 'trip'").get() as { n: number }).n).toBe(1);
    copia.close();
    expect(segundo.registro.entradas.filter((x) => x.evento === "respaldo_premigracion").map((x) => [x.nivel, x.campos.version_guardada])).toEqual([["info", 3]]);
    await segundo.servidor.detener();
    // ya migrada: un nuevo arranque no respalda de nuevo
    const tercero = await levantar(e, { dirRespaldos: respaldos });
    expect(readdirSync(respaldos)).toHaveLength(1);
    expect(tercero.registro.entradas.some((x) => x.evento === "respaldo_premigracion")).toBe(false);
    await tercero.servidor.detener();
    const otra = new Database(join(e.datos, NOMBRE_DE_LA_BASE));
    otra.exec("DROP INDEX ix_invitation_pendiente; ALTER TABLE invitation DROP COLUMN por_administrador; DROP TABLE servidor_parametro; DROP TABLE alta_idempotente; DELETE FROM schema_migration WHERE version >= 4;");
    otra.close();
    const sinCarpeta = await levantar(e);
    expect(sinCarpeta.registro.entradas.filter((x) => x.evento === "migracion_sin_respaldo").map((x) => x.nivel)).toEqual(["warn"]);
  });

  it("una base nueva no se respalda antes de migrar (no hay nada que guardar)", async () => {
    const e = entorno();
    const respaldos = join(e.dir, "respaldos");
    mkdirSync(respaldos);
    await levantar(e, { dirRespaldos: respaldos });
    expect(readdirSync(respaldos)).toEqual([]);
  });

  it("una carpeta de respaldos configurada que no existe impide arrancar", async () => {
    const e = entorno();
    const error = await arrancar(configuracion(e, { dirRespaldos: join(e.dir, "no-existe") }), { registro: new RegistroDeMemoria() }).then(
      () => new Error("debía fallar"),
      (err: unknown) => err as Error,
    );
    expect(error.message).toBe(`BACKUP_DIR no es una carpeta que exista (${join(e.dir, "no-existe")})`);
  });

  it("la primera vez registra la huella del pepper y lo avisa una sola vez", async () => {
    const e = entorno();
    const primero = await levantar(e);
    expect(primero.registro.entradas.filter((x) => x.evento === "pepper_registrado").map((x) => x.nivel)).toEqual(["info"]);
    await primero.servidor.detener();
    const segundo = await levantar(e);
    expect(segundo.registro.entradas.some((x) => x.evento === "pepper_registrado")).toBe(false);
  });

  it("con otro pepper no arranca; con el de antes sigue todo como estaba (el código pendiente sirve)", async () => {
    const e = entorno(PEPPER_A);
    const primero = await levantar(e);
    const alta = (await (await post(`${primero.url}/v1/trips`, VIAJE)).json()) as { trip_id: string; token: string };
    const { codigo } = (await (await post(`${primero.url}/v1/trips/${alta.trip_id}/invitations`, {}, { authorization: `Bearer ${alta.token}` })).json()) as { codigo: string };
    await primero.servidor.detener();
    writeFileSync(e.archivoPepper, PEPPER_B);
    const error = await arrancar(configuracion(e), { registro: new RegistroDeMemoria() }).then(
      () => new Error("debía fallar"),
      (err: unknown) => err as Error,
    );
    expect(error).toBeInstanceOf(ErrorDeConfiguracion);
    expect(error.message).toContain("el pepper no coincide con el que usó esta base");
    expect(error.message).toContain("ACEPTAR_PEPPER_NUEVO=1");
    expect(error.message).not.toContain(PEPPER_A);
    expect(error.message).not.toContain(PEPPER_B);
    writeFileSync(e.archivoPepper, PEPPER_A);
    const segundo = await levantar(e);
    expect((await post(`${segundo.url}/v1/join`, { codigo, ...NUEVO })).status).toBe(201);
  });

  it("con otro pepper y ACEPTAR_PEPPER_NUEVO arranca, avisa y el código de antes ya no sirve", async () => {
    const e = entorno(PEPPER_A);
    const primero = await levantar(e);
    const alta = (await (await post(`${primero.url}/v1/trips`, VIAJE)).json()) as { trip_id: string; token: string };
    const { codigo } = (await (await post(`${primero.url}/v1/trips/${alta.trip_id}/invitations`, {}, { authorization: `Bearer ${alta.token}` })).json()) as { codigo: string };
    await primero.servidor.detener();
    writeFileSync(e.archivoPepper, PEPPER_B);
    const registro = new RegistroDeMemoria();
    const segundo = await levantar(e, { aceptarPepperNuevo: true }, registro);
    expect(registro.entradas.some((x) => x.evento === "pepper_registrado")).toBe(false);
    expect(registro.entradas.filter((x) => x.evento === "pepper_reemplazado").map((x) => [x.nivel, x.campos])).toEqual([["warn", { pendientes_borrados: 1, intentos_borrados: 0 }]]);
    const r = await post(`${segundo.url}/v1/join`, { codigo, ...NUEVO });
    expect(r.status).toBe(400);
    expect(((await r.json()) as { error: { codigo: string } }).error.codigo).toBe("codigo_invalido");
    expect((await post(`${segundo.url}/v1/trips/${alta.trip_id}/invitations`, {}, { authorization: `Bearer ${alta.token}` })).status).toBe(201);
  });

  it("sin la opción de registro arma el suyo (pino) con el nivel configurado y escribe en el destino que se le da", async () => {
    const lineas: string[] = [];
    const destino = { write: (l: string) => void lineas.push(l) };
    const e = entorno();
    const servidor = await arrancar(configuracion(e, { nivelDeLog: "info", enlacesDeApp: ENLACES_DE_PRUEBA }), { destino });
    servidores.push(servidor);
    expect((await fetch(`http://127.0.0.1:${servidor.puerto}/healthz`)).status).toBe(200);
    const inicio = JSON.parse(lineas.find((l) => l.includes("servidor_iniciado")) ?? "{}") as Record<string, unknown>;
    expect(inicio).toMatchObject({ evento: "servidor_iniciado", nivel: "info", puerto: servidor.puerto });

    const otro = entorno();
    const callado: string[] = [];
    const sirviendo = await arrancar(configuracion(otro, { nivelDeLog: "warn", enlacesDeApp: ENLACES_DE_PRUEBA }), { destino: { write: (l: string) => void callado.push(l) } });
    servidores.push(sirviendo);
    await fetch(`http://127.0.0.1:${sirviendo.puerto}/healthz`);
    expect(callado).toEqual([]); // el arranque y los pedidos son info: con warn no se escribe nada
  });
});

describe("lo que impide arrancar sale con un mensaje claro y sin dejar nada abierto", () => {
  const falla = async (e: ReturnType<typeof entorno>, extra: Partial<Configuracion> = {}) => {
    try {
      await arrancar(configuracion(e, extra), { registro: new RegistroDeMemoria() });
    } catch (error) {
      return error as Error;
    }
    throw new Error("debía fallar");
  };

  it("una carpeta de datos que no existe o que es un archivo", async () => {
    const e = entorno(PEPPER_A, false);
    const noExiste = await falla(e);
    expect(noExiste).toBeInstanceOf(ErrorDeConfiguracion);
    expect(noExiste.message).toBe(`DATA_DIR no es una carpeta que exista (${e.datos})`);
    writeFileSync(join(e.dir, "marca"), "");
    const archivo = await falla(e, { dirDatos: join(e.dir, "marca") });
    expect(archivo.message).toContain("DATA_DIR no es una carpeta que exista");
  });

  it("una carpeta de adjuntos que no existe o que es un archivo", async () => {
    const e = entorno();
    const noExiste = await falla(e, { dirAdjuntos: join(e.dir, "no-existe") });
    expect(noExiste).toBeInstanceOf(ErrorDeConfiguracion);
    expect(noExiste.message).toBe(`ADJUNTOS_DIR no es una carpeta que exista (${join(e.dir, "no-existe")})`);
    writeFileSync(join(e.dir, "marca"), "");
    expect((await falla(e, { dirAdjuntos: join(e.dir, "marca") })).message).toContain("ADJUNTOS_DIR no es una carpeta que exista");
  });

  it.skipIf(process.getuid?.() === 0)("una carpeta de adjuntos que no se puede escribir falla con un mensaje claro", async () => {
    const e = entorno();
    chmodSync(e.adjuntos, 0o500);
    try {
      const error = await falla(e);
      expect(error).toBeInstanceOf(ErrorDeConfiguracion);
      expect(error.message).toBe(`ADJUNTOS_DIR no se puede escribir (${e.adjuntos})`);
    } finally {
      chmodSync(e.adjuntos, 0o700);
    }
  });

  it.skipIf(process.getuid?.() === 0)("una carpeta de datos que no se puede escribir falla con un mensaje claro", async () => {
    const e = entorno();
    chmodSync(e.datos, 0o500);
    try {
      const error = await falla(e);
      expect(error).toBeInstanceOf(ErrorDeConfiguracion);
      expect(error.message).toBe(`DATA_DIR no se puede escribir (${e.datos})`);
    } finally {
      chmodSync(e.datos, 0o700);
    }
  });

  it("un archivo de pepper que no existe, y uno demasiado corto (31 bytes no, 32 sí, con saltos de línea alrededor)", async () => {
    const e = entorno();
    const sin = await falla(e, { archivoPepper: join(e.dir, "no-existe.txt") });
    expect(sin).toBeInstanceOf(ErrorDeConfiguracion);
    expect(sin.message).toMatch(/^no se puede leer el archivo del pepper \(.*no-existe\.txt\): ENOENT$/);
    writeFileSync(e.archivoPepper, "x".repeat(31));
    const corto = await falla(e);
    expect(corto).toBeInstanceOf(ErrorDeConfiguracion);
    expect(corto.message).toContain("el archivo del pepper no sirve");
    expect(corto.message).toContain("al menos 32 bytes");
    writeFileSync(e.archivoPepper, `\n  ${"x".repeat(32)}\n`);
    servidores.push(await arrancar(configuracion(e), { registro: new RegistroDeMemoria() }));
  });

  it("el mensaje de un pepper malo nunca incluye su contenido", async () => {
    const e = entorno("secreto-corto-ABC");
    const error = await falla(e);
    expect(error.message).not.toContain("secreto-corto-ABC");
  });

  it("un puerto ocupado: falla con EADDRINUSE y el primer servidor sigue sirviendo", async () => {
    const e = entorno();
    const primero = await levantar(e);
    const otro = entorno();
    const espia = vi.spyOn(globalThis, "clearInterval");
    let error: NodeJS.ErrnoException;
    try {
      error = (await falla(otro, { puerto: primero.servidor.puerto })) as NodeJS.ErrnoException;
      expect(espia).toHaveBeenCalledTimes(4); // canceló los cuatro temporizadores que había creado
    } finally {
      espia.mockRestore();
    }
    expect(error.code).toBe("EADDRINUSE");
    expect((await fetch(`${primero.url}/healthz`)).status).toBe(200);
    // el que no pudo arrancar canceló sus temporizadores y cerró su base
    expect(existsSync(join(otro.datos, `${NOMBRE_DE_LA_BASE}-wal`))).toBe(false);
    // la base del que no pudo arrancar quedó cerrada: se puede volver a arrancar sobre la misma carpeta
    servidores.push(await arrancar(configuracion(otro), { registro: new RegistroDeMemoria() }));
  });
});

describe("iniciarMantenimiento", () => {
  it("programa cada 10 minutos y devuelve cómo detenerlo", () => {
    expect(CADA_DIEZ_MINUTOS_MS).toBe(600_000);
    let cadaMs = 0;
    const cancelados: unknown[] = [];
    const t = {};
    const detener = iniciarMantenimiento({ servicio: { mantenimiento: () => 0 }, registro: new RegistroDeMemoria(), periodo: { programar: (_a, ms) => ((cadaMs = ms), t), cancelar: (x) => cancelados.push(x) } });
    expect(cadaMs).toBe(600_000);
    detener();
    expect(cancelados).toEqual([t]);
  });

  it("borra de verdad los intentos viejos y lo registra: info si borró algo, debug si no", async () => {
    const e = entornoApi();
    let accion: (() => void) | undefined;
    const registro = new RegistroDeMemoria();
    iniciarMantenimiento({ servicio: e.servicio, registro, periodo: { programar: (a) => ((accion = a), {}) } });
    for (let i = 0; i < 3; i++) await e.unirse("ABCDEFGH");
    accion!();
    expect(registro.entradas.at(-1)).toMatchObject({ nivel: "debug", evento: "mantenimiento", campos: { intentos_borrados: 0 } }); // todavía están en la ventana
    e.reloj.ahora += 16 * 60 * 1000;
    accion!();
    expect(registro.entradas.at(-1)).toMatchObject({ nivel: "info", evento: "mantenimiento", campos: { intentos_borrados: 3 } });
    expect(e.db.prepare("SELECT COUNT(*) AS n FROM join_attempt").get()).toEqual({ n: 0 });
  });

  it("un fallo del mantenimiento no tumba el proceso: se registra como error con el error limpio", () => {
    let accion: (() => void) | undefined;
    const registro = new RegistroDeMemoria();
    iniciarMantenimiento({
      servicio: { mantenimiento: () => { throw new Error("falló token=SECRETO-XYZ"); } },
      registro,
      periodo: { programar: (a) => ((accion = a), {}) },
    });
    expect(() => accion!()).not.toThrow();
    const entrada = registro.entradas.find((x) => x.evento === "mantenimiento_fallo");
    expect(entrada?.nivel).toBe("error");
    expect((entrada?.campos.err as { message: string }).message).toBe("falló token=[oculto]");
    expect(JSON.stringify(registro.entradas)).not.toContain("SECRETO-XYZ");
  });
});
