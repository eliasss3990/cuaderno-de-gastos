import { afterEach, describe, expect, it } from "vitest";
import { InterruptorSqlite, PersonasSqlite } from "../../../src/almacen/asistente/asistenteSqlite.js";
import { ErrorDelAsistente, type EventoDeRespuesta } from "../../../src/dominio/asistente/cliente.js";
import { personaDe } from "../../../src/dominio/asistente/persona.js";
import { ClienteDeMentira } from "../../ayudas/clienteDeMentira.js";
import { entornoApi } from "../../ayudas/entornoApi.js";

const SECRETO_A = "A".repeat(43);
const SECRETO_B = "B".repeat(43);
const MENSAJE = { id_cliente: "m1", texto: "¿Cómo vamos?" };

const abiertos: { close(): Promise<unknown> }[] = [];
afterEach(async () => {
  for (const a of abiertos.splice(0)) await a.close();
});

function montar(opciones: { activo?: boolean; publicar?: () => Promise<boolean> } = {}) {
  const cliente = new ClienteDeMentira();
  const llamadasAPublicar = { n: 0 };
  const e = entornoApi({
    asistente: (db) => {
      const interruptor = new InterruptorSqlite(db);
      interruptor.fijar(opciones.activo ?? true);
      return {
        personas: new PersonasSqlite(db),
        interruptor,
        cliente,
        publicar: async () => {
          llamadasAPublicar.n += 1;
          return opciones.publicar === undefined ? true : opciones.publicar();
        },
        ahora: () => 5000,
      };
    },
  });
  abiertos.push(e.app);
  const pedir = (token: string, metodo: "GET" | "PUT" | "POST" | "DELETE", url: string, extra: { persona?: string | null; payload?: unknown } = {}) =>
    e.app.inject({
      method: metodo,
      url,
      headers: e.con(token, extra.persona === null ? {} : { "x-persona": extra.persona ?? SECRETO_A }),
      ...(extra.payload === undefined ? {} : { payload: extra.payload as object }),
    });
  /** Un POST de verdad por la red: la respuesta es un flujo que no se puede comprobar con `inject`. */
  let base: string | undefined;
  const enviar = async (token: string, cuerpo: unknown, cabeceras: Record<string, string> = { "x-persona": SECRETO_A }, senal?: AbortSignal) => {
    base ??= await e.app.listen({ port: 0, host: "127.0.0.1" });
    return fetch(`${base}/v1/asistente/mensajes`, { method: "POST", headers: { authorization: `Bearer ${token}`, "content-type": "application/json", ...cabeceras }, body: JSON.stringify(cuerpo), ...(senal === undefined ? {} : { signal: senal }) });
  };
  return { ...e, cliente, pedir, enviar, llamadasAPublicar, interruptor: new InterruptorSqlite(e.db), personas: new PersonasSqlite(e.db) };
}

describe("estado", () => {
  it("sin asistente configurado dice que no hay, sin error", async () => {
    const e = entornoApi();
    const { token } = await e.crearViaje();
    const r = await e.app.inject({ method: "GET", url: "/v1/asistente/estado", headers: e.con(token) });
    expect([r.statusCode, r.json()]).toEqual([200, { habilitado: false, persona_ligada: false }]);
  });

  it("apagado dice que no hay; encendido, que sí, y si el celular ya está ligado a esa persona", async () => {
    const e = montar({ activo: false });
    const { token } = await e.crearViaje();
    expect((await e.pedir(token, "GET", "/v1/asistente/estado")).json()).toEqual({ habilitado: false, persona_ligada: false });
    e.interruptor.fijar(true);
    expect((await e.pedir(token, "GET", "/v1/asistente/estado")).json()).toEqual({ habilitado: true, persona_ligada: false });
    await e.pedir(token, "PUT", "/v1/asistente/persona");
    expect((await e.pedir(token, "GET", "/v1/asistente/estado")).json()).toEqual({ habilitado: true, persona_ligada: true });
    // sin decir quién es, alcanza con que esté ligado a alguien; con otra persona, no es la suya
    expect((await e.pedir(token, "GET", "/v1/asistente/estado", { persona: null })).json()).toEqual({ habilitado: true, persona_ligada: true });
    expect((await e.pedir(token, "GET", "/v1/asistente/estado", { persona: SECRETO_B })).json()).toEqual({ habilitado: true, persona_ligada: false });
  });

  it("un secreto mal formado en el estado no es un error: simplemente no es una persona ligada", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    await e.pedir(token, "PUT", "/v1/asistente/persona");
    expect((await e.pedir(token, "GET", "/v1/asistente/estado", { persona: "corto" })).json()).toEqual({ habilitado: true, persona_ligada: true });
  });
});

