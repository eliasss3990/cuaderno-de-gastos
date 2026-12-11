// Arma el asistente del servidor: lee sus secretos y sus instrucciones, crea el cliente y el publicador y deja lo que necesitan las rutas.

import type { Database } from "better-sqlite3";
import { InterruptorSqlite, PersonasSqlite } from "../almacen/asistente/asistenteSqlite.js";
import { leerLasInstrucciones, leerSecretoDelAsistente } from "../archivosDelServidor.js";
import type { ConfiguracionDelAsistente } from "../configuracion.js";
import type { HerramientaPublicada } from "../dominio/asistente/cliente.js";
import type { DependenciasDelAsistente } from "../http/asistente/rutas.js";
import type { Registro } from "../observabilidad/registro.js";
import { ClienteHttpDelAsistente } from "./clienteHttp.js";
import { Publicador } from "./publicador.js";

export interface AsistenteArmado {
  readonly dependencias: DependenciasDelAsistente;
  readonly publicador: Publicador;
}

/** Los secretos y las instrucciones se leen una vez al arrancar: si algo no sirve, el servidor no arranca y lo dice. */
export function armarElAsistente(config: ConfiguracionDelAsistente, herramientas: readonly HerramientaPublicada[], db: Database, registro: Registro, ahora: () => number): AsistenteArmado {
  const credencial = leerSecretoDelAsistente(config.archivoCredencial, "la credencial del asistente");
  leerSecretoDelAsistente(config.archivoSecretoDeHerramientas, "el secreto de las herramientas");
  const cliente = new ClienteHttpDelAsistente({ url: config.url, credencial });
  const publicador = new Publicador(
    cliente,
    { instrucciones: leerLasInstrucciones(), herramientas, urlDeHerramientas: config.urlDeHerramientas, perfil: config.perfil },
    registro,
  );
  return {
    publicador,
    dependencias: { personas: new PersonasSqlite(db), interruptor: new InterruptorSqlite(db), cliente, publicar: () => publicador.republicar(), ahora },
  };
}
