import { afterEach, describe, expect, it } from "vitest";
import { InterruptorSqlite, PersonasSqlite } from "../../../src/almacen/asistente/asistenteSqlite.js";
import { RegistroDeHerramientas } from "../../../src/dominio/asistente/herramientas/registro.js";
import { HERRAMIENTAS_DE_VIAJES } from "../../../src/dominio/asistente/herramientas/viajes.js";
import { personaDe } from "../../../src/dominio/asistente/persona.js";
import { ClienteDeMentira } from "../../ayudas/clienteDeMentira.js";
import { entornoApi } from "../../ayudas/entornoApi.js";
import { vista } from "../../ayudas/vistaDeMentira.js";

const SECRETO = "secreto-de-herramientas-0123456789";
const PERSONA_A = personaDe("A".repeat(43));
const PERSONA_B = personaDe("B".repeat(43));
const RUTA = "/interno/asistente/herramientas";

const abiertos: { close(): Promise<unknown> }[] = [];
afterEach(async () => {
  for (const a of abiertos.splice(0)) await a.close();
});

function montar(activo = true) {
  const e = entornoApi({
    asistente: (db) => {
      const interruptor = new InterruptorSqlite(db);
      interruptor.fijar(activo);
      const personas = new PersonasSqlite(db);
      return {
        personas,
        interruptor,
        cliente: new ClienteDeMentira(),
        publicar: async () => true,
        ahora: () => Date.parse("2027-02-18T15:00:00-03:00"),
        interno: {
          secreto: SECRETO,
          herramientas: new RegistroDeHerramientas(HERRAMIENTAS_DE_VIAJES),
          personas,
          interruptor,
          ahora: () => Date.parse("2027-02-18T15:00:00-03:00"),
          // el viaje de cada pedido, con el nombre que se le puso al crearlo
          lector: { vista: (id) => (nombres.has(id) ? vista({ id, nombre: nombres.get(id)! }) : null), detalle: () => null, operacionesDelGasto: () => [] },
        },
      };
    },
  });
  abiertos.push(e.app);
  const nombres = new Map<string, string>();
  const personas = new PersonasSqlite(e.db);
  /** Un viaje de la persona: se crea, se liga su dispositivo y se le pone nombre. */
  async function viajeDe(persona: string, nombre: string) {
    const alta = await e.crearViaje();
    personas.ligar(alta.device_id, persona, 1);
    nombres.set(alta.trip_id, nombre);
    return alta;
  }
  const llamar = (cuerpo: unknown, cabeceras: Record<string, string> = { authorization: `Bearer ${SECRETO}` }) =>
    e.app.inject({ method: "POST", url: RUTA, headers: cabeceras, payload: cuerpo as object });
  const herramienta = (usuario: string, nombre: string, parametros: object = {}) => llamar({ usuario, id_turno: "t1", id_llamada: "c1", herramienta: nombre, parametros });
  return { ...e, personas, viajeDe, llamar, herramienta };
}

describe("ruta interna: el secreto", () => {
  it.each<[string, Record<string, string>]>([
    ["sin cabecera", {}],
    ["con otro esquema", { authorization: `Basic ${SECRETO}` }],
    ["con un secreto equivocado", { authorization: "Bearer otro-secreto-de-herramientas-01234" }],
    ["con uno del mismo largo", { authorization: `Bearer ${SECRETO.replace("0123456789", "9876543210")}` }],
    ["con uno más corto", { authorization: `Bearer ${SECRETO.slice(0, -1)}` }],
    ["con uno más largo", { authorization: `Bearer ${SECRETO}x` }],
    ["vacío", { authorization: "Bearer " }],
    ["con el de un dispositivo", { authorization: "Bearer token-de-un-celular" }],
  ])("%s da 401 y no ejecuta nada", async (_caso, cabeceras) => {
    const e = montar();
    const r = await e.llamar({ usuario: PERSONA_A, herramienta: "listar_viajes" }, cabeceras);
    expect(r.statusCode).toBe(401);
    expect(r.body).not.toContain(SECRETO);
    expect(e.registro.entradas.some((x) => x.evento === "asistente_herramienta")).toBe(false);
  });

  it("el secreto se comprueba antes de mirar el cuerpo: un cuerpo roto sin secreto también da 401", async () => {
    const e = montar();
    expect((await e.llamar({ cualquier: "cosa" }, {})).statusCode).toBe(401);
  });

  it("con el secreto bueno y la herramienta pedida, responde 200 con el resultado", async () => {
    const e = montar();
    await e.viajeDe(PERSONA_A, "Brasil 2027");
    const r = await e.herramienta(PERSONA_A, "listar_viajes");
    expect(r.statusCode).toBe(200);
    expect((r.json() as { resultado: { viajes: { nombre: string }[] } }).resultado.viajes.map((v) => v.nombre)).toEqual(["Brasil 2027"]);
  });
});

