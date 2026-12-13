// Le publica al servicio del asistente cómo debe comportarse y qué datos puede pedir. Si el servicio no está, el servidor sigue y
// reintenta con espera creciente; mientras no salga, el asistente contesta que no está disponible.

import { createHash } from "node:crypto";
import { ErrorDelAsistente, type ClienteDelAsistente, type ConfiguracionPublicada, type HerramientaPublicada } from "../dominio/asistente/cliente.js";
import type { Registro } from "../observabilidad/registro.js";

export interface DatosAPublicar {
  readonly instrucciones: string;
  readonly herramientas: readonly HerramientaPublicada[];
  readonly urlDeHerramientas: string;
  readonly perfil: string;
}

/** Una huella corta de lo que se publica: cambia cuando cambia cualquier parte, así se ve qué versión tiene el servicio. */
export function versionDe(datos: DatosAPublicar): string {
  return createHash("sha256").update(JSON.stringify([datos.instrucciones, datos.herramientas, datos.urlDeHerramientas, datos.perfil])).digest("hex").slice(0, 16);
}

export function armarConfiguracion(datos: DatosAPublicar): ConfiguracionPublicada {
  return {
    instrucciones: datos.instrucciones,
    herramientas: datos.herramientas,
    url_herramientas: datos.urlDeHerramientas,
    modelo: datos.perfil,
    version: versionDe(datos),
  };
}

export interface OpcionesDelPublicador {
  /** Primera espera tras un fallo; se duplica en cada fallo seguido hasta `esperaMaximaMs`. */
  readonly esperaInicialMs?: number;
  readonly esperaMaximaMs?: number;
}

export class Publicador {
  private publicada = false;
  private detenido = false;
  private enCurso: Promise<boolean> | null = null;
  private temporizador: ReturnType<typeof setTimeout> | null = null;
  private fallosSeguidos = 0;
  private readonly control = new AbortController();

  constructor(
    private readonly cliente: ClienteDelAsistente,
    private readonly datos: DatosAPublicar,
    private readonly registro: Registro,
    private readonly opciones: OpcionesDelPublicador = {},
  ) {}

  /** ¿El servicio ya tiene la configuración de este servidor? */
  get lista(): boolean {
    return this.publicada;
  }

  /** Empieza a publicar sin esperar: el arranque no depende del servicio. */
  iniciar(): void {
    void this.republicar();
  }

  /** Publica ahora (por ejemplo, porque el servicio dijo que perdió la configuración). Dos pedidos a la vez comparten un solo intento. */
  republicar(): Promise<boolean> {
    if (this.detenido) return Promise.resolve(false);
    this.enCurso ??= this.intentar().finally(() => {
      this.enCurso = null;
    });
    return this.enCurso;
  }

  detener(): void {
    this.detenido = true;
    this.control.abort();
    if (this.temporizador !== null) clearTimeout(this.temporizador);
    this.temporizador = null;
  }

  private async intentar(): Promise<boolean> {
    if (this.temporizador !== null) clearTimeout(this.temporizador);
    this.temporizador = null;
    try {
      await this.cliente.publicar(armarConfiguracion(this.datos), this.control.signal);
      this.publicada = true;
      this.fallosSeguidos = 0;
      this.registro.info("asistente_publicado", { version: versionDe(this.datos), herramientas: this.datos.herramientas.length });
      return true;
    } catch (e) {
      if (this.detenido) return false;
      this.publicada = false;
      this.fallosSeguidos += 1;
      // el motivo es un código nuestro, nunca el texto del servicio; el campo no se llama `codigo` porque el registro oculta ese nombre
      this.registro.warn("asistente_publicacion_fallo", { motivo: e instanceof ErrorDelAsistente ? e.codigo : "error_interno", seguidos: this.fallosSeguidos });
      this.programar();
      return false;
    }
  }

  private programar(): void {
    const inicial = this.opciones.esperaInicialMs ?? 1000;
    const maxima = this.opciones.esperaMaximaMs ?? 60_000;
    const espera = Math.min(inicial * 2 ** (this.fallosSeguidos - 1), maxima);
    this.temporizador = setTimeout(() => void this.republicar(), espera);
    this.temporizador.unref();
  }
}
