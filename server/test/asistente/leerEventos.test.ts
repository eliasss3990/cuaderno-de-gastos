import { describe, expect, it } from "vitest";
import { leerEventos, MAX_BLOQUE_BYTES } from "../../src/asistente/clienteHttp.js";
import type { EventoDeRespuesta } from "../../src/dominio/asistente/cliente.js";

const bytes = (t: string): Uint8Array => new TextEncoder().encode(t);
async function* de(...trozos: (string | Uint8Array)[]): AsyncGenerator<Uint8Array> {
  for (const t of trozos) yield typeof t === "string" ? bytes(t) : t;
}
async function todos(flujo: AsyncIterable<Uint8Array>): Promise<EventoDeRespuesta[]> {
  const r: EventoDeRespuesta[] = [];
  for await (const e of leerEventos(flujo)) r.push(e);
  return r;
}
const TEXTO = (p: string) => `event: texto\ndata: ${JSON.stringify({ parte: p })}\n\n`;
const FIN = 'event: fin\ndata: {"orden":4}\n\n';

describe("leerEventos", () => {
  it("lee texto, herramienta y fin, y termina en el fin", async () => {
    const e = await todos(de(TEXTO("Hola "), 'event: herramienta\ndata: {"nombre":"total_gastado"}\n\n', TEXTO("mundo"), FIN, TEXTO("nunca")));
    expect(e).toEqual([{ tipo: "texto", parte: "Hola " }, { tipo: "herramienta", nombre: "total_gastado" }, { tipo: "texto", parte: "mundo" }, { tipo: "fin", orden: 4 }]);
  });

  it("junta lo que llega partido en cualquier lugar, incluso en medio de una letra de varios bytes", async () => {
    const todo = bytes(TEXTO("niño ₲ 1.250.000 🎒") + FIN);
    for (let corte = 1; corte < todo.length; corte += 3) {
      const e = await todos(de(todo.slice(0, corte), todo.slice(corte)));
      expect(e, `corte en ${corte}`).toEqual([{ tipo: "texto", parte: "niño ₲ 1.250.000 🎒" }, { tipo: "fin", orden: 4 }]);
    }
  });

  it("un byte por vez da lo mismo", async () => {
    const todo = bytes(TEXTO("a\nb") + FIN);
    const e = await todos(de(...Array.from(todo, (b) => Uint8Array.of(b))));
    expect(e).toEqual([{ tipo: "texto", parte: "a\nb" }, { tipo: "fin", orden: 4 }]);
  });

  it("acepta los saltos de línea del tipo Windows", async () => {
    const e = await todos(de(`${TEXTO("x")}${FIN}`.replaceAll("\n", "\r\n")));
    expect(e).toEqual([{ tipo: "texto", parte: "x" }, { tipo: "fin", orden: 4 }]);
  });

  it("un comentario es un latido", async () => {
    expect(await todos(de(":\n\n", FIN))).toEqual([{ tipo: "latido" }, { tipo: "fin", orden: 4 }]);
  });

  it("el error del servicio llega con el código del asistente y termina la respuesta", async () => {
    const e = await todos(de(TEXTO("a"), 'event: error\ndata: {"codigo":"cupo_agotado"}\n\n', TEXTO("b")));
    expect(e).toEqual([{ tipo: "texto", parte: "a" }, { tipo: "error", codigo: "asistente_saturado" }]);
  });

  it("si la conexión se cierra sin fin ni error, la respuesta quedó a medias: error", async () => {
    expect(await todos(de(TEXTO("a")))).toEqual([{ tipo: "texto", parte: "a" }, { tipo: "error", codigo: "asistente_no_disponible" }]);
    expect(await todos(de())).toEqual([{ tipo: "error", codigo: "asistente_no_disponible" }]);
  });

  it("un bloque con datos que no son JSON es un error interno, no una excepción", async () => {
    expect(await todos(de("event: texto\ndata: {roto\n\n", FIN))).toEqual([{ tipo: "error", codigo: "error_interno" }]);
  });

  it("ignora los eventos que no conoce y los que no traen lo esperado", async () => {
    const e = await todos(de('event: novedad\ndata: {"x":1}\n\n', 'event: texto\ndata: {"parte":3}\n\n', 'event: texto\ndata: []\n\n', "data: sin nombre\n\n", FIN));
    expect(e).toEqual([{ tipo: "fin", orden: 4 }]);
  });

  it("un error sin código o con un código raro es un error interno", async () => {
    expect(await todos(de('event: error\ndata: {}\n\n'))).toEqual([{ tipo: "error", codigo: "error_interno" }]);
    expect(await todos(de('event: error\ndata: {"codigo":"__proto__"}\n\n'))).toEqual([{ tipo: "error", codigo: "error_interno" }]);
  });

  it("un bloque que no termina nunca y crece sin límite se corta", async () => {
    const e = await todos(de("event: texto\ndata: ", "x".repeat(MAX_BLOQUE_BYTES + 1)));
    expect(e).toEqual([{ tipo: "error", codigo: "error_interno" }]);
  });

  it("una respuesta larga hecha de muchos bloques chicos no se corta aunque en total pase el tope de un bloque", async () => {
    const parte = "x".repeat(1000);
    const eventos = Array.from({ length: 1500 }, () => TEXTO(parte)).join("") + FIN;
    expect(bytes(eventos).length).toBeGreaterThan(MAX_BLOQUE_BYTES);
    // llega en trozos como por la red: el tope mide cada bloque, no todo lo recibido
    async function* entrozos(): AsyncGenerator<Uint8Array> {
      const todo = bytes(eventos);
      for (let i = 0; i < todo.length; i += 50_000) yield todo.slice(i, i + 50_000);
    }
    const e = await todos(entrozos());
    expect(e).toHaveLength(1501);
    expect(e.at(-1)).toEqual({ tipo: "fin", orden: 4 });
  });

  it("un bloque hecho de muchas líneas que nunca se cierra con una línea vacía también se corta", async () => {
    const lineas = `event: texto\n${"data: " + "x".repeat(99) + "\n"}`.repeat(1) + ("data: " + "x".repeat(99) + "\n").repeat(Math.ceil(MAX_BLOQUE_BYTES / 100) + 50);
    async function* entrozos(): AsyncGenerator<Uint8Array> {
      const todo = bytes(lineas);
      for (let i = 0; i < todo.length; i += 20_000) yield todo.slice(i, i + 20_000);
    }
    expect(await todos(entrozos())).toEqual([{ tipo: "error", codigo: "error_interno" }]);
  });

  it("un servicio que manda un byte por vez no vuelve cuadrática la lectura", async () => {
    const texto = TEXTO("x".repeat(200_000)) + FIN;
    const t0 = Date.now();
    async function* unoAUno(): AsyncGenerator<Uint8Array> {
      for (const b of bytes(texto)) yield Uint8Array.of(b);
    }
    const e = await todos(unoAUno());
    expect(e.at(-1)).toEqual({ tipo: "fin", orden: 4 });
    expect(Date.now() - t0).toBeLessThan(3000);
  });

  it("el tope del bloque suma las líneas ya completas y la línea que todavía no termina", async () => {
    // 900 KB de líneas completas y después 200 KB de una sola línea que no termina, en trozos sin saltos de línea
    const lineas = ("data: " + "x".repeat(99) + "\n").repeat(Math.floor(900_000 / 106));
    async function* entrozos(): AsyncGenerator<Uint8Array> {
      yield bytes(`event: texto\n${lineas}`);
      for (let i = 0; i < 20; i++) yield bytes("y".repeat(10_000));
    }
    expect(await todos(entrozos())).toEqual([{ tipo: "error", codigo: "error_interno" }]);
  });

  it("cuando se deja de leer, cierra el flujo de abajo", async () => {
    let cerrado = false;
    async function* origen(): AsyncGenerator<Uint8Array> {
      try {
        yield bytes(TEXTO("a"));
        yield bytes(TEXTO("b"));
      } finally {
        cerrado = true;
      }
    }
    for await (const _ of leerEventos(origen())) break;
    expect(cerrado).toBe(true);
  });
});
