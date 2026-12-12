// La configuración del servidor, leída del entorno y validada de una vez: si algo está mal, el servidor no arranca y dice todo lo que falta.

import { parsearVersion } from "./http/versiones.js";
import { leerNivel, type Nivel } from "./observabilidad/registro.js";

export interface Configuracion {
  /** Puerto en el que escucha. */
  readonly puerto: number;
  /** Carpeta de los datos (debe existir): ahí vive `cuaderno.db`. */
  readonly dirDatos: string;
  /** Carpeta de los archivos de los adjuntos (debe existir). */
  readonly dirAdjuntos: string;
  /** Archivo con el valor secreto de las huellas de códigos e IP. */
  readonly archivoPepper: string;
  readonly nivelDeLog: Nivel | "silent";
  /** Versión mínima de la app; sin valor, no se exige ninguna. */
  readonly versionMinima?: string;
  /** Acepta un pepper distinto del que usó la base (borra invitaciones pendientes e intentos). Solo para cambiarlo a propósito. */
  readonly aceptarPepperNuevo: boolean;
  /** Carpeta de los respaldos de la base (debe existir); sin valor no hay respaldos automáticos antes de migrar. */
  readonly dirRespaldos?: string;
  /** Los datos de la app para la página de invitación y la verificación de enlaces de Android; sin ellos esas rutas no existen. */
  readonly enlacesDeApp?: EnlacesDeApp;
  /** El asistente: dónde está el servicio que lo atiende y con qué secretos; sin estos datos no hay asistente. */
  readonly asistente?: ConfiguracionDelAsistente;
}

/** Lo que el servidor necesita para hablar con el servicio del asistente y para que este le pida datos. Los secretos son archivos, nunca valores. */
export interface ConfiguracionDelAsistente {
  /** Dirección del servicio, sin barra final. */
  readonly url: string;
  readonly archivoCredencial: string;
  readonly archivoSecretoDeHerramientas: string;
  /** La dirección con la que el servicio llama de vuelta a este servidor para consultar datos. */
  readonly urlDeHerramientas: string;
  /** El perfil con el que el servicio atiende al asistente (qué tan a fondo contesta). */
  readonly perfil: string;
}

/** Los datos de la app para la página de invitación (/unirse) y la verificación de enlaces de Android (/.well-known/assetlinks.json). */
export interface EnlacesDeApp {
  /** El paquete de la app que se abre con los enlaces de /unirse. */
  readonly paquete: string;
  /** Huellas SHA-256 públicas del certificado con el que se firma la app (las ve cualquiera en el APK publicado). */
  readonly huellas: readonly string[];
  /** El esquema propio de la app (`cuaderno` en `cuaderno://unirse#CODIGO`): lo usa el botón «Abrir en la app». */
  readonly esquema: string;
  /** Dónde bajar la app (https, sin usuario ni clave); sin valor, la página no ofrece la descarga. */
  readonly descarga?: string;
}

export class ErrorDeConfiguracion extends Error {
  constructor(mensaje: string) {
    super(mensaje);
    this.name = "ErrorDeConfiguracion";
  }
}

const PUERTO_POR_DEFECTO = 8094;

