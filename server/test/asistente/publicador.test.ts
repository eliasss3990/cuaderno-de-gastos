import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { armarConfiguracion, Publicador, versionDe, type DatosAPublicar } from "../../src/asistente/publicador.js";
import { ErrorDelAsistente, type ConfiguracionPublicada } from "../../src/dominio/asistente/cliente.js";
import { ClienteDeMentira } from "../ayudas/clienteDeMentira.js";
import { RegistroDeMemoria } from "../ayudas/registroDeMemoria.js";

const DATOS: DatosAPublicar = {
  instrucciones: "Ayudás con los gastos",
  herramientas: [{ nombre: "listar_viajes", descripcion: "Lista los viajes", parametros: { type: "object", properties: {} } }],
  urlDeHerramientas: "http://cuaderno-server:8094/interno/asistente/herramientas",
  perfil: "estandar",
};

beforeEach(() => vi.useFakeTimers());
afterEach(() => vi.useRealTimers());

describe("versionDe", () => {
  it("es estable para lo mismo y cambia con cualquier parte", () => {
    expect(versionDe(DATOS)).toMatch(/^[0-9a-f]{16}$/);
    expect(versionDe({ ...DATOS })).toBe(versionDe(DATOS));
    for (const cambio of [{ instrucciones: "otra" }, { perfil: "otro" }, { urlDeHerramientas: "http://x" }, { herramientas: [] }, { herramientas: [{ ...DATOS.herramientas[0]!, descripcion: "otra" }] }]) {
      expect(versionDe({ ...DATOS, ...cambio }), JSON.stringify(cambio)).not.toBe(versionDe(DATOS));
    }
  });

  it("lo que se publica lleva la versión y la dirección con el nombre que espera el servicio", () => {
    expect(armarConfiguracion(DATOS)).toEqual({
      instrucciones: DATOS.instrucciones,
      herramientas: DATOS.herramientas,
      url_herramientas: DATOS.urlDeHerramientas,
      modelo: "estandar",
      version: versionDe(DATOS),
    });
  });
});

describe("Publicador", () => {
  function armar(opciones = {}) {
    const cliente = new ClienteDeMentira();
    const registro = new RegistroDeMemoria();
    const publicador = new Publicador(cliente, DATOS, registro, { esperaInicialMs: 1000, esperaMaximaMs: 8000, ...opciones });
    return { cliente, registro, publicador };
  }

  it("publica al iniciar y queda lista", async () => {
    const { cliente, publicador, registro } = armar();
    expect(publicador.lista).toBe(false);
    publicador.iniciar();
    await vi.advanceTimersByTimeAsync(0);
    expect(cliente.publicaciones).toEqual([armarConfiguracion(DATOS)]);
    expect(publicador.lista).toBe(true);
    expect(registro.entradas.map((e) => e.evento)).toEqual(["asistente_publicado"]);
  });

  it("si el servicio no está, reintenta con espera creciente hasta un máximo, y publica cuando vuelve", async () => {
    const { cliente, publicador } = armar();
    cliente.falloAlPublicar = new ErrorDelAsistente("asistente_no_disponible");
    const intentos: number[] = [];
    const original = cliente.publicar.bind(cliente);
    cliente.publicar = async (c: ConfiguracionPublicada) => {
      intentos.push(Date.now());
      return original(c);
    };
    publicador.iniciar();
    await vi.advanceTimersByTimeAsync(0);
    // 1 s, 2 s, 4 s, 8 s, 8 s…
    await vi.advanceTimersByTimeAsync(1000 + 2000 + 4000 + 8000 + 8000);
    const esperas = intentos.slice(1).map((t, i) => t - intentos[i]!);
    expect(esperas).toEqual([1000, 2000, 4000, 8000, 8000]);
    expect(publicador.lista).toBe(false);
    cliente.falloAlPublicar = null;
    await vi.advanceTimersByTimeAsync(8000);
    expect(publicador.lista).toBe(true);
    // ya está: no vuelve a intentar
    const total = intentos.length;
    await vi.advanceTimersByTimeAsync(120_000);
    expect(intentos).toHaveLength(total);
  });

  it("un fallo se anota con su código y nunca con el texto del error", async () => {
    const { cliente, publicador, registro } = armar();
    cliente.falloAlPublicar = new Error("clave-secreta-123 rechazada");
    publicador.iniciar();
    await vi.advanceTimersByTimeAsync(0);
    expect(registro.entradas[0]).toMatchObject({ nivel: "warn", evento: "asistente_publicacion_fallo", campos: { motivo: "error_interno", seguidos: 1 } });
    expect(JSON.stringify(registro.entradas)).not.toContain("clave-secreta");
  });

  it("después de publicar bien, un fallo nuevo vuelve a empezar la cuenta desde la espera inicial", async () => {
    const { cliente, publicador } = armar();
    cliente.falloAlPublicar = new ErrorDelAsistente("asistente_no_disponible");
    publicador.iniciar();
    await vi.advanceTimersByTimeAsync(0);
    await vi.advanceTimersByTimeAsync(1000 + 2000 + 4000);
    cliente.falloAlPublicar = null;
    await vi.advanceTimersByTimeAsync(8000);
    expect(publicador.lista).toBe(true);
    // el servicio se reinicia y la próxima publicación falla: la espera no arrastra lo anterior
    cliente.falloAlPublicar = new ErrorDelAsistente("asistente_no_disponible");
    expect(await publicador.republicar()).toBe(false);
    cliente.falloAlPublicar = null;
    await vi.advanceTimersByTimeAsync(1000);
    expect(publicador.lista).toBe(true);
  });

  it("republicar a pedido no espera la cuenta regresiva, y dos pedidos a la vez comparten un solo intento", async () => {
    const { cliente, publicador } = armar();
    cliente.falloAlPublicar = new ErrorDelAsistente("asistente_no_disponible");
    publicador.iniciar();
    await vi.advanceTimersByTimeAsync(0);
    cliente.falloAlPublicar = null;
    const antes = cliente.publicaciones.length;
    const [a, b] = await Promise.all([publicador.republicar(), publicador.republicar()]);
    expect([a, b]).toEqual([true, true]);
    expect(cliente.publicaciones.length - antes).toBe(1);
  });

  it("republicar devuelve falso si no pudo, y deja programado el siguiente intento", async () => {
    const { cliente, publicador } = armar();
    cliente.falloAlPublicar = new ErrorDelAsistente("asistente_no_disponible");
    expect(await publicador.republicar()).toBe(false);
    cliente.falloAlPublicar = null;
    await vi.advanceTimersByTimeAsync(1000);
    expect(publicador.lista).toBe(true);
  });

  it("al detener no vuelve a intentar ni queda un temporizador vivo", async () => {
    const { cliente, publicador } = armar();
    cliente.falloAlPublicar = new ErrorDelAsistente("asistente_no_disponible");
    publicador.iniciar();
    await vi.advanceTimersByTimeAsync(0);
    publicador.detener();
    expect(vi.getTimerCount()).toBe(0);
    cliente.falloAlPublicar = null;
    await vi.advanceTimersByTimeAsync(60_000);
    expect(cliente.publicaciones).toEqual([]);
    expect(await publicador.republicar()).toBe(false);
  });
});
