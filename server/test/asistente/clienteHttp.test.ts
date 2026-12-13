import { afterEach, beforeEach, describe, expect, it } from "vitest";
import { ClienteHttpDelAsistente } from "../../src/asistente/clienteHttp.js";
import { ErrorDelAsistente, type ConfiguracionPublicada, type EventoDeRespuesta } from "../../src/dominio/asistente/cliente.js";
import { abrirSse, responderError, ServicioDeMentira } from "../ayudas/servicioDeMentira.js";

const PERSONA = "ab".repeat(32);
const CREDENCIAL = "credencial-de-prueba-0123456789";
const senal = (): AbortSignal => new AbortController().signal;
const CONFIG: ConfiguracionPublicada = { instrucciones: "hola", herramientas: [], url_herramientas: "http://x/interno", modelo: "estandar", version: "v1" };

let servicio: ServicioDeMentira;
let cliente: ClienteHttpDelAsistente;
let url: string;
beforeEach(async () => {
  servicio = new ServicioDeMentira();
  url = await servicio.iniciar();
  cliente = new ClienteHttpDelAsistente({ url, credencial: CREDENCIAL, plazoDeCabecerasMs: 300 });
});
afterEach(() => servicio.detener());

async function todos(flujo: AsyncIterable<EventoDeRespuesta>): Promise<EventoDeRespuesta[]> {
  const r: EventoDeRespuesta[] = [];
  for await (const e of flujo) r.push(e);
  return r;
}
const fallo = async (accion: () => Promise<unknown>): Promise<ErrorDelAsistente> => {
  try {
    await accion();
  } catch (e) {
    expect(e).toBeInstanceOf(ErrorDelAsistente);
    return e as ErrorDelAsistente;
  }
  throw new Error("no falló");
};

describe("enviar", () => {
  it("manda el mensaje con la credencial y devuelve la respuesta en partes", async () => {
    servicio.atender = (_p, r) => {
      const escribir = abrirSse(r);
      escribir('event: texto\ndata: {"parte":"Hola"}\n\n');
      escribir('event: fin\ndata: {"orden":2}\n\n');
      r.end();
    };
    const eventos = await cliente.enviar(PERSONA, { id_cliente: "m1", texto: "¿Cómo vamos?", datos: { integrante: "Ana" } }, senal());
    expect(await todos(eventos)).toEqual([{ tipo: "texto", parte: "Hola" }, { tipo: "fin", orden: 2 }]);
    const [p] = servicio.pedidos;
    expect([p?.metodo, p?.ruta, p?.autorizacion]).toEqual(["POST", `/v1/chats/${PERSONA}/mensajes`, `Bearer ${CREDENCIAL}`]);
    expect(JSON.parse(p?.cuerpo ?? "")).toEqual({ id_cliente: "m1", texto: "¿Cómo vamos?", datos: { integrante: "Ana" } });
  });

  it("una respuesta que dura más que el plazo de las cabeceras no se corta: ese plazo es solo hasta empezar", async () => {
    servicio.atender = (_p, r) => {
      const escribir = abrirSse(r);
      setTimeout(() => {
        escribir('event: texto\ndata: {"parte":"tarde"}\n\n');
        escribir('event: fin\ndata: {"orden":2}\n\n');
        r.end();
      }, 600);
    };
    const eventos = await cliente.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, senal());
    expect((await todos(eventos)).map((e) => e.tipo)).toEqual(["texto", "fin"]);
  });

  it.each([
    [409, "chat_ocupado", "asistente_ocupado", false],
    [409, "no_reintentable", "no_reintentable", false],
    [409, "sin_configuracion", "asistente_no_disponible", true],
    [503, "gateway_ocupado", "asistente_saturado", false],
    [503, "cupo_agotado", "asistente_saturado", false],
    [400, "modelo_no_disponible", "asistente_no_disponible", false],
    [401, "credencial_invalida", "asistente_no_disponible", false],
    [400, "pedido_invalido", "error_interno", false],
  ])("un rechazo %i %s llega como %s (sin configuración: %s)", async (estado, codigo, esperado, sinConfiguracion) => {
    servicio.atender = (_p, r) => responderError(r, estado, codigo);
    const e = await fallo(() => cliente.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, senal()));
    expect([e.codigo, e.sinConfiguracion]).toEqual([esperado, sinConfiguracion]);
  });

  it("un 5xx sin cuerpo legible es que el servicio no está disponible; el texto que trae no se repite", async () => {
    servicio.atender = (_p, r) => {
      r.statusCode = 502;
      r.end("<html>secreto interno</html>");
    };
    const e = await fallo(() => cliente.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, senal()));
    expect(e.codigo).toBe("asistente_no_disponible");
    expect(e.message).not.toContain("secreto");
  });

  it("si el servicio no contesta a tiempo, no está disponible", async () => {
    servicio.atender = () => {};
    const e = await fallo(() => cliente.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, senal()));
    expect(e.codigo).toBe("asistente_no_disponible");
  });

  it("si no hay nadie del otro lado, no está disponible", async () => {
    await servicio.detener();
    const e = await fallo(() => cliente.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, senal()));
    expect(e.codigo).toBe("asistente_no_disponible");
  });

  it("si quien llamó se fue, se corta y se informa eso, no un fallo del servicio", async () => {
    servicio.atender = () => {};
    const control = new AbortController();
    const promesa = cliente.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, control.signal);
    setTimeout(() => control.abort(new Error("se fue")), 30);
    await expect(promesa).rejects.not.toBeInstanceOf(ErrorDelAsistente);
  });

  it("la persona va codificada en la dirección: nada de lo que traiga puede cambiar la ruta", async () => {
    servicio.atender = (_p, r) => responderError(r, 409, "chat_ocupado");
    await fallo(() => cliente.enviar("../x?y=1", { id_cliente: "m1", texto: "x" }, senal()));
    expect(servicio.pedidos[0]?.ruta).toBe("/v1/chats/..%2Fx%3Fy%3D1/mensajes");
  });
});