/** `PORT`, `DATA_DIR`, `ADJUNTOS_DIR`, `PEPPER_FILE`, `LOG_LEVEL`, `APP_MIN_VERSION`, `ACEPTAR_PEPPER_NUEVO`, `BACKUP_DIR` y los de la app (`APP_PAQUETE`, `APP_HUELLAS_SHA256`, `APP_ESQUEMA`, `APP_DESCARGA_URL`); lanza `ErrorDeConfiguracion` con todos los problemas juntos. */
export function leerConfiguracion(env: Readonly<Record<string, string | undefined>>): Configuracion {
  const errores: string[] = [];
  const valor = (nombre: string): string => (env[nombre] ?? "").trim();

  let puerto = PUERTO_POR_DEFECTO;
  if (valor("PORT") !== "") {
    puerto = /^\d+$/.test(valor("PORT")) ? Number(valor("PORT")) : 0;
    if (puerto < 1 || puerto > 65535) errores.push(`PORT debe ser un número entre 1 y 65535 (llegó "${valor("PORT")}")`);
  }
  const dirDatos = valor("DATA_DIR");
  if (dirDatos === "") errores.push("falta DATA_DIR (la carpeta de los datos)");
  const dirAdjuntos = valor("ADJUNTOS_DIR");
  if (dirAdjuntos === "") errores.push("falta ADJUNTOS_DIR (la carpeta de los archivos adjuntos)");
  const archivoPepper = valor("PEPPER_FILE");
  if (archivoPepper === "") errores.push("falta PEPPER_FILE (el archivo con el valor secreto)");
  let nivelDeLog: Configuracion["nivelDeLog"] = "info";
  try {
    nivelDeLog = leerNivel(env.LOG_LEVEL);
  } catch (e) {
    errores.push((e as Error).message);
  }
  const versionMinima = valor("APP_MIN_VERSION");
  if (versionMinima !== "" && parsearVersion(versionMinima) === null) errores.push(`APP_MIN_VERSION no es una versión (llegó "${versionMinima}")`);

  const pepperNuevo = valor("ACEPTAR_PEPPER_NUEVO");
  if (pepperNuevo !== "" && pepperNuevo !== "1") errores.push(`ACEPTAR_PEPPER_NUEVO solo puede ser 1 o vacío (llegó "${pepperNuevo}")`);

  const enlacesDeApp = leerEnlacesDeApp(valor, errores);
  const asistente = leerAsistente(valor, errores);

  if (errores.length > 0) throw new ErrorDeConfiguracion(`configuración inválida: ${errores.join("; ")}`);
  const dirRespaldos = valor("BACKUP_DIR");
  return {
    puerto,
    dirDatos,
    dirAdjuntos,
    archivoPepper,
    nivelDeLog,
    aceptarPepperNuevo: pepperNuevo === "1",
    ...(versionMinima === "" ? {} : { versionMinima }),
    ...(dirRespaldos === "" ? {} : { dirRespaldos }),
    ...(enlacesDeApp === undefined ? {} : { enlacesDeApp }),
    ...(asistente === undefined ? {} : { asistente }),
  };
}

const PAQUETE = /^[A-Za-z][A-Za-z0-9_]*(\.[A-Za-z][A-Za-z0-9_]*)+$/;
const HUELLA = /^([0-9A-F]{2}:){31}[0-9A-F]{2}$/;
const ESQUEMA = /^[a-z][a-z0-9+.-]*$/;
// esquemas que el navegador o el sistema interpretan por sí mismos: no son el de una app propia
const ESQUEMAS_AJENOS = new Set([
  "http", "https", "javascript", "data", "file", "blob", "vbscript", "intent", "content", "about", "ftp", "ws", "wss", "view-source", "filesystem", "jar",
  "mailto", "tel", "sms", "market", "android-app", "chrome",
]);

/**
 * Los datos de la app (`APP_PAQUETE`, `APP_HUELLAS_SHA256` separadas por coma, `APP_ESQUEMA` y, opcional, `APP_DESCARGA_URL`): todo o nada.
 * Sin `APP_PAQUETE` no se sirven la página de invitación ni `assetlinks.json`; con él, faltan las huellas y el esquema o es un error.
 */
