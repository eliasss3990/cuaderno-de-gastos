import { describe, expect, it } from "vitest";
import { entornoApi, NUEVO } from "../ayudas/entornoApi.js";

const codigoDe = (r: { json: () => unknown }) => (r.json() as { error: { codigo: string } }).error.codigo;
const activos = (e: ReturnType<typeof entornoApi>, trip: string) => e.identidad.contarActivos(trip);

describe("POST /v1/join desde un celular que ya tiene viajes", () => {
  it("el que ya está en el viaje no entra otra vez: ni gasta el código ni crea a nadie", async () => {
    const e = entornoApi();
    const org = await e.crearViaje();
    const { cuerpo } = await e.invitar(org.token, org.trip_id);
    const r = await e.unirse(cuerpo.codigo, { ...NUEVO, mis_tokens: [org.token] });
    expect([r.statusCode, codigoDe(r)]).toEqual([409, "ya_estas_en_el_viaje"]);
    expect(activos(e, org.trip_id)).toBe(1);
    // el código sigue sirviendo para otro celular
    expect((await e.unirse(cuerpo.codigo)).statusCode).toBe(201);
  });

  it("tampoco gasta un código para reemplazar a otro integrante", async () => {
    const e = entornoApi();
    const org = await e.crearViaje();
    const ana = await e.sumar(org);
    const { cuerpo } = await e.invitar(org.token, org.trip_id, { reemplaza_member_id: ana.member_id });
    const r = await e.unirse(cuerpo.codigo, { nombre_dispositivo: "X", mis_tokens: [org.token] });
    expect([r.statusCode, codigoDe(r)]).toEqual([409, "ya_estas_en_el_viaje"]);
    expect(e.identidad.dispositivo(ana.device_id)?.revocadoEn).toBeNull();
  });

  it("ni siquiera con un código para su mismo integrante: renovarle el acceso le borraría lo que no subió", async () => {
    const e = entornoApi();
    const org = await e.crearViaje();
    const ana = await e.sumar(org);
    const { cuerpo } = await e.invitar(org.token, org.trip_id, { reemplaza_member_id: ana.member_id });
    const r = await e.unirse(cuerpo.codigo, { nombre_dispositivo: "X", mis_tokens: [ana.token] });
    expect([r.statusCode, codigoDe(r)]).toEqual([409, "ya_estas_en_el_viaje"]);
    expect(e.identidad.dispositivo(ana.device_id)?.revocadoEn).toBeNull();
  });

  it("uno sacado vuelve a entrar, y los tokens de otros viajes o inventados no molestan", async () => {
    const e = entornoApi();
    const org = await e.crearViaje();
    const otro = await e.crearViaje();
    const ana = await e.sumar(org);
    e.servicio.revocarComoAdministrador(ana.device_id);
    const { cuerpo } = await e.invitar(org.token, org.trip_id);
    const r = await e.unirse(cuerpo.codigo, { ...NUEVO, mis_tokens: [ana.token, otro.token, "inventado", ""] });
    expect(r.statusCode).toBe(201);
  });

  it("con un código que no sirve no dice si está en algún viaje", async () => {
    const e = entornoApi();
    const org = await e.crearViaje();
    const r = await e.unirse("XXXX-XXXX", { ...NUEVO, mis_tokens: [org.token] });
    expect(codigoDe(r)).toBe("codigo_invalido");
  });
});