describe("enviar: una respuesta que se queda callada o a la que se deja de escuchar", () => {
  /** Responde las cabeceras y después no manda nada; anota cuándo el otro lado cierra la conexión. */
  function servicioCallado(hasta?: (escribir: (t: string) => void) => void) {
    const estado = { cerrada: false };
    servicio.atender = (_p, r) => {
      const escribir = abrirSse(r);
      r.on("close", () => (estado.cerrada = true));
      hasta?.(escribir);
    };
    return estado;
  }
  const esperarQue = async (condicion: () => boolean, ms = 2000): Promise<void> => {
    for (let i = 0; i < ms / 10 && !condicion(); i++) await new Promise((r) => setTimeout(r, 10));
  };

  it("si quien llamó se va después de empezar, se cierra la conexión con el servicio y la lectura termina", async () => {
    const estado = servicioCallado();
    const control = new AbortController();
    const eventos = await cliente.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, control.signal);
    const lectura = todos(eventos);
    await new Promise((r) => setTimeout(r, 50));
    control.abort();
    expect(await lectura).toEqual([{ tipo: "error", codigo: "asistente_no_disponible" }]);
    await esperarQue(() => estado.cerrada);
    expect(estado.cerrada).toBe(true);
  });

  it("un servicio que no manda nada ni latidos durante demasiado tiempo se da por perdido y se cierra", async () => {
    const estado = servicioCallado();
    const c = new ClienteHttpDelAsistente({ url, credencial: CREDENCIAL, silencioMs: 150 });
    const eventos = await c.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, senal());
    const t0 = Date.now();
    expect(await todos(eventos)).toEqual([{ tipo: "error", codigo: "asistente_no_disponible" }]);
    expect(Date.now() - t0).toBeLessThan(1500);
    await esperarQue(() => estado.cerrada);
    expect(estado.cerrada).toBe(true);
  });

  it("los latidos mantienen viva la respuesta: el silencio se cuenta desde lo último que llegó", async () => {
    const latido = setInterval(() => {}, 1000);
    servicio.atender = (_p, r) => {
      const escribir = abrirSse(r);
      const cada = setInterval(() => escribir(":\n\n"), 60);
      setTimeout(() => {
        clearInterval(cada);
        escribir('event: texto\ndata: {"parte":"tarde pero llegó"}\n\n');
        escribir('event: fin\ndata: {"orden":2}\n\n');
        r.end();
      }, 500);
    };
    const c = new ClienteHttpDelAsistente({ url, credencial: CREDENCIAL, silencioMs: 150 });
    const eventos = await c.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, senal());
    const todo = await todos(eventos);
    clearInterval(latido);
    expect(todo.filter((e) => e.tipo !== "latido")).toEqual([{ tipo: "texto", parte: "tarde pero llegó" }, { tipo: "fin", orden: 2 }]);
  });

  it("aunque el servicio mande latidos para siempre, la respuesta tiene un tope de duración", async () => {
    const estado = servicioCallado((escribir) => {
      const cada = setInterval(() => escribir(":\n\n"), 40);
      cada.unref();
    });
    const c = new ClienteHttpDelAsistente({ url, credencial: CREDENCIAL, silencioMs: 150, totalMs: 400 });
    const eventos = await c.enviar(PERSONA, { id_cliente: "m1", texto: "x" }, senal());
    const t0 = Date.now();
    const todo = await todos(eventos);
    expect(todo.at(-1)).toEqual({ tipo: "error", codigo: "asistente_no_disponible" });
    expect(Date.now() - t0).toBeLessThan(1500);
    await esperarQue(() => estado.cerrada);
    expect(estado.cerrada).toBe(true);
  });
});

