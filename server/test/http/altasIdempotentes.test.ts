import { describe, expect, it } from "vitest";
import { VIGENCIA_DEL_ALTA_MS } from "../../src/dominio/identidad/servicioIdentidad.js";
import { entornoApi, NUEVO, VIAJE, type Alta } from "../ayudas/entornoApi.js";

const CLAVE = "A".repeat(42) + "1";
const OTRA = "B".repeat(42) + "2";
const con = (clave: string) => ({ "idempotency-key": clave });
const codigoDe = (r: { json: () => unknown }) => (r.json() as { error: { codigo: string } }).error.codigo;

function entorno() {
  const e = entornoApi();
  const crear = (clave?: string, cuerpo: object = VIAJE) => e.app.inject({ method: "POST", url: "/v1/trips", headers: clave === undefined ? {} : con(clave), payload: cuerpo });
  const viajes = () => (e.db.prepare("SELECT COUNT(DISTINCT trip_id) AS n FROM device").get() as { n: number }).n;
  const dispositivos = () => (e.db.prepare("SELECT COUNT(*) AS n FROM device").get() as { n: number }).n;
  return { ...e, crear, viajes, dispositivos };
}

describe("crear un viaje con clave de idempotencia", () => {
  it("repetir el pedido devuelve la misma alta, con el mismo token, sin crear otro viaje", async () => {
    const e = entorno();
    const primera = await e.crear(CLAVE);
    const segunda = await e.crear(CLAVE);
    expect([primera.statusCode, segunda.statusCode]).toEqual([201, 201]);
    expect(segunda.json()).toEqual(primera.json());
    expect(e.viajes()).toBe(1);
    const alta = primera.json<Alta>();
    expect(alta.token).toMatch(/^[A-Za-z0-9_-]{43}$/);
    const familia = await e.app.inject({ method: "GET", url: `/v1/trips/${alta.trip_id}/familia`, headers: e.con(alta.token) });
    expect(familia.statusCode).toBe(200);
  });

  it("con otra clave, o sin clave, es otro viaje", async () => {
    const e = entorno();
    const a = (await e.crear(CLAVE)).json<Alta>();
    const b = (await e.crear(OTRA)).json<Alta>();
    const c = (await e.crear()).json<Alta>();
    const d = (await e.crear()).json<Alta>();
    expect(new Set([a.token, b.token, c.token, d.token]).size).toBe(4);
    expect(e.viajes()).toBe(4);
  });

  it("la misma clave con otro pedido se rechaza", async () => {
    const e = entorno();
    await e.crear(CLAVE);
    for (const cambio of [{ nombre: "Otro" }, { apodo: "Otro" }, { nombre_dispositivo: "Otro" }, { monedas: [{ codigo: "PYG", decimales: 0, simbolo: "₲" }] }, { fecha_fin: "2027-03-01" }]) {
      const r = await e.crear(CLAVE, { ...VIAJE, ...cambio });
      expect([r.statusCode, codigoDe(r)]).toEqual([422, "clave_reutilizada"]);
    }
    expect(e.viajes()).toBe(1);
  });

  it("una clave mal formada se rechaza sin crear nada", async () => {
    const e = entorno();
    for (const mala of ["", "corta", "A".repeat(44), "A".repeat(42) + "+"]) {
      const r = await e.crear(mala);
      expect([r.statusCode, codigoDe(r)]).toEqual([400, "formato_invalido"]);
    }
    expect(e.viajes()).toBe(0);
  });

  it("vale 24 horas: después la clave no devuelve nada guardado", async () => {
    const e = entorno();
    const a = (await e.crear(CLAVE)).json<Alta>();
    e.reloj.ahora += VIGENCIA_DEL_ALTA_MS - 1;
    expect((await e.crear(CLAVE)).json<Alta>().trip_id).toBe(a.trip_id);
    e.reloj.ahora += 1;
    const r = await e.crear(CLAVE);
    expect([r.statusCode, codigoDe(r)]).toEqual([422, "clave_reutilizada"]);
    expect(e.viajes()).toBe(1);
  });

  it("no se vuelve a entregar el token de un dispositivo revocado", async () => {
    const e = entorno();
    const a = (await e.crear(CLAVE)).json<Alta>();
    e.identidad.revocar(a.device_id, e.reloj.ahora);
    const r = await e.crear(CLAVE);
    expect([r.statusCode, codigoDe(r)]).toEqual([401, "dispositivo_revocado"]);
  });

  it("ni la clave ni el token quedan guardados en claro", async () => {
    const e = entorno();
    const a = (await e.crear(CLAVE)).json<Alta>();
    const guardado = JSON.stringify([e.db.prepare("SELECT * FROM alta_idempotente").all(), e.db.prepare("SELECT * FROM device").all()]);
    expect(guardado).not.toContain(CLAVE);
    expect(guardado).not.toContain(a.token);
    expect(JSON.stringify(e.registro)).not.toContain(CLAVE);
  });
});