describe("autenticación y habilitación", () => {
  const RUTAS: [string, string][] = [
    ["GET", "/v1/asistente/estado"],
    ["PUT", "/v1/asistente/persona"],
    ["GET", "/v1/asistente/mensajes"],
    ["POST", "/v1/asistente/mensajes"],
    ["DELETE", "/v1/asistente/chat"],
  ];

  it.each(RUTAS)("%s %s sin token da 401", async (metodo, url) => {
    const e = montar();
    const r = await e.app.inject({ method: metodo as "GET", url, headers: { "x-persona": SECRETO_A }, ...(metodo === "POST" ? { payload: MENSAJE } : {}) });
    expect(r.statusCode).toBe(401);
  });

  it("con el token de un dispositivo revocado da 401", async () => {
    const e = montar();
    const { token, device_id } = await e.crearViaje();
    e.identidad.revocar(device_id, 9999);
    expect((await e.pedir(token, "PUT", "/v1/asistente/persona")).statusCode).toBe(401);
  });

  it.each(RUTAS.slice(1))("%s %s con el asistente apagado da 404 asistente_deshabilitado", async (metodo, url) => {
    const e = montar({ activo: false });
    const { token } = await e.crearViaje();
    const r = await e.pedir(token, metodo as "GET", url, metodo === "POST" ? { payload: MENSAJE } : {});
    expect([r.statusCode, r.json().error.codigo]).toEqual([404, "asistente_deshabilitado"]);
    expect(e.cliente.enviados).toEqual([]);
  });

  it("sin configuración, las demás rutas no existen", async () => {
    const e = entornoApi();
    const { token } = await e.crearViaje();
    const r = await e.app.inject({ method: "PUT", url: "/v1/asistente/persona", headers: e.con(token, { "x-persona": SECRETO_A }) });
    expect(r.statusCode).toBe(404);
  });
});

describe("la persona", () => {
  it("sin la cabecera o con una que no es un secreto, da 400 persona_invalida y no llama a nadie", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    for (const persona of [null, "corto", "A".repeat(44), `${"A".repeat(42)} `]) {
      const r = await e.pedir(token, "PUT", "/v1/asistente/persona", { persona });
      expect([persona, r.statusCode, r.json().error.codigo]).toEqual([persona, 400, "persona_invalida"]);
    }
    expect(e.personas.personaDe((await e.identidad.dispositivosDelViaje((await e.crearViaje()).trip_id))[0]!.deviceId)).toBeUndefined();
  });

  it("liga el dispositivo la primera vez, y repetir da lo mismo", async () => {
    const e = montar();
    const { token, device_id } = await e.crearViaje();
    expect((await e.pedir(token, "PUT", "/v1/asistente/persona")).statusCode).toBe(204);
    expect((await e.pedir(token, "PUT", "/v1/asistente/persona")).statusCode).toBe(204);
    expect(e.personas.personaDe(device_id)).toBe(personaDe(SECRETO_A));
  });

  it("un dispositivo ya ligado a otra persona se rechaza con 409 persona_distinta y no cambia", async () => {
    const e = montar();
    const { token, device_id } = await e.crearViaje();
    await e.pedir(token, "PUT", "/v1/asistente/persona", { persona: SECRETO_A });
    const r = await e.pedir(token, "PUT", "/v1/asistente/persona", { persona: SECRETO_B });
    expect([r.statusCode, r.json().error.codigo]).toEqual([409, "persona_distinta"]);
    expect(e.personas.personaDe(device_id)).toBe(personaDe(SECRETO_A));
    const m = await e.pedir(token, "POST", "/v1/asistente/mensajes", { persona: SECRETO_B, payload: MENSAJE });
    expect(m.statusCode).toBe(409);
    expect(e.cliente.enviados).toEqual([]);
  });

  it("los viajes de una misma persona quedan ligados cada uno con su dispositivo", async () => {
    const e = montar();
    const uno = await e.crearViaje();
    const otro = await e.crearViaje();
    await e.pedir(uno.token, "PUT", "/v1/asistente/persona");
    await e.pedir(otro.token, "PUT", "/v1/asistente/persona");
    expect(e.personas.dispositivosActivosDe(personaDe(SECRETO_A)).map((d) => d.tripId).sort()).toEqual([uno.trip_id, otro.trip_id].sort());
  });
});