describe("historial", () => {
  const historial = { respondiendo: true, mensajes: [{ orden: 2, id_cliente: "m1", rol: "asistente", texto: "hola", estado: "completo", creado_en: 5 }] };

  it("pide la página con sus límites y devuelve lo que el servicio responde", async () => {
    servicio.atender = (_p, r) => {
      r.setHeader("content-type", "application/json");
      r.end(JSON.stringify(historial));
    };
    expect(await cliente.historial(PERSONA, 7, 20, senal())).toEqual(historial);
    expect(servicio.pedidos[0]?.ruta).toBe(`/v1/chats/${PERSONA}/mensajes?limite=20&antes=7`);
    await cliente.historial(PERSONA, null, 50, senal());
    expect(servicio.pedidos[1]?.ruta).toBe(`/v1/chats/${PERSONA}/mensajes?limite=50`);
  });

  it.each([
    ["no es un objeto", "[]"],
    ["sin la lista", '{"respondiendo":false}'],
    ["con un mensaje de otra forma", '{"respondiendo":false,"mensajes":[{"orden":"2"}]}'],
    ["con un rol que no existe", '{"respondiendo":false,"mensajes":[{"orden":1,"id_cliente":"a","rol":"sistema","texto":"x","estado":"completo","creado_en":1}]}'],
    ["que no es JSON", "<html>"],
  ])("una respuesta %s es un error interno, no se le pasa a la app", async (_caso, cuerpo) => {
    servicio.atender = (_p, r) => r.end(cuerpo);
    expect((await fallo(() => cliente.historial(PERSONA, null, 50, senal()))).codigo).toBe("error_interno");
  });

  it("no deja pasar campos de más del servicio", async () => {
    servicio.atender = (_p, r) => r.end(JSON.stringify({ respondiendo: false, interno: "x", mensajes: [{ ...historial.mensajes[0], secreto: "y" }] }));
    expect(await cliente.historial(PERSONA, null, 50, senal())).toEqual({ respondiendo: false, mensajes: historial.mensajes });
  });

  it("un rechazo llega con su código", async () => {
    servicio.atender = (_p, r) => responderError(r, 503, "gateway_ocupado");
    expect((await fallo(() => cliente.historial(PERSONA, null, 50, senal()))).codigo).toBe("asistente_saturado");
  });
});

describe("borrar y publicar", () => {
  it("borrar pide DELETE al chat de la persona", async () => {
    await cliente.borrar(PERSONA, senal());
    expect([servicio.pedidos[0]?.metodo, servicio.pedidos[0]?.ruta]).toEqual(["DELETE", `/v1/chats/${PERSONA}`]);
  });

  it("borrar con el chat ocupado llega como ocupado", async () => {
    servicio.atender = (_p, r) => responderError(r, 409, "chat_ocupado");
    expect((await fallo(() => cliente.borrar(PERSONA, senal()))).codigo).toBe("asistente_ocupado");
  });

  it("publicar manda la configuración tal cual con la credencial", async () => {
    await cliente.publicar(CONFIG, senal());
    const [p] = servicio.pedidos;
    expect([p?.metodo, p?.ruta, p?.autorizacion]).toEqual(["PUT", "/v1/config", `Bearer ${CREDENCIAL}`]);
    expect(JSON.parse(p?.cuerpo ?? "")).toEqual(CONFIG);
  });

  it("publicar con una configuración rechazada falla sin repetir lo que dijo el servicio", async () => {
    servicio.atender = (_p, r) => responderError(r, 400, "pedido_invalido");
    expect((await fallo(() => cliente.publicar(CONFIG, senal()))).codigo).toBe("error_interno");
  });
});
