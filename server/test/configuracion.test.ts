import { describe, expect, it } from "vitest";
import { ErrorDeConfiguracion, leerConfiguracion } from "../src/configuracion.js";

const BASE = { DATA_DIR: "/data", ADJUNTOS_DIR: "/adjuntos", PEPPER_FILE: "/run/secrets/pepper" };
const mensaje = (env: Record<string, string | undefined>): string => {
  try {
    leerConfiguracion(env);
  } catch (e) {
    expect(e).toBeInstanceOf(ErrorDeConfiguracion);
    expect((e as Error).name).toBe("ErrorDeConfiguracion");
    return (e as Error).message;
  }
  return "sin error";
};

describe("leerConfiguracion", () => {
  it("con lo obligatorio usa los valores por defecto: puerto 8094, nivel info y sin versión mínima", () => {
    expect(leerConfiguracion(BASE)).toEqual({ puerto: 8094, dirDatos: "/data", dirAdjuntos: "/adjuntos", archivoPepper: "/run/secrets/pepper", nivelDeLog: "info", aceptarPepperNuevo: false });
  });

  it("lee todo lo que se informa", () => {
    const c = leerConfiguracion({ ...BASE, PORT: "9000", LOG_LEVEL: "debug", APP_MIN_VERSION: "0.2.0", ACEPTAR_PEPPER_NUEVO: " 1 " });
    expect(c).toEqual({ puerto: 9000, dirDatos: "/data", dirAdjuntos: "/adjuntos", archivoPepper: "/run/secrets/pepper", nivelDeLog: "debug", versionMinima: "0.2.0", aceptarPepperNuevo: true });
  });

  it("recorta los espacios de alrededor y trata un valor vacío como ausente en lo opcional", () => {
    const c = leerConfiguracion({ DATA_DIR: "  /data  ", ADJUNTOS_DIR: " /a ", PEPPER_FILE: " /p ", PORT: "  ", LOG_LEVEL: "", APP_MIN_VERSION: "   " });
    expect(c).toEqual({ puerto: 8094, dirDatos: "/data", dirAdjuntos: "/a", archivoPepper: "/p", nivelDeLog: "info", aceptarPepperNuevo: false });
    expect(leerConfiguracion({ ...BASE, PORT: " 8095 " }).puerto).toBe(8095);
  });

  it("el puerto debe ser un entero de 1 a 65535", () => {
    for (const bueno of ["1", "80", "8094", "65535"]) expect(leerConfiguracion({ ...BASE, PORT: bueno }).puerto).toBe(Number(bueno));
    for (const malo of ["0", "65536", "-1", "abc", "80x", "8e3", "1.5", "123456", "0x50", "８０", "9".repeat(30)]) {
      expect([malo, mensaje({ ...BASE, PORT: malo })]).toEqual([malo, `configuración inválida: PORT debe ser un número entre 1 y 65535 (llegó "${malo}")`]);
    }
  });

  it("DATA_DIR, ADJUNTOS_DIR y PEPPER_FILE son obligatorios y no pueden estar vacíos", () => {
    expect(mensaje({ ADJUNTOS_DIR: "/a", PEPPER_FILE: "/p" })).toBe("configuración inválida: falta DATA_DIR (la carpeta de los datos)");
    expect(mensaje({ DATA_DIR: "/d", PEPPER_FILE: "/p" })).toBe("configuración inválida: falta ADJUNTOS_DIR (la carpeta de los archivos adjuntos)");
    expect(mensaje({ DATA_DIR: "/d", ADJUNTOS_DIR: "/a" })).toBe("configuración inválida: falta PEPPER_FILE (el archivo con el valor secreto)");
    const vacios = mensaje({ DATA_DIR: "  ", ADJUNTOS_DIR: " ", PEPPER_FILE: "" });
    for (const parte of ["falta DATA_DIR", "falta ADJUNTOS_DIR", "falta PEPPER_FILE"]) expect(vacios).toContain(parte);
  });

  it("LOG_LEVEL debe ser un nivel conocido", () => {
    for (const nivel of ["debug", "info", "warn", "error", "silent", "WARN"]) expect(leerConfiguracion({ ...BASE, LOG_LEVEL: nivel }).nivelDeLog).toBe(nivel.toLowerCase());
    expect(mensaje({ ...BASE, LOG_LEVEL: "verbose" })).toContain('LOG_LEVEL inválido: "verbose"');
  });

  it("APP_MIN_VERSION debe ser una versión", () => {
    for (const buena of ["1", "0.2", "0.2.0", "1.2.3.4", "0.2.0-debug"]) expect(leerConfiguracion({ ...BASE, APP_MIN_VERSION: buena }).versionMinima).toBe(buena);
    for (const mala of ["abc", "1.2.3.4.5", "v1.0", "1."]) expect(mensaje({ ...BASE, APP_MIN_VERSION: mala })).toBe(`configuración inválida: APP_MIN_VERSION no es una versión (llegó "${mala}")`);
  });

  it("informa todos los problemas juntos, separados por punto y coma, para corregirlos de una vez", () => {
    const m = mensaje({ PORT: "x", LOG_LEVEL: "y", APP_MIN_VERSION: "z" });
    expect(m.startsWith("configuración inválida: ")).toBe(true);
    expect(m.split("; ")).toHaveLength(6);
    for (const parte of ["PORT", "DATA_DIR", "ADJUNTOS_DIR", "PEPPER_FILE", "LOG_LEVEL", "APP_MIN_VERSION"]) expect(m).toContain(parte);
  });

  it("ignora el resto del entorno y no lo copia", () => {
    const c = leerConfiguracion({ ...BASE, PATH: "/usr/bin", SECRETO: "x" });
    expect(Object.keys(c).sort()).toEqual(["aceptarPepperNuevo", "archivoPepper", "dirAdjuntos", "dirDatos", "nivelDeLog", "puerto"]);
  });

  it("BACKUP_DIR es opcional: se lee recortado y vacío es como ausente", () => {
    expect(leerConfiguracion({ ...BASE, BACKUP_DIR: " /backups " }).dirRespaldos).toBe("/backups");
    expect("dirRespaldos" in leerConfiguracion({ ...BASE, BACKUP_DIR: "  " })).toBe(false);
  });

  it("ACEPTAR_PEPPER_NUEVO solo admite 1 o vacío: cualquier otro valor es un error (no se acepta un pepper nuevo por descuido)", () => {
    expect(leerConfiguracion({ ...BASE, ACEPTAR_PEPPER_NUEVO: "" }).aceptarPepperNuevo).toBe(false);
    for (const malo of ["true", "si", "0", "yes", "11"]) {
      expect(() => leerConfiguracion({ ...BASE, ACEPTAR_PEPPER_NUEVO: malo }), malo).toThrow(/ACEPTAR_PEPPER_NUEVO solo puede ser 1/);
    }
  });
});

