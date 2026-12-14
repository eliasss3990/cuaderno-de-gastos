import { describe, expect, it } from "vitest";
import { LectorSqlite } from "../../../src/almacen/asistente/lectorSqlite.js";
import { gastosAgrupados } from "../../../src/dominio/asistente/herramientas/gastos/agregados.js";
import { integrantes } from "../../../src/dominio/asistente/herramientas/gastos/listas.js";
import type { ContextoDeHerramienta } from "../../../src/dominio/asistente/herramientas/tipos.js";
import { entornoApi, NUEVO } from "../../ayudas/entornoApi.js";

/** El organizador y Ana, con las herramientas leyendo la base de verdad. */
async function conAna() {
  const e = entornoApi();
  const org = await e.crearViaje();
  const ana = await e.sumar(org);
  const lector = new LectorSqlite(e.db);
  const contexto: ContextoDeHerramienta = { ahora: e.reloj.ahora, viajes: [org.trip_id], vista: (t) => lector.vista(t), detalle: (t) => lector.detalle(t), operacionesDelGasto: () => [] };
  const listados = () => {
    const r = integrantes.ejecutar({ viaje: org.trip_id }, contexto) as { resultado: { integrantes: { apodo: string; ya_no_esta?: boolean }[] } };
    return r.resultado.integrantes.map((i) => [i.apodo, i.ya_no_esta === true]);
  };
  const sacar = (device: string) => e.app.inject({ method: "POST", url: `/v1/trips/${org.trip_id}/devices/${device}/revoke`, headers: e.con(org.token) });
  /** Un gasto cargado por Ana, subido como lo sube su celular. */
  const gastoDeAna = async () => {
    const marca = (n: number) => `${(e.reloj.ahora - 1000).toString(16).padStart(13, "0")}-000${n}-${ana.device_id}`;
    const op = (n: number, type: string, entity_type: string, payload: object) => ({ op_id: `018f3a6e-9000-7000-8000-00000000000${n}`, type, entity_type, entity_id: `018f3a6e-0e00-7000-8000-00000000000${n}`, hlc: marca(n), payload, schema_version: 1 });
    const r = await e.app.inject({
      method: "POST", url: `/v1/trips/${org.trip_id}/ops`, headers: e.con(ana.token),
      payload: { ops: [
        op(1, "category.create", "category", { nombre: "Comida", color: "#FDE3D3", emoji: "🍽️" }),
        op(2, "expense.create", "expense", { monto_minor: 500, moneda: "BRL", categoria_id: "018f3a6e-0e00-7000-8000-000000000001", cuando_ocurrio: e.reloj.ahora, dia_imputado: "2027-02-10", concepto: "Pan", metodo_pago: "DEBITO" }),
      ] },
    });
    expect(r.json<{ resultados: { estado: string }[] }>().resultados.map((x) => x.estado)).toEqual(["accepted", "accepted"]);
  };
  const porPersona = () => JSON.stringify(gastosAgrupados.ejecutar({ viaje: org.trip_id, por: "integrante", etapa: "ambas" }, contexto));
  const sinEsePersona = () => JSON.stringify(gastosAgrupados.ejecutar({ viaje: org.trip_id, por: "integrante", integrante: "Zoe" }, contexto));
  const deAna = () => JSON.stringify(gastosAgrupados.ejecutar({ viaje: org.trip_id, por: "integrante", etapa: "ambas", integrante: "Ana" }, contexto));
  return { e, org, ana, lector, contexto, listados, sacar, gastoDeAna, porPersona, sinEsePersona, deAna };
}

describe("el asistente y quienes fueron sacados", () => {
  it("sin gastos deja de citarlo y de contarlo en el acto, aunque no haya operaciones nuevas", async () => {
    const { org, ana, lector, listados, sacar } = await conAna();
    expect(listados()).toEqual([["Ana", false], ["Papá", false]]);
    expect(lector.vista(org.trip_id)?.integrantes).toBe(2);
    await sacar(ana.device_id);
    expect(listados()).toEqual([["Papá", false]]);
    expect(lector.vista(org.trip_id)?.integrantes).toBe(1);
    // el nombre sigue disponible para el historial
    expect(lector.detalle(org.trip_id)?.integrantes.map((i) => i.apodo)).toEqual(["Ana", "Papá"]);
  });

  it("con gastos lo cita como que ya no está, sin contarlo, y si vuelve a entrar figura normal", async () => {
    const { e, org, ana, lector, listados, sacar, gastoDeAna } = await conAna();
    await gastoDeAna();
    await sacar(ana.device_id);
    expect(listados()).toEqual([["Ana", true], ["Papá", false]]);
    expect(lector.vista(org.trip_id)?.integrantes).toBe(1);
    const { cuerpo } = await e.invitar(org.token, org.trip_id, { reemplaza_member_id: ana.member_id });
    await e.unirse(cuerpo.codigo, { nombre_dispositivo: NUEVO.nombre_dispositivo });
    expect(listados()).toEqual([["Ana", false], ["Papá", false]]);
    expect(lector.vista(org.trip_id)?.integrantes).toBe(2);
  });

  it("en las sumas por persona y en el aviso de nombre desconocido va marcado, y se lo sigue encontrando por su apodo", async () => {
    const { ana, sacar, gastoDeAna, porPersona, sinEsePersona, deAna } = await conAna();
    await gastoDeAna();
    await sacar(ana.device_id);
    expect(porPersona()).toContain("Ana (ya no está)");
    expect(sinEsePersona()).toContain("Ana (ya no está)");
    expect(deAna()).toContain("Ana (ya no está)");
  });

  it("el nombre tal como se muestra sirve para filtrar, y entre todos los viajes no se parte en dos filas", async () => {
    const { ana, sacar, gastoDeAna, contexto, org } = await conAna();
    await gastoDeAna();
    await sacar(ana.device_id);
    const marcado = JSON.stringify(gastosAgrupados.ejecutar({ viaje: org.trip_id, por: "integrante", etapa: "ambas", integrante: "Ana (ya no está)" }, contexto));
    expect(marcado).not.toContain("No hay un integrante");
    expect(marcado).toContain("Ana (ya no está)");
    const todos = JSON.stringify(gastosAgrupados.ejecutar({ viaje: "todos", por: "integrante", etapa: "ambas" }, contexto));
    expect(todos).toContain("Ana");
    expect(todos).not.toContain("ya no está");
  });

  it("quien organiza no se da por sacado", async () => {
    const { e, org, lector, listados } = await conAna();
    e.servicio.revocarComoAdministrador(org.device_id);
    expect(listados()).toEqual([["Ana", false], ["Papá", false]]);
    expect(lector.vista(org.trip_id)?.integrantes).toBe(2);
  });
});