describe("mandar un mensaje", () => {
  const sse = (...eventos: string[]) => eventos.join("");
  const TEXTO = (p: string) => `event: texto\ndata: ${JSON.stringify({ parte: p })}\n\n`;

  it("reenvía la respuesta como SSE, con la huella de la persona y nunca su secreto", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [[{ tipo: "texto", parte: "Hola " }, { tipo: "herramienta", nombre: "total_gastado" }, { tipo: "texto", parte: "mundo" }, { tipo: "fin", orden: 4 }]];
    const r = await e.enviar(token, { ...MENSAJE, datos: { integrante: "Ana" } });
    expect(r.status).toBe(200);
    expect(r.headers.get("content-type")).toBe("text/event-stream");
    expect(r.headers.get("x-accel-buffering")).toBe("no");
    expect(await r.text()).toBe(sse(TEXTO("Hola "), 'event: herramienta\ndata: {"nombre":"total_gastado"}\n\n', TEXTO("mundo"), 'event: fin\ndata: {"orden":4}\n\n'));
    const [enviado] = e.cliente.enviados;
    expect(enviado?.persona).toBe(personaDe(SECRETO_A));
    expect(enviado?.persona).not.toContain(SECRETO_A);
    expect(enviado?.mensaje).toEqual({ ...MENSAJE, datos: { integrante: "Ana" } });
  });

  it("los latidos del servicio llegan al celular y un error del servicio termina la respuesta con su código", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [[{ tipo: "latido" }, { tipo: "texto", parte: "a" }, { tipo: "error", codigo: "asistente_saturado" }, { tipo: "texto", parte: "nunca" }]];
    expect(await (await e.enviar(token, MENSAJE)).text()).toBe(`:\n\n${TEXTO("a")}event: error\ndata: {"codigo":"asistente_saturado"}\n\n`);
  });

  it("si el flujo del servicio se rompe a mitad, el celular recibe un error y la conexión termina", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [
      () =>
        (async function* (): AsyncGenerator<EventoDeRespuesta> {
          yield { tipo: "texto", parte: "a" };
          throw new Error("se cortó");
        })(),
    ];
    expect(await (await e.enviar(token, MENSAJE)).text()).toBe(`${TEXTO("a")}event: error\ndata: {"codigo":"asistente_no_disponible"}\n\n`);
  });

  it("liga el dispositivo si todavía no lo estaba", async () => {
    const e = montar();
    const { token, device_id } = await e.crearViaje();
    await e.enviar(token, MENSAJE);
    expect(e.personas.personaDe(device_id)).toBe(personaDe(SECRETO_A));
  });

  it.each<[string, unknown]>([
    ["sin id_cliente", { texto: "hola" }],
    ["sin texto", { id_cliente: "m1" }],
    ["con un campo de más", { ...MENSAJE, extra: 1 }],
    ["con un id_cliente con espacios", { ...MENSAJE, id_cliente: "a b" }],
    ["con un id_cliente larguísimo", { ...MENSAJE, id_cliente: "a".repeat(101) }],
    ["con el texto vacío", { ...MENSAJE, texto: "" }],
    ["con el texto de solo espacios", { ...MENSAJE, texto: "  \n " }],
    ["con el texto de más de 2.000 caracteres", { ...MENSAJE, texto: "x".repeat(2001) }],
    ["con datos que no son un objeto", { ...MENSAJE, datos: "x" }],
    ["con datos demasiado largos", { ...MENSAJE, datos: { nota: "x".repeat(2001) } }],
    ["con el texto como número", { ...MENSAJE, texto: 5 }],
  ])("un mensaje %s da 400 y no llega al servicio", async (_caso, cuerpo) => {
    const e = montar();
    const { token } = await e.crearViaje();
    const r = await e.pedir(token, "POST", "/v1/asistente/mensajes", { payload: cuerpo });
    expect(r.statusCode).toBe(400);
    expect(e.cliente.enviados).toEqual([]);
  });

  it("acepta justo 2.000 caracteres y justo 2.000 de datos", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    const datos = { n: "x".repeat(2000 - '{"n":""}'.length) };
    expect(JSON.stringify(datos)).toHaveLength(2000);
    expect((await e.enviar(token, { ...MENSAJE, texto: "x".repeat(2000), datos })).status).toBe(200);
  });

  it.each<[ErrorDelAsistente, number, string]>([
    [new ErrorDelAsistente("asistente_ocupado"), 409, "asistente_ocupado"],
    [new ErrorDelAsistente("asistente_saturado"), 503, "asistente_saturado"],
    [new ErrorDelAsistente("asistente_no_disponible"), 503, "asistente_no_disponible"],
    [new ErrorDelAsistente("contexto_excedido"), 422, "contexto_excedido"],
    [new ErrorDelAsistente("no_reintentable"), 409, "no_reintentable"],
    [new ErrorDelAsistente("error_interno"), 500, "error_interno"],
  ])("un rechazo antes de empezar (%s) es un error normal con su estado", async (error, estado, codigo) => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [error];
    const r = await e.enviar(token, MENSAJE);
    expect(r.status).toBe(estado);
    expect(((await r.json()) as { error: { codigo: string; mensaje: string } }).error.codigo).toBe(codigo);
    expect(r.headers.get("retry-after")).toBe(codigo === "asistente_saturado" ? "30" : null);
  });

  it("si el servicio perdió la configuración, publica de nuevo y reintenta una sola vez", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [new ErrorDelAsistente("asistente_no_disponible", true), [{ tipo: "texto", parte: "ok" }, { tipo: "fin", orden: 2 }]];
    const r = await e.enviar(token, MENSAJE);
    expect(r.status).toBe(200);
    expect(await r.text()).toContain("ok");
    expect([e.llamadasAPublicar.n, e.cliente.enviados.length]).toEqual([1, 2]);
  });

  it("si no pudo publicar de nuevo, no reintenta y dice que no está disponible", async () => {
    const e = montar({ publicar: async () => false });
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [new ErrorDelAsistente("asistente_no_disponible", true)];
    const r = await e.enviar(token, MENSAJE);
    expect(r.status).toBe(503);
    expect([e.llamadasAPublicar.n, e.cliente.enviados.length]).toEqual([1, 1]);
  });

  it("si el segundo intento también falla, sale ese error y no hay un tercero", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [new ErrorDelAsistente("asistente_no_disponible", true), new ErrorDelAsistente("asistente_ocupado")];
    const r = await e.enviar(token, MENSAJE);
    expect(r.status).toBe(409);
    expect(e.cliente.enviados).toHaveLength(2);
  });

  it("si el celular se va a mitad de la respuesta, se deja de leer al servicio", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [
      (senal) =>
        (async function* (): AsyncGenerator<EventoDeRespuesta> {
          yield { tipo: "texto", parte: "a" };
          await new Promise<void>((resolver) => senal.addEventListener("abort", () => resolver(), { once: true }));
          throw new Error("abortado");
        })(),
    ];
    const control = new AbortController();
    const r = await e.enviar(token, MENSAJE, { "x-persona": SECRETO_A }, control.signal);
    await r.body!.getReader().read();
    control.abort();
    for (let i = 0; i < 100 && !e.cliente.enviados[0]!.senal.aborted; i++) await new Promise((r2) => setTimeout(r2, 10));
    expect(e.cliente.enviados[0]!.senal.aborted).toBe(true);
  });

  it("si el celular se va mientras se espera al servicio, no se toma el socket ni se lee la respuesta", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    let leida = false;
    let soltar!: () => void;
    e.cliente.esperarAntes = new Promise<void>((resolver) => (soltar = resolver));
    e.cliente.respuestas = [
      () =>
        (async function* (): AsyncGenerator<EventoDeRespuesta> {
          leida = true;
          yield { tipo: "fin", orden: 2 };
        })(),
    ];
    const control = new AbortController();
    const pedido = e.enviar(token, MENSAJE, { "x-persona": SECRETO_A }, control.signal).catch(() => null);
    for (let i = 0; i < 100 && e.cliente.enviados.length === 0; i++) await new Promise((r) => setTimeout(r, 10));
    control.abort();
    await pedido;
    await new Promise((r) => setTimeout(r, 100));
    soltar();
    await new Promise((r) => setTimeout(r, 100));
    expect(leida).toBe(false);
    // el corte queda anotado, aunque no haya llegado a empezar la respuesta
    expect(e.registro.entradas.find((x) => x.evento === "asistente_mensaje")?.campos).toMatchObject({ resultado: "cortado" });
  });

  it("al apagar el servidor, una respuesta en curso se corta enseguida con un error y no retiene el cierre", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [
      (senal) =>
        (async function* (): AsyncGenerator<EventoDeRespuesta> {
          yield { tipo: "texto", parte: "a" };
          await new Promise<void>((resolver) => senal.addEventListener("abort", () => resolver(), { once: true }));
          yield { tipo: "error", codigo: "asistente_no_disponible" };
        })(),
    ];
    const r = await e.enviar(token, MENSAJE);
    const lector = r.body!.getReader();
    await lector.read();
    // el celular sigue leyendo mientras el servidor se apaga
    const t0 = Date.now();
    const cierre = e.app.close();
    let resto = "";
    for (let leido = await lector.read(); !leido.done; leido = await lector.read()) resto += new TextDecoder().decode(leido.value);
    await cierre;
    expect(Date.now() - t0).toBeLessThan(2000);
    expect(resto).toContain("event: error");
  });

  it("si el celular se va mientras se espera al servicio y ese corte llega como un error de la conexión, no se registra como una falla", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    let soltar!: () => void;
    e.cliente.esperarAntes = new Promise<void>((resolver) => (soltar = resolver));
    e.cliente.respuestas = [new DOMException("This operation was aborted", "AbortError")];
    const control = new AbortController();
    const pedido = e.enviar(token, MENSAJE, { "x-persona": SECRETO_A }, control.signal).catch(() => null);
    for (let i = 0; i < 100 && e.cliente.enviados.length === 0; i++) await new Promise((r) => setTimeout(r, 10));
    control.abort();
    await pedido;
    await new Promise((r) => setTimeout(r, 100));
    soltar();
    await new Promise((r) => setTimeout(r, 150));
    expect(e.registro.entradas.filter((x) => x.nivel === "error")).toEqual([]);
    expect(e.registro.entradas.find((x) => x.evento === "asistente_mensaje")?.campos).toMatchObject({ resultado: "cortado" });
  });

  it("nunca deja el texto de la conversación en el registro: solo cómo terminó", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.respuestas = [[{ tipo: "texto", parte: "respuesta-privada-xyz" }, { tipo: "fin", orden: 2 }]];
    await (await e.enviar(token, { ...MENSAJE, texto: "pregunta-privada-abc", datos: { nombre: "dato-privado-123" } })).text();
    for (let i = 0; i < 50 && !e.registro.entradas.some((x) => x.evento === "asistente_mensaje"); i++) await new Promise((r) => setTimeout(r, 10));
    const log = JSON.stringify(e.registro.entradas);
    for (const privado of ["pregunta-privada-abc", "respuesta-privada-xyz", "dato-privado-123", SECRETO_A, personaDe(SECRETO_A)]) expect(log).not.toContain(privado);
    expect(e.registro.entradas.find((x) => x.evento === "asistente_mensaje")?.campos).toMatchObject({ resultado: "fin", ms: 0 });
  });

  it("dos personas hablan cada una en su chat", async () => {
    const e = montar();
    const a = await e.crearViaje();
    const b = await e.crearViaje();
    await (await e.enviar(a.token, MENSAJE, { "x-persona": SECRETO_A })).text();
    await (await e.enviar(b.token, MENSAJE, { "x-persona": SECRETO_B })).text();
    expect(e.cliente.enviados.map((x) => x.persona)).toEqual([personaDe(SECRETO_A), personaDe(SECRETO_B)]);
  });
});