function leerEnlacesDeApp(valor: (nombre: string) => string, errores: string[]): EnlacesDeApp | undefined {
  const paquete = valor("APP_PAQUETE");
  const huellasCrudas = valor("APP_HUELLAS_SHA256");
  const esquema = valor("APP_ESQUEMA");
  const descarga = valor("APP_DESCARGA_URL");
  if (paquete === "") {
    for (const nombre of ["APP_HUELLAS_SHA256", "APP_ESQUEMA", "APP_DESCARGA_URL"]) {
      if (valor(nombre) !== "") errores.push(`${nombre} sin APP_PAQUETE (los datos de la app van juntos)`);
    }
    return undefined;
  }
  const antes = errores.length;
  if (!PAQUETE.test(paquete)) errores.push(`APP_PAQUETE no es un paquete de Android (llegó "${paquete}")`);
  if (huellasCrudas === "") errores.push("falta APP_HUELLAS_SHA256 (las huellas SHA-256 del certificado de la app, separadas por coma)");
  const huellas = huellasCrudas === "" ? [] : [...new Set(huellasCrudas.split(",").map((h) => h.trim().toUpperCase()))];
  for (const huella of huellas) if (!HUELLA.test(huella)) errores.push(`APP_HUELLAS_SHA256 tiene una huella que no es SHA-256 con dos puntos (llegó "${huella}")`);
  if (esquema === "") errores.push("falta APP_ESQUEMA (el esquema propio de la app, por ejemplo cuaderno)");
  else if (!ESQUEMA.test(esquema) || ESQUEMAS_AJENOS.has(esquema)) errores.push(`APP_ESQUEMA no es un esquema propio válido (llegó "${esquema}")`);
  if (descarga !== "") {
    let valida = false;
    try {
      const url = new URL(descarga);
      valida = url.protocol === "https:" && url.username === "" && url.password === "";
    } catch {
      valida = false;
    }
    if (!valida) // no se repite el valor: puede traer una clave y no debe quedar en el registro del arranque
    errores.push("APP_DESCARGA_URL debe ser una dirección https sin usuario ni clave");
  }
  if (errores.length > antes) return undefined;
  return { paquete, huellas, esquema, ...(descarga === "" ? {} : { descarga }) };
}

const PERFIL = /^[A-Za-z0-9._-]{1,100}$/;

/** Una dirección http o https sin usuario ni clave. */
function direccionValida(texto: string): URL | null {
  try {
    const url = new URL(texto);
    return (url.protocol === "http:" || url.protocol === "https:") && url.hostname !== "" && url.username === "" && url.password === "" ? url : null;
  } catch {
    return null;
  }
}

/**
 * Los datos del asistente (`ASISTENTE_URL`, `ASISTENTE_CREDENCIAL_FILE`, `ASISTENTE_SECRETO_HERRAMIENTAS_FILE`,
 * `ASISTENTE_URL_HERRAMIENTAS` y `ASISTENTE_PERFIL`): todo o nada. Sin `ASISTENTE_URL` no hay asistente; con ella, falta alguno o es un error.
 */
function leerAsistente(valor: (nombre: string) => string, errores: string[]): ConfiguracionDelAsistente | undefined {
  const otros = ["ASISTENTE_CREDENCIAL_FILE", "ASISTENTE_SECRETO_HERRAMIENTAS_FILE", "ASISTENTE_URL_HERRAMIENTAS", "ASISTENTE_PERFIL"];
  const url = valor("ASISTENTE_URL");
  if (url === "") {
    for (const nombre of otros) if (valor(nombre) !== "") errores.push(`${nombre} sin ASISTENTE_URL (los datos del asistente van juntos)`);
    return undefined;
  }
  const antes = errores.length;
  for (const nombre of otros) if (valor(nombre) === "") errores.push(`falta ${nombre} (los datos del asistente van juntos)`);
  // las direcciones pueden traer una clave: no se repite lo que llegó
  if (direccionValida(url) === null) errores.push("ASISTENTE_URL debe ser una dirección http o https sin usuario ni clave");
  const urlDeHerramientas = valor("ASISTENTE_URL_HERRAMIENTAS");
  if (urlDeHerramientas !== "" && direccionValida(urlDeHerramientas) === null) errores.push("ASISTENTE_URL_HERRAMIENTAS debe ser una dirección http o https sin usuario ni clave");
  const perfil = valor("ASISTENTE_PERFIL");
  if (perfil !== "" && !PERFIL.test(perfil)) errores.push("ASISTENTE_PERFIL no es un nombre de perfil (letras, números, punto, guion y guion bajo)");
  if (errores.length > antes) return undefined;
  return {
    url: url.replace(/\/+$/, ""),
    archivoCredencial: valor("ASISTENTE_CREDENCIAL_FILE"),
    archivoSecretoDeHerramientas: valor("ASISTENTE_SECRETO_HERRAMIENTAS_FILE"),
    urlDeHerramientas,
    perfil,
  };
}
