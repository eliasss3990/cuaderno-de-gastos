// El viaje de ejemplo (conformance/viaje-de-ejemplo.json) cargado en una base en memoria con un autor distinto por integrante.
// Es el mismo archivo que usa la app en sus pruebas: las herramientas tienen que dar los números de `esperado`.

import { readFileSync } from "node:fs";
import { abrirBase } from "../../src/almacen/base/base.js";
import { LectorSqlite } from "../../src/almacen/asistente/lectorSqlite.js";
import { servicioDeIdentidadSobre } from "../../src/almacen/identidad/servicioSqlite.js";
import { AlmacenSqlite } from "../../src/almacen/operaciones/almacenSqlite.js";
import { formatearHlc } from "../../src/dominio/base/reloj.js";
import { uuidV7 } from "../../src/dominio/identidad/credenciales.js";
import { Ingesta } from "../../src/dominio/operaciones/ingesta.js";
import type { Campos } from "../../src/dominio/operaciones/operaciones.js";
import { VERSION_DE_FORMATO } from "../../src/dominio/operaciones/validacion.js";
import { PEPPER } from "./entornoApi.js";

interface OpDelEjemplo {
  readonly integrante: string;
  readonly type: string;
  readonly entity_type: string;
  readonly entity_id: string;
  readonly payload: Campos;
}

export interface Esperado {
  readonly dia_a_dia: Record<string, number>;
  readonly preparacion: Record<string, number>;
  readonly fijos: Record<string, number>;
  readonly fijos_pagados: Record<string, number>;
  readonly uso_del_tope: Record<string, number>;
  readonly por_dia: Record<string, Record<string, number>>;
  readonly por_categoria_brl: Record<string, number>;
  readonly por_integrante_brl: Record<string, number>;
  readonly por_pago: Record<string, Record<string, number>>;
  readonly efectivo: Record<string, number>;
  readonly gastos_por_categoria: Record<string, number>;
  readonly lugares: unknown;
  readonly papelera: unknown;
  readonly atajos: unknown;
}

const RUTA = new URL("../../../conformance/viaje-de-ejemplo.json", import.meta.url).pathname;
const T0 = 1_800_000_000_000;

/** Las operaciones del ejemplo ya aceptadas, cada una con el dispositivo y el integrante que dice el archivo. */
export function viajeDeEjemplo() {
  const archivo = JSON.parse(readFileSync(RUTA, "utf8")) as {
    viaje: { nombre: string; zona_horaria: string; monedas: { codigo: string; decimales: number; simbolo: string }[] };
    hoy: string;
    integrantes: Record<string, { member_id: string; apodo: string; emoji: string; color: string }>;
    ops: OpDelEjemplo[];
    esperado: Esperado;
  };
  const db = abrirBase(":memory:");
  const servicio = servicioDeIdentidadSobre(db, { ahora: () => T0, pepper: PEPPER });
  const papa = archivo.integrantes["papa"]!;
  const alta = servicio.crearViaje({ nombre: archivo.viaje.nombre, zonaHoraria: archivo.viaje.zona_horaria, monedas: archivo.viaje.monedas, nombreDispositivo: "Celular de Papá", apodo: papa.apodo, color: papa.color, emoji: papa.emoji });
  // el que crea el viaje es «papa»: su integrante es el real; los demás, los del archivo
  const miembro: Record<string, string> = { papa: alta.memberId };
  for (const [nombre, i] of Object.entries(archivo.integrantes)) if (nombre !== "papa") miembro[nombre] = i.member_id;
  // el dispositivo de una marca tiene que ser un UUID: uno fijo por integrante
  const nombres = Object.keys(archivo.integrantes);
  const dispositivo = (integrante: string): string => (integrante === "papa" ? alta.deviceId : `018f3a6e-0d00-7000-8000-${String(nombres.indexOf(integrante) + 1).padStart(12, "0")}`);
  const ingesta = new Ingesta(new AlmacenSqlite(db, alta.tripId), () => T0 + 60_000);
  const rechazadas: string[] = [];
  archivo.ops.forEach((o, i) => {
    const r = ingesta.procesar(
      {
        opId: uuidV7(T0 + 1000),
        tipo: o.type,
        entidadTipo: o.entity_type,
        entidadId: o.entity_id === "$viaje" ? alta.tripId : o.entity_id,
        hlc: formatearHlc({ ms: T0 + 1000, contador: i, dispositivo: dispositivo(o.integrante) }),
        payload: o.payload,
        schemaVersion: VERSION_DE_FORMATO,
      },
      { deviceId: dispositivo(o.integrante), memberId: miembro[o.integrante]! },
    );
    if (r.estado !== "accepted") rechazadas.push(`${i + 1} ${o.type}: ${r.estado === "rejected" ? r.razon : r.estado}`);
  });
  const [anio, mes, dia] = archivo.hoy.split("-").map(Number) as [number, number, number];
  let siguiente = 0;
  /** Una operación más de ese integrante, como la subiría su celular; `enMs` es la marca (cuándo valía), relativa a las del ejemplo. */
  const operar = (integrante: string, tipo: string, entidadTipo: string, entidadId: string, payload: Campos, enMs?: number): void => {
    const contador = archivo.ops.length + ++siguiente;
    const r = ingesta.procesar(
      {
        opId: uuidV7(T0 + 2000),
        tipo,
        entidadTipo,
        entidadId,
        hlc: formatearHlc({ ms: T0 + (enMs ?? 2000 + siguiente * 10), contador, dispositivo: dispositivo(integrante) }),
        payload,
        schemaVersion: VERSION_DE_FORMATO,
      },
      { deviceId: dispositivo(integrante), memberId: miembro[integrante]! },
    );
    if (r.estado !== "accepted") throw new Error(`${tipo}: ${r.estado === "rejected" ? r.razon : r.estado}`);
  };
  return {
    db,
    tripId: alta.tripId,
    operar,
    rechazadas,
    esperado: archivo.esperado,
    hoy: archivo.hoy,
    /** Mediodía de «hoy» en Asunción: lo que la app tiene como el día 4 del viaje. */
    ahora: Date.UTC(anio, mes - 1, dia, 15, 0, 0),
    miembro,
    lector: new LectorSqlite(db),
  };
}