describe("historial y borrar", () => {
  it("el historial pide la página con sus límites y devuelve lo que hay", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.historialDe = { respondiendo: true, mensajes: [{ orden: 2, id_cliente: "m1", rol: "asistente", texto: "hola", estado: "completo", creado_en: 5 }] };
    const r = await e.pedir(token, "GET", "/v1/asistente/mensajes?antes=10&limite=20");
    expect([r.statusCode, r.json()]).toEqual([200, e.cliente.historialDe]);
    expect(e.cliente.consultas).toEqual([{ persona: personaDe(SECRETO_A), antes: 10, limite: 20 }]);
    await e.pedir(token, "GET", "/v1/asistente/mensajes");
    expect(e.cliente.consultas[1]).toEqual({ persona: personaDe(SECRETO_A), antes: null, limite: 50 });
  });

  it.each(["limite=0", "limite=101", "limite=x", "limite=-1", "antes=x", "antes=1.5", "otro=1", `antes=${"9".repeat(16)}`])("la consulta %s da 400", async (consulta) => {
    const e = montar();
    const { token } = await e.crearViaje();
    expect((await e.pedir(token, "GET", `/v1/asistente/mensajes?${consulta}`)).statusCode).toBe(400);
    expect(e.cliente.consultas).toEqual([]);
  });

  it("acepta los límites 1 y 100", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    for (const limite of [1, 100]) expect((await e.pedir(token, "GET", `/v1/asistente/mensajes?limite=${limite}`)).statusCode).toBe(200);
  });

  it("un fallo del servicio en el historial es un error normal", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    e.cliente.historialDe = new ErrorDelAsistente("asistente_no_disponible");
    expect((await e.pedir(token, "GET", "/v1/asistente/mensajes")).statusCode).toBe(503);
  });

  it("borrar el chat borra el de esa persona y da 204; ocupado da 409", async () => {
    const e = montar();
    const { token } = await e.crearViaje();
    expect((await e.pedir(token, "DELETE", "/v1/asistente/chat")).statusCode).toBe(204);
    expect(e.cliente.borrados).toEqual([personaDe(SECRETO_A)]);
    e.cliente.falloAlBorrar = new ErrorDelAsistente("asistente_ocupado");
    const r = await e.pedir(token, "DELETE", "/v1/asistente/chat");
    expect([r.statusCode, r.json().error.codigo]).toEqual([409, "asistente_ocupado"]);
  });
});