describe("ruta interna: el pedido", () => {
  it.each<[string, unknown]>([
    ["sin usuario", { herramienta: "listar_viajes" }],
    ["sin herramienta", { usuario: PERSONA_A }],
    ["con un usuario larguísimo", { usuario: "a".repeat(201), herramienta: "listar_viajes" }],
    ["con una herramienta larguísima", { usuario: PERSONA_A, herramienta: "a".repeat(101) }],
  ])("un pedido %s da 400", async (_caso, cuerpo) => {
    expect((await montar().llamar(cuerpo)).statusCode).toBe(400);
  });

  it("los parámetros que no son un objeto no hacen fallar la llamada: sin parámetros (null) se toma como vacío y lo demás es un error que el asistente puede leer", async () => {
    const e = montar();
    expect((await e.llamar({ usuario: PERSONA_A, herramienta: "listar_viajes", parametros: null })).json()).toHaveProperty("resultado");
    for (const raro of ["x", 5, ["a"], true]) {
      const r = await e.llamar({ usuario: PERSONA_A, herramienta: "listar_viajes", parametros: raro });
      expect([r.statusCode, r.json()], JSON.stringify(raro)).toEqual([200, { error: "Los parámetros tienen que ser un objeto." }]);
    }
  });

  it("un cuerpo enorme se corta con 413 antes de leerlo", async () => {
    expect((await montar().llamar({ usuario: PERSONA_A, herramienta: "x", parametros: { n: "x".repeat(20_000) } })).statusCode).toBe(413);
  });

  it("acepta campos de más: el servicio puede sumar datos al pedido", async () => {
    const e = montar();
    expect((await e.llamar({ usuario: PERSONA_A, herramienta: "listar_viajes", nuevo: 1, id_turno: "t", id_llamada: "c" })).statusCode).toBe(200);
  });

  it("los problemas del pedido del asistente salen como error normal, con 200, para que pueda corregirse", async () => {
    const e = montar();
    expect((await e.herramienta(PERSONA_A, "no_existe")).json()).toEqual({ error: expect.stringContaining("No existe la herramienta no_existe") });
    expect((await e.herramienta(PERSONA_A, "plan_del_viaje", {})).json()).toEqual({ error: expect.stringContaining("viaje: falta") });
    expect((await e.herramienta("no-es-una-persona", "listar_viajes")).json()).toEqual({ error: "No se pudo identificar a la persona." });
    expect((await e.herramienta(PERSONA_A.toUpperCase(), "listar_viajes")).json()).toEqual({ error: "No se pudo identificar a la persona." });
  });

  it("con el asistente apagado, las herramientas no responden datos", async () => {
    const e = montar(false);
    await e.viajeDe(PERSONA_A, "Brasil 2027");
    expect((await e.herramienta(PERSONA_A, "listar_viajes")).json()).toEqual({ error: "El asistente está apagado." });
  });
});

describe("ruta interna: solo por la red interna", () => {
  // nginx agrega estas cabeceras a todo lo que reenvía: si la ruta llegara a publicarse por error, no se atiende aunque el secreto sea el bueno
  it.each(["x-real-ip", "x-forwarded-for", "cf-connecting-ip", "x-forwarded-host", "forwarded"])("un pedido con la cabecera %s da 404 aunque tenga el secreto", async (cabecera) => {
    const e = montar();
    await e.viajeDe(PERSONA_A, "Brasil 2027");
    const r = await e.llamar({ usuario: PERSONA_A, herramienta: "listar_viajes" }, { authorization: `Bearer ${SECRETO}`, [cabecera]: "203.0.113.9" });
    expect(r.statusCode).toBe(404);
    expect(r.body).not.toContain("Brasil");
    expect(e.registro.entradas.some((x) => x.evento === "asistente_herramienta")).toBe(false);
  });

  it("sin esas cabeceras, el pedido normal del servicio de atrás se atiende", async () => {
    const e = montar();
    expect((await e.herramienta(PERSONA_A, "listar_viajes")).statusCode).toBe(200);
  });
});

