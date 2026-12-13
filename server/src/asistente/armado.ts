// Arma el asistente del servidor: lee sus secretos y sus instrucciones, crea el cliente y el publicador y deja lo que necesitan las rutas.

import type { Database } from "better-sqlite3";
import { InterruptorSqlite, PersonasSqlite } from "../almacen/asistente/asistenteSqlite.js";
import { LectorSqlite } from "../almacen/asistente/lectorSqlite.js";
import { leerLasInstrucciones, leerSecretoDelAsistente } from "../archivosDelServidor.js";
import type { ConfiguracionDelAsistente } from "../configuracion.js";
import { HERRAMIENTAS_DE_GASTOS } from "../dominio/asistente/herramientas/gastos/index.js";
import { HERRAMIENTAS_DE_LUGAR } from "../dominio/asistente/herramientas/lugar/index.js";
import { HERRAMIENTAS_DE_PRESUPUESTO } from "../dominio/asistente/herramientas/presupuesto/index.js";
import { HERRAMIENTAS_DE_VIAJES } from "../dominio/asistente/herramientas/viajes.js";
import { RegistroDeHerramientas } from "../dominio/asistente/herramientas/registro.js";
import type { DependenciasDelAsistente } from "../http/asistente/rutas.js";
import type { Registro } from "../observabilidad/registro.js";
import { ClienteHttpDelAsistente } from "./clienteHttp.js";
import { Publicador } from "./publicador.js";

export interface AsistenteArmado {
  readonly dependencias: DependenciasDelAsistente;
  readonly publicador: Publicador;
}

/** Los secretos y las instrucciones se leen una vez al arrancar: si algo no sirve, el servidor no arranca y lo dice. */
export function armarElAsistente(config: ConfiguracionDelAsistente, db: Database, registro: Registro, ahora: () => number): AsistenteArmado {
  const credencial = leerSecretoDelAsistente(config.archivoCredencial, "la credencial del asistente");
  const secreto = leerSecretoDelAsistente(config.archivoSecretoDeHerramientas, "el secreto de las herramientas");
  const herramientas = new RegistroDeHerramientas([...HERRAMIENTAS_DE_VIAJES, ...HERRAMIENTAS_DE_GASTOS, ...HERRAMIENTAS_DE_PRESUPUESTO, ...HERRAMIENTAS_DE_LUGAR]);
  const personas = new PersonasSqlite(db);
  const interruptor = new InterruptorSqlite(db);
  const cliente = new ClienteHttpDelAsistente({ url: config.url, credencial });
  const publicador = new Publicador(
    cliente,
    { instrucciones: leerLasInstrucciones(), herramientas: herramientas.definiciones(), urlDeHerramientas: config.urlDeHerramientas, perfil: config.perfil },
    registro,
  );
  return {
    publicador,
    dependencias: {
      personas,
      interruptor,
      cliente,
      publicar: () => publicador.republicar(),
      ahora,
      interno: { secreto, herramientas, lector: new LectorSqlite(db), personas, interruptor, ahora },
    },
  };
}