describe("propuestas", () => {
  async function conPropuestas() {
    const { PropuestasSqlite } = await import("../../../src/almacen/asistente/propuestasSqlite.js");
    const { ServicioDePropuestas } = await import("../../../src/dominio/asistente/propuestas.js");
    const cliente = new ClienteDeMentira();
    let n = 0;
    let servicio!: InstanceType<typeof ServicioDePropuestas>;
    const e = entornoApi({
      asistente: (db) => {
        const interruptor = new InterruptorSqlite(db);
        interruptor.fijar(true);
        servicio = new ServicioDePropuestas(new PropuestasSqlite(db), () => `p${++n}`, () => n);
        return { personas: new PersonasSqlite(db), interruptor, cliente, publicar: async () => true, ahora: () => 5000, propuestas: servicio };
      },
    });
    abiertos.push(e.app);
    const { token, trip_id } = await e.crearViaje();
    const base = await e.app.listen({ port: 0, host: "127.0.0.1" });
    const cabeceras = { authorization: `Bearer ${token}`, "x-persona": SECRETO_A };
    const enviar = async (id_cliente: string, datos?: object) =>
      (await fetch(`${base}/v1/asistente/mensajes`, { method: "POST", headers: { ...cabeceras, "content-type": "application/json" }, body: JSON.stringify({ id_cliente, texto: "anotá", ...(datos === undefined ? {} : { datos }) }) })).text();
    const decidir = async (id: string, estado: string) => (await e.app.inject({ method: "POST", url: `/v1/asistente/propuestas/${id}`, headers: cabeceras, payload: { estado } })).statusCode;
    const persona = personaDe(SECRETO_A);
    const nueva = { tipo: "cargar" as const, viajeId: trip_id, gastoId: "g", datos: { monto_minor: 5 }, antes: {}, sinUbicacion: false, resumen: "cargar ₲ 5" };
    return { e, cliente, servicio: () => servicio, enviar, decidir, persona, nueva, cabeceras };
  }

  it("la tarjeta llega en la respuesta, se confirma una sola vez y el mensaje siguiente lo cuenta", async () => {
    const t = await conPropuestas();
    // la herramienta se ejecuta mientras se contesta
    t.cliente.alEnviar = () => void t.servicio().crear(t.persona, t.nueva);
    const flujo = await t.enviar("m1");
    expect(flujo).toContain('event: propuesta\ndata: {"id":"p1","tipo":"cargar","estado":"pendiente","id_cliente":"m1"');
    expect(flujo.indexOf("event: propuesta")).toBeLessThan(flujo.indexOf("event: fin"));
    expect(await t.decidir("p1", "confirmada")).toBe(204);
    expect(await t.decidir("p1", "confirmada")).toBe(204);
    expect(await t.decidir("p1", "cancelada")).toBe(409);
    expect(await t.decidir("nada", "cancelada")).toBe(404);
    t.cliente.alEnviar = undefined;
    await t.enviar("m2", { integrante: "Ana" });
    expect(t.cliente.enviados.at(-1)?.mensaje.datos).toEqual({ integrante: "Ana", propuestas_anteriores: [{ propuesta: "cargar ₲ 5", resultado: "confirmada: se guardó" }] });
  });

  it("un mensaje nuevo descarta lo que esperaba; reintentar el mismo vuelve a mandar la tarjeta", async () => {
    const t = await conPropuestas();
    t.cliente.alEnviar = () => void t.servicio().crear(t.persona, t.nueva);
    await t.enviar("m1");
    t.cliente.alEnviar = undefined;
    expect(await t.enviar("m1")).toContain('"id":"p1"');
    await t.enviar("m2");
    expect(await t.decidir("p1", "cancelada")).toBe(409);
    expect(t.cliente.enviados.at(-1)?.mensaje.datos).toEqual({ propuestas_anteriores: [{ propuesta: "cargar ₲ 5", resultado: "descartada sin confirmar: no se guardó" }] });
  });

  it("un mensaje rechazado no descarta ni se queda con la propuesta de la respuesta en curso", async () => {
    const t = await conPropuestas();
    t.cliente.alEnviar = () => void t.servicio().crear(t.persona, t.nueva);
    await t.enviar("m1");
    t.cliente.alEnviar = () => {
      throw new ErrorDelAsistente("asistente_ocupado");
    };
    await t.enviar("m2");
    // lo que proponga la respuesta que seguía en curso es del primer mensaje
    expect(t.servicio().crear(t.persona, t.nueva)?.idCliente).toBe("m1");
    expect(await t.decidir("p2", "confirmada")).toBe(204);
  });

  it("muchas decisiones largas no hacen rechazar los mensajes siguientes", async () => {
    const t = await conPropuestas();
    t.cliente.alEnviar = () => void t.servicio().crear(t.persona, { ...t.nueva, resumen: "x".repeat(600) });
    for (let i = 0; i < 6; i++) await t.enviar(`m${i}`);
    const datos = t.cliente.enviados.at(-1)?.mensaje.datos as { propuestas_anteriores: unknown[] };
    expect(JSON.stringify(datos).length).toBeLessThanOrEqual(2000);
    expect(datos.propuestas_anteriores.length).toBeGreaterThan(0);
  });

  it("reintentar el mensaje no le oculta al asistente lo ya confirmado", async () => {
    const t = await conPropuestas();
    t.cliente.alEnviar = () => void t.servicio().crear(t.persona, t.nueva);
    await t.enviar("m1");
    expect(await t.decidir("p1", "confirmada")).toBe(204);
    t.cliente.alEnviar = undefined;
    await t.enviar("m1");
    expect(t.cliente.enviados.at(-1)?.mensaje.datos).toEqual({ propuestas_anteriores: [{ propuesta: "cargar ₲ 5", resultado: "confirmada: se guardó" }] });
  });

  it("una confirmación que llega después de descartada vale: ya se guardó", async () => {
    const t = await conPropuestas();
    t.cliente.alEnviar = () => void t.servicio().crear(t.persona, t.nueva);
    await t.enviar("m1");
    t.cliente.alEnviar = undefined;
    await t.enviar("m2");
    expect(await t.decidir("p1", "cancelada")).toBe(409);
    expect(await t.decidir("p1", "confirmada")).toBe(204);
    await t.enviar("m3");
    expect(t.cliente.enviados.at(-1)?.mensaje.datos).toEqual({ propuestas_anteriores: [{ propuesta: "cargar ₲ 5", resultado: "confirmada: se guardó" }] });
  });

  it("lo propuesto sobre un viaje del que ya no es parte no viaja al asistente ni al celular", async () => {
    const t = await conPropuestas();
    t.cliente.alEnviar = () => void t.servicio().crear(t.persona, { ...t.nueva, viajeId: "otro-viaje" });
    await t.enviar("m1");
    t.cliente.alEnviar = undefined;
    t.cliente.historialDe = { respondiendo: false, mensajes: [{ id_cliente: "m1" }] } as never;
    await t.enviar("m2");
    expect(t.cliente.enviados.at(-1)?.mensaje.datos).toBeUndefined();
    const historial = await t.e.app.inject({ method: "GET", url: "/v1/asistente/mensajes", headers: t.cabeceras });
    expect(historial.json().propuestas).toEqual([]);
  });

  it("nadie decide la propuesta de otra persona, y borrar el chat las borra", async () => {
    const t = await conPropuestas();
    t.cliente.alEnviar = () => void t.servicio().crear(t.persona, t.nueva);
    await t.enviar("m1");
    expect(t.servicio().decidir(personaDe(SECRETO_B), "p1", "confirmada")).toBe("no_existe");
    await t.e.app.inject({ method: "DELETE", url: "/v1/asistente/chat", headers: t.cabeceras });
    expect(await t.decidir("p1", "confirmada")).toBe(404);
  });
});
