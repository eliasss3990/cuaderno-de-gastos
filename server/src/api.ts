// La API HTTP del servidor: arma Fastify con sus hooks y rutas. No lee el entorno ni abre la base: recibe el servicio, el
// registro y las métricas ya armados (el arranque real los cablea).

import { randomUUID } from "node:crypto";
import Fastify, { type FastifyInstance } from "fastify";
import type { ServicioDeAdjuntos } from "./dominio/adjuntos/servicioAdjuntos.js";
import type { LimiteDeSubidas } from "./http/limiteDeSubidas.js";
import type { ServicioDeIdentidad } from "./dominio/identidad/servicioIdentidad.js";
import type { CanalEnVivo } from "./dominio/operaciones/canalEnVivo.js";
import type { ServicioDeSincronizacion } from "./dominio/operaciones/sincronizacion.js";
import type { Metricas } from "./observabilidad/metricas.js";
import type { Registro } from "./observabilidad/registro.js";
import { exigirVersion } from "./http/autenticacion.js";
import { crearManejadorDeErrores, manejarNoEncontrado } from "./http/errores.js";
import { crearRegistroDePedidos, instalarPedidos } from "./http/pedidos.js";
import { rutasDelAsistente, type DependenciasDelAsistente } from "./http/asistente/rutas.js";
import { rutasDeAdjuntos } from "./http/rutasAdjuntos.js";
import { rutasDeIdentidad } from "./http/rutasIdentidad.js";
import type { EnlacesDeApp } from "./configuracion.js";
import { rutasPublicas } from "./http/rutasPublicas.js";
import { rutasDeSincronizacion } from "./http/rutasSincronizacion.js";
import { parsearVersion } from "./http/versiones.js";

export interface DependenciasApi {
  readonly servicio: ServicioDeIdentidad;
  readonly sincronizacion: ServicioDeSincronizacion;
  readonly adjuntos: ServicioDeAdjuntos;
  /** Cuántas subidas de archivos se atienden a la vez; por defecto, el de `LimiteDeSubidas`. */
  readonly limiteDeSubidas?: LimiteDeSubidas;
  /** Si queda poco disco libre: la salud responde `alerta` (sigue siendo 200, para que Docker no reinicie el servicio). */
  readonly discoEnAlerta?: () => boolean;
  /**
   * Se llama después de cada escritura que salió bien (todo lo que no es GET ni HEAD, con estado menor a 400). Puede avisar de más
   * (un OPTIONS, un lote todo duplicado), nunca de menos: solo provoca una medición extra.
   */
  readonly alEscribir?: () => void;
  /** El mismo canal que usa `sincronizacion` para avisar; la API lo cierra al apagarse. */
  readonly canal: CanalEnVivo;
  /** Cada cuántos milisegundos se escribe un latido en el canal en vivo; por defecto 20 s. */
  readonly latidoMs?: number;
  /** Reloj del servidor en milisegundos (la hora que se informa a las apps); por defecto `Date.now`. */
  readonly ahora?: () => number;
  readonly registro: Registro;
  readonly metricas: Metricas;
  /** `APP_MIN_VERSION`: por debajo de esta versión de la app se responde 426. Sin valor, no se exige ninguna. */
  readonly versionMinima?: string;
  /** Reloj monotónico en milisegundos para medir los pedidos; por defecto `performance.now`. */
  readonly reloj?: () => number;
  /** Los datos de la app para la página de invitación y la verificación de enlaces de Android; sin ellos esas rutas no existen (404). */
  readonly enlacesDeApp?: EnlacesDeApp;
  /** El asistente; sin él, solo existe la consulta de estado (dice que no hay asistente). */
  readonly asistente?: DependenciasDelAsistente;
}

export function construirApi(dep: DependenciasApi): FastifyInstance {
  const minima = parsearVersion(dep.versionMinima ?? "0.0.0");
  if (minima === null) throw new RangeError(`APP_MIN_VERSION inválida: "${String(dep.versionMinima)}"`);

  const manejarError = crearManejadorDeErrores(dep.registro);
  const pedidos = crearRegistroDePedidos(dep.registro, dep.metricas, dep.reloj ?? (() => performance.now()));
  const app = Fastify({
    logger: false, // los pedidos se registran por plantilla de ruta (http/pedidos.ts), no con el registro de Fastify
    genReqId: () => randomUUID(),
    bodyLimit: 16 * 1024, // las rutas que reciben más (operaciones, adjuntos) lo suben
    // los errores del enrutador (una URL mal codificada o con un parámetro larguísimo) salen antes de los hooks: se completan acá
    frameworkErrors: (error, request, reply) => {
      pedidos.iniciar(request);
      void reply.header("cache-control", "private, no-store");
      manejarError(error, request, reply);
      pedidos.terminar(request, reply.statusCode);
    },
    // sin esto Fastify convierte tipos y borra los campos de más en silencio
    ajv: { customOptions: { coerceTypes: false, removeAdditional: false, useDefaults: false } },
  });

  instalarPedidos(app, pedidos);
  app.addHook("onRequest", exigirVersion(minima));
  app.addHook("onSend", (_request, reply, carga, hecho) => {
    if (!reply.hasHeader("cache-control")) void reply.header("cache-control", "private, no-store");
    hecho(null, carga);
  });
  app.addHook("onResponse", (request, reply, hecho) => {
    // ligar una persona o consultar datos para el asistente no cambia lo que ocupa el servidor: no vale una medición del disco
    const delAsistente = request.url.startsWith("/interno/") || request.url.startsWith("/v1/asistente/");
    if (request.method !== "GET" && request.method !== "HEAD" && reply.statusCode < 400 && !delAsistente) dep.alEscribir?.();
    hecho();
  });
  app.setErrorHandler(manejarError);
  app.setNotFoundHandler(manejarNoEncontrado);

  app.get("/healthz", () => ({ estado: dep.discoEnAlerta?.() === true ? "alerta" : "ok" }));
  if (dep.enlacesDeApp !== undefined) rutasPublicas(app, dep.enlacesDeApp);
  rutasDeIdentidad(app, dep.servicio, dep.canal, (tripId) => dep.canal.notificar(tripId, dep.sincronizacion.cabezaDelViaje(tripId)));
  rutasDeAdjuntos(app, {
    identidad: dep.servicio,
    adjuntos: dep.adjuntos,
    metricas: dep.metricas,
    ...(dep.limiteDeSubidas === undefined ? 
      {} 
      : { limite: dep.limiteDeSubidas }
    ),
  });
  rutasDelAsistente(app, dep.servicio, dep.asistente);
  // al apagar, los canales abiertos se cierran antes de esperar a que terminen los pedidos (si no, el cierre aguardaría el plazo entero)
  app.addHook("preClose", () => {
    dep.canal.cerrarTodo();
  });
  rutasDeSincronizacion(app, { identidad: dep.servicio, sincronizacion: dep.sincronizacion, canal: dep.canal, metricas: dep.metricas, ahora: dep.ahora ?? Date.now, ...(dep.latidoMs === undefined ? {} : { latidoMs: dep.latidoMs }) });
  return app;
}
