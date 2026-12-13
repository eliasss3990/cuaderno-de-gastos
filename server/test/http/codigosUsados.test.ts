import { describe, expect, it } from "vitest";
import { CanalEnMemoria, type CodigoUsado } from "../../src/dominio/operaciones/canalEnVivo.js";
import { eventoDeCodigosUsados } from "../../src/http/escritorSse.js";
import { entornoApi, NUEVO } from "../ayudas/entornoApi.js";

/** Un viaje con el organizador escuchando el canal. */
async function escuchando() {
  const canal = new CanalEnMemoria();
  const e = entornoApi({ canal });
  const org = await e.crearViaje();
  const avisos: (readonly CodigoUsado[])[] = [];
  canal.suscribir(org.trip_id, org.device_id, { novedades: () => {}, cerrar: () => {}, codigosUsados: (u) => avisos.push(u) });
  return { e, org, canal, avisos };
}

describe("aviso de código usado", () => {
  it("al entrar alguien se avisa el vencimiento de su código y su apodo", async () => {
    const { e, org, avisos } = await escuchando();
    const { cuerpo } = await e.invitar(org.token, org.trip_id);
    await e.unirse(cuerpo.codigo, NUEVO);
    expect(avisos.at(-1)).toEqual([{ venceEn: cuerpo.vence_en, apodo: "Ana" }]);
  });

  it("también cuando alguien vuelve a entrar, que no crea ninguna operación", async () => {
    const { e, org, avisos } = await escuchando();
    const ana = await e.sumar(org);
    e.reloj.ahora += 1000;
    const { cuerpo } = await e.invitar(org.token, org.trip_id, { reemplaza_member_id: ana.member_id });
    await e.unirse(cuerpo.codigo, { nombre_dispositivo: "Otro" });
    expect(avisos.at(-1)).toContainEqual({ venceEn: cuerpo.vence_en, apodo: "Ana" });
  });

  it("un código rechazado o sin usar no se informa, ni uno vencido, ni el de otro viaje", async () => {
    const { e, org } = await escuchando();
    const { cuerpo } = await e.invitar(org.token, org.trip_id);
    await e.unirse(cuerpo.codigo, { ...NUEVO, mis_tokens: [org.token] });
    expect(e.servicio.codigosUsados(org.trip_id)).toEqual([]);
    await e.unirse(cuerpo.codigo, NUEVO);
    const otro = await e.crearViaje();
    expect(e.servicio.codigosUsados(otro.trip_id)).toEqual([]);
    e.reloj.ahora = cuerpo.vence_en;
    expect(e.servicio.codigosUsados(org.trip_id)).toEqual([]);
  });

  it("el evento viaja con su nombre y sus datos", () => {
    expect(eventoDeCodigosUsados([{ venceEn: 5, apodo: "Ana" }])).toBe('event: codigos_usados\ndata: {"usados":[{"vence_en":5,"apodo":"Ana"}]}\n\n');
  });
});