describe("limpieza y reemplazos", () => {
  it("el mantenimiento borra las altas vencidas aunque no llegue otro pedido con clave", async () => {
    const e = entorno();
    await e.crear(CLAVE);
    const guardadas = () => (e.db.prepare("SELECT COUNT(*) AS n FROM alta_idempotente").get() as { n: number }).n;
    e.reloj.ahora += VIGENCIA_DEL_ALTA_MS - 1;
    e.servicio.mantenimiento();
    expect(guardadas()).toBe(1);
    e.reloj.ahora += 1;
    e.servicio.mantenimiento();
    expect(guardadas()).toBe(0);
  });

  it("repetir un reemplazo devuelve la misma alta y no revoca de nuevo al que acaba de entrar", async () => {
    const e = entorno();
    const org = await e.crearViaje();
    const ana = await e.sumar(org);
    const { cuerpo } = await e.invitar(org.token, org.trip_id, { reemplaza_member_id: ana.member_id });
    const sinPerfil = { codigo: cuerpo.codigo, nombre_dispositivo: "Nuevo de Ana" };
    const pedir = () => e.app.inject({ method: "POST", url: "/v1/join", headers: con(CLAVE), payload: sinPerfil });
    const primera = await pedir();
    expect((await pedir()).json()).toEqual(primera.json());
    expect(e.identidad.dispositivo(primera.json<Alta>().device_id)?.revocadoEn).toBeNull();
    expect(e.identidad.dispositivo(ana.device_id)?.revocadoEn).not.toBeNull();
    expect(e.dispositivos()).toBe(3);
  });
});

describe("unirse con clave de idempotencia", () => {
  async function conCodigo() {
    const e = entorno();
    const org = await e.crearViaje();
    const { cuerpo } = await e.invitar(org.token, org.trip_id);
    return { e, org, codigo: cuerpo.codigo };
  }

  it("repetir devuelve la misma alta: el código no se gasta dos veces ni aparece un integrante de más", async () => {
    const { e, codigo } = await conCodigo();
    const primera = await e.unirse(codigo, NUEVO, con(CLAVE));
    const segunda = await e.unirse(codigo, NUEVO, con(CLAVE));
    expect([primera.statusCode, segunda.statusCode]).toEqual([201, 201]);
    expect(segunda.json()).toEqual(primera.json());
    expect(e.dispositivos()).toBe(2);
    // el código escrito de otra forma es el mismo pedido
    expect((await e.unirse(` ${codigo.toLowerCase()} `, NUEVO, con(CLAVE))).json()).toEqual(primera.json());
    // y sin la clave el código sigue usado
    expect(codigoDe(await e.unirse(codigo))).toBe("codigo_invalido");
  });

  it("repetir no cuenta como intento: sirve aun con la red bloqueada por fallos", async () => {
    const { e, codigo } = await conCodigo();
    const primera = await e.unirse(codigo, NUEVO, con(CLAVE));
    for (let i = 0; i < 5; i++) await e.unirse("ZZZZZZZZ");
    expect(codigoDe(await e.unirse("ZZZZZZZZ"))).toBe("demasiados_intentos");
    expect((await e.unirse(codigo, NUEVO, con(CLAVE))).json()).toEqual(primera.json());
  });

  it("la misma clave con otro código u otros datos se rechaza, y un pedido fallido no la gasta", async () => {
    const { e, codigo } = await conCodigo();
    expect(codigoDe(await e.unirse("ZZZZZZZZ", NUEVO, con(CLAVE)))).toBe("codigo_invalido");
    expect((await e.unirse(codigo, NUEVO, con(CLAVE))).statusCode).toBe(201);
    expect(codigoDe(await e.unirse("ZZZZZZZZ", NUEVO, con(CLAVE)))).toBe("clave_reutilizada");
    expect(codigoDe(await e.unirse(codigo, { ...NUEVO, apodo: "Otra" }, con(CLAVE)))).toBe("clave_reutilizada");
  });

  it("la clave de crear no sirve para unirse", async () => {
    const e = entorno();
    const org = (await e.crear(CLAVE)).json<Alta>();
    const { cuerpo } = await e.invitar(org.token, org.trip_id);
    expect(codigoDe(await e.unirse(cuerpo.codigo, NUEVO, con(CLAVE)))).toBe("clave_reutilizada");
  });
});