describe("ruta interna: cada persona ve solo lo suyo", () => {
  it("dos personas, dos listas", async () => {
    const e = montar();
    await e.viajeDe(PERSONA_A, "Viaje de A");
    await e.viajeDe(PERSONA_B, "Viaje de B");
    const nombres = async (p: string) => ((await e.herramienta(p, "listar_viajes")).json() as { resultado: { viajes: { nombre: string }[] } }).resultado.viajes.map((v) => v.nombre);
    expect(await nombres(PERSONA_A)).toEqual(["Viaje de A"]);
    expect(await nombres(PERSONA_B)).toEqual(["Viaje de B"]);
  });

  it("una persona con un dispositivo en cada viaje los ve a todos", async () => {
    const e = montar();
    await e.viajeDe(PERSONA_A, "Brasil");
    await e.viajeDe(PERSONA_A, "Bariloche");
    const r = (await e.herramienta(PERSONA_A, "listar_viajes")).json() as { resultado: { viajes: unknown[] } };
    expect(r.resultado.viajes).toHaveLength(2);
  });

  it("no puede pedir el viaje de otra persona aunque sepa su id: es el mismo error que si no existiera", async () => {
    const e = montar();
    await e.viajeDe(PERSONA_A, "Viaje de A");
    const ajeno = await e.viajeDe(PERSONA_B, "Viaje de B");
    const delOtro = (await e.herramienta(PERSONA_A, "plan_del_viaje", { viaje: ajeno.trip_id })).json();
    const inexistente = (await e.herramienta(PERSONA_A, "plan_del_viaje", { viaje: "00000000-0000-0000-0000-000000000000" })).json();
    expect(delOtro).toEqual(inexistente);
    expect(JSON.stringify(delOtro)).not.toContain("Viaje de B");
  });

  it("un dispositivo revocado deja de dar acceso a su viaje", async () => {
    const e = montar();
    const alta = await e.viajeDe(PERSONA_A, "Brasil");
    e.identidad.revocar(alta.device_id, 9999);
    expect(((await e.herramienta(PERSONA_A, "listar_viajes")).json() as { resultado: { viajes: unknown[] } }).resultado.viajes).toEqual([]);
  });

  it("una persona sin viajes recibe la lista vacía con su aviso", async () => {
    expect((await montar().herramienta(PERSONA_A, "listar_viajes")).json()).toEqual({ resultado: { total_encontrados: 0, mostrados: 0, pagina: 1, hay_mas: false, viajes: [], aviso: "La persona todavía no tiene viajes." } });
  });
});

describe("ruta interna: el registro", () => {
  it("anota la herramienta y cómo salió, nunca los parámetros, la persona ni el resultado", async () => {
    const e = montar();
    const alta = await e.viajeDe(PERSONA_A, "Nombre-privado-del-viaje");
    await e.herramienta(PERSONA_A, "plan_del_viaje", { viaje: alta.trip_id });
    await e.herramienta(PERSONA_A, "plan_del_viaje", { viaje: "id-de-prueba-raro" });
    const entradas = e.registro.entradas.filter((x) => x.evento === "asistente_herramienta");
    expect(entradas.map((x) => [x.campos["herramienta"], x.campos["resultado"]])).toEqual([["plan_del_viaje", "ok"], ["plan_del_viaje", "error"]]);
    const log = JSON.stringify(e.registro.entradas);
    for (const privado of ["Nombre-privado-del-viaje", "id-de-prueba-raro", PERSONA_A, alta.trip_id]) expect(log).not.toContain(privado);
  });

  it("un nombre de herramienta inventado no entra al registro tal cual", async () => {
    const e = montar();
    await e.herramienta(PERSONA_A, "x\nINYECCION {\"nivel\":\"error\"}");
    const entrada = e.registro.entradas.find((x) => x.evento === "asistente_herramienta");
    expect(entrada?.campos["herramienta"]).toBe("desconocida");
    expect(JSON.stringify(e.registro.entradas)).not.toContain("INYECCION");
  });
});