describe("los datos de la app para la página de invitación y assetlinks", () => {
  const HUELLA = "AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99";
  const APP = { APP_PAQUETE: "ar.ejemplo.cuaderno", APP_HUELLAS_SHA256: HUELLA, APP_ESQUEMA: "cuaderno" };

  it("sin ninguno de los datos no hay página ni assetlinks (la configuración sigue siendo válida)", () => {
    expect(leerConfiguracion(BASE).enlacesDeApp).toBeUndefined();
  });

  it("lee el paquete, las huellas, el esquema y, si está, la dirección de descarga", () => {
    expect(leerConfiguracion({ ...BASE, ...APP }).enlacesDeApp).toEqual({ paquete: "ar.ejemplo.cuaderno", huellas: [HUELLA], esquema: "cuaderno" });
    expect(leerConfiguracion({ ...BASE, ...APP, APP_DESCARGA_URL: " https://ejemplo.org/app " }).enlacesDeApp?.descarga).toBe("https://ejemplo.org/app");
  });

  it("acepta varias huellas separadas por coma y las pasa a mayúsculas", () => {
    const otra = HUELLA.toLowerCase().replaceAll("aa", "11");
    const c = leerConfiguracion({ ...BASE, ...APP, APP_HUELLAS_SHA256: ` ${HUELLA} , ${otra} ` });
    expect(c.enlacesDeApp?.huellas).toEqual([HUELLA, otra.toUpperCase()]);
  });

  it("van todos juntos: con el paquete faltan las huellas y el esquema, y sin el paquete sobran", () => {
    expect(mensaje({ ...BASE, APP_PAQUETE: "ar.ejemplo.cuaderno" })).toMatch(/falta APP_HUELLAS_SHA256.*falta APP_ESQUEMA/);
    expect(mensaje({ ...BASE, APP_ESQUEMA: "cuaderno", APP_HUELLAS_SHA256: HUELLA })).toMatch(/APP_HUELLAS_SHA256 sin APP_PAQUETE.*APP_ESQUEMA sin APP_PAQUETE/);
    expect(mensaje({ ...BASE, APP_DESCARGA_URL: "https://ejemplo.org" })).toMatch(/APP_DESCARGA_URL sin APP_PAQUETE/);
  });

  it("una huella repetida cuenta una vez y una coma de más o una huella vacía entre comas es un error", () => {
    expect(leerConfiguracion({ ...BASE, ...APP, APP_HUELLAS_SHA256: `${HUELLA},${HUELLA.toLowerCase()}` }).enlacesDeApp?.huellas).toEqual([HUELLA]);
    for (const mal of [`${HUELLA},`, `${HUELLA},,${HUELLA}`, `,${HUELLA}`]) expect(mensaje({ ...BASE, ...APP, APP_HUELLAS_SHA256: mal }), mal).toMatch(/huella que no es SHA-256/);
  });

  it("el error de una dirección de descarga con usuario y clave no repite la clave", () => {
    const texto = mensaje({ ...BASE, ...APP, APP_DESCARGA_URL: "https://usuario:SecretoDeLaClave@ejemplo.org/app" });
    expect(texto).toMatch(/APP_DESCARGA_URL debe ser una dirección https sin usuario ni clave/);
    expect(texto).not.toMatch(/SecretoDeLaClave|usuario:/);
  });

  it("rechaza lo que no tiene la forma de cada dato", () => {
    expect(mensaje({ ...BASE, ...APP, APP_PAQUETE: "sinpunto" })).toMatch(/APP_PAQUETE no es un paquete de Android/);
    expect(mensaje({ ...BASE, ...APP, APP_HUELLAS_SHA256: "AA:BB" })).toMatch(/huella que no es SHA-256/);
    expect(mensaje({ ...BASE, ...APP, APP_HUELLAS_SHA256: HUELLA.replaceAll(":", "") })).toMatch(/huella que no es SHA-256/);
    for (const mal of ["https", "http", "javascript", "data", "file", "intent", "content", "blob", "view-source", "mailto", "tel", "market", "android-app", "ws", "jar", "Cuaderno", "1app", "con espacio", "a://b"]) expect(mensaje({ ...BASE, ...APP, APP_ESQUEMA: mal }), mal).toMatch(/APP_ESQUEMA no es un esquema propio válido/);
    for (const mal of ["http://ejemplo.org", "ejemplo.org", "javascript:alert(1)", "ftp://ejemplo.org", "https://usuario:clave@ejemplo.org", "https://usuario@ejemplo.org"]) expect(mensaje({ ...BASE, ...APP, APP_DESCARGA_URL: mal }), mal).toMatch(/APP_DESCARGA_URL debe ser una dirección https sin usuario ni clave/);
  });
});


