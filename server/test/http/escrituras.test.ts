import { describe, expect, it } from "vitest";
import { InterruptorSqlite, PersonasSqlite } from "../../src/almacen/asistente/asistenteSqlite.js";
import { RegistroDeHerramientas } from "../../src/dominio/asistente/herramientas/registro.js";
import { HERRAMIENTAS_DE_VIAJES } from "../../src/dominio/asistente/herramientas/viajes.js";
import { ClienteDeMentira } from "../ayudas/clienteDeMentira.js";
import { entornoApi, VIAJE } from "../ayudas/entornoApi.js";

describe("aviso de escrituras (para medir el disco solo cuando algo cambió)", () => {
  it("avisa después de una escritura que salió bien, y no en lecturas ni en errores", async () => {
    let avisos = 0;
    const e = entornoApi({ alEscribir: () => (avisos += 1) });
    await e.app.inject({ method: "GET", url: "/healthz" });
    expect(avisos).toBe(0);
    const malo = await e.app.inject({ method: "POST", url: "/v1/trips", payload: {} });
    expect(malo.statusCode).toBe(400);
    expect(avisos).toBe(0);
    const bueno = await e.app.inject({ method: "POST", url: "/v1/trips", payload: VIAJE });
    expect(bueno.statusCode).toBe(201);
    expect(avisos).toBe(1);
    const sinToken = await e.app.inject({ method: "POST", url: `/v1/trips/${bueno.json<{ trip_id: string }>().trip_id}/invitations`, payload: {} });
    expect(sinToken.statusCode).toBe(401);
    expect(avisos).toBe(1);
  });

  it("lo del asistente (ligar una persona, consultar datos) no cuenta como escritura: no cambia lo que ocupa el servidor", async () => {
    let avisos = 0;
    const e = entornoApi({
      alEscribir: () => (avisos += 1),
      asistente: (db) => {
        const interruptor = new InterruptorSqlite(db);
        interruptor.fijar(true);
        const personas = new PersonasSqlite(db);
        return { personas, interruptor, cliente: new ClienteDeMentira(), publicar: async () => true, ahora: () => 1, interno: { secreto: "secreto-0123456789-0123456789", herramientas: new RegistroDeHerramientas(HERRAMIENTAS_DE_VIAJES), lector: { vista: () => null, detalle: () => null, operacionesDelGasto: () => [] }, personas, interruptor, ahora: () => 1 } };
      },
    });
    const { token } = await e.crearViaje();
    const antes = avisos;
    const ligar = await e.app.inject({ method: "PUT", url: "/v1/asistente/persona", headers: e.con(token, { "x-persona": "A".repeat(43) }) });
    const consulta = await e.app.inject({ method: "POST", url: "/interno/asistente/herramientas", headers: { authorization: "Bearer secreto-0123456789-0123456789" }, payload: { usuario: "a".repeat(64), herramienta: "listar_viajes" } });
    expect([ligar.statusCode, consulta.statusCode]).toEqual([204, 200]);
    expect(avisos).toBe(antes);
  });
});
