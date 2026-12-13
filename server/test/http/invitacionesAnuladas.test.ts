import { describe, expect, it } from "vitest";
import { entornoApi } from "../ayudas/entornoApi.js";

const SOLO_CELULAR = { nombre_dispositivo: "Otro" };

async function conAna() {
  const e = entornoApi();
  const org = await e.crearViaje();
  const ana = await e.sumar(org);
  const codigo = async () => (await e.invitar(org.token, org.trip_id, { reemplaza_member_id: ana.member_id })).cuerpo.codigo;
  const sacar = (device: string) => e.app.inject({ method: "POST", url: `/v1/trips/${org.trip_id}/devices/${device}/revoke`, headers: e.con(org.token) });
  return { e, org, ana, codigo, sacar };
}

describe("códigos pendientes de un integrante", () => {
  it("al sacarlo dejan de servir, y uno pedido después sirve", async () => {
    const { e, ana, codigo, sacar } = await conAna();
    const viejo = await codigo();
    expect((await sacar(ana.device_id)).statusCode).toBe(204);
    expect((await e.unirse(viejo, SOLO_CELULAR)).statusCode).toBe(400);
    expect((await e.unirse(await codigo(), SOLO_CELULAR)).statusCode).toBe(201);
  });

  it("al entrar con uno, los otros dejan de servir", async () => {
    const { e, codigo } = await conAna();
    const [a, b] = [await codigo(), await codigo()];
    expect((await e.unirse(b, SOLO_CELULAR)).statusCode).toBe(201);
    expect((await e.unirse(a, SOLO_CELULAR)).statusCode).toBe(400);
  });

  it("el de rescate del administrador sigue sirviendo aunque se saque el celular", async () => {
    const { e, org, ana, sacar } = await conAna();
    const rescate = e.servicio.invitarComoAdministrador(org.trip_id, ana.member_id).codigo;
    await sacar(ana.device_id);
    expect((await e.unirse(rescate, SOLO_CELULAR)).statusCode).toBe(201);
  });
});