describe("leerConfiguracion: el asistente", () => {
  const ASISTENTE = {
    ASISTENTE_URL: "http://asistente:8095",
    ASISTENTE_CREDENCIAL_FILE: "/run/secrets/asistente_credencial",
    ASISTENTE_SECRETO_HERRAMIENTAS_FILE: "/run/secrets/asistente_herramientas",
    ASISTENTE_URL_HERRAMIENTAS: "http://cuaderno-server:8094/interno/asistente/herramientas",
    ASISTENTE_PERFIL: "estandar",
  };

  it("sin ninguna variable del asistente, no hay asistente", () => {
    expect(leerConfiguracion(BASE).asistente).toBeUndefined();
  });

  it("con todas, lee el asistente; los secretos se piden como archivos, nunca como valores", () => {
    expect(leerConfiguracion({ ...BASE, ...ASISTENTE }).asistente).toEqual({
      url: "http://asistente:8095",
      archivoCredencial: "/run/secrets/asistente_credencial",
      archivoSecretoDeHerramientas: "/run/secrets/asistente_herramientas",
      urlDeHerramientas: "http://cuaderno-server:8094/interno/asistente/herramientas",
      perfil: "estandar",
    });
  });

  it("recorta los espacios y una dirección con barra final queda sin ella", () => {
    const a = leerConfiguracion({ ...BASE, ...ASISTENTE, ASISTENTE_URL: "  http://asistente:8095/  ", ASISTENTE_PERFIL: " estandar " }).asistente;
    expect(a?.url).toBe("http://asistente:8095");
    expect(a?.perfil).toBe("estandar");
  });

  it("los datos del asistente van juntos: si falta uno, dice cuál", () => {
    for (const nombre of Object.keys(ASISTENTE)) {
      const { [nombre]: _quitado, ...resto } = ASISTENTE as Record<string, string>;
      const m = mensaje({ ...BASE, ...resto });
      expect(m, nombre).toContain(nombre === "ASISTENTE_URL" ? "sin ASISTENTE_URL" : `falta ${nombre}`);
    }
  });

  it("las direcciones tienen que ser http o https, sin usuario ni clave, y no repiten lo que llegó", () => {
    for (const mala of ["asistente:8095", "ftp://asistente", "http://usuario:clave@asistente:8095", "http://:solo-clave@asistente:8095", "javascript:alert(1)", "http://"]) {
      const m = mensaje({ ...BASE, ...ASISTENTE, ASISTENTE_URL: mala });
      expect(m, mala).toContain("ASISTENTE_URL debe ser una dirección http o https sin usuario ni clave");
      expect(m).not.toContain("clave@");
      expect(m).not.toContain("solo-clave");
    }
    expect(mensaje({ ...BASE, ...ASISTENTE, ASISTENTE_URL_HERRAMIENTAS: "ftp://x" })).toContain("ASISTENTE_URL_HERRAMIENTAS debe ser una dirección http o https sin usuario ni clave");
  });

  it("el perfil es un nombre simple", () => {
    for (const malo of ["con espacio", "a/b", "x".repeat(101), "ñ"]) {
      expect(mensaje({ ...BASE, ...ASISTENTE, ASISTENTE_PERFIL: malo }), malo).toContain("ASISTENTE_PERFIL no es un nombre de perfil");
    }
  });
});
