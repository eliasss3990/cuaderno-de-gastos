// Lo que el servidor necesita del servicio que atiende el chat del asistente, sin saber cómo se le habla. Los códigos de error
// que ve la app son los de acá, siempre en el vocabulario del asistente: nunca los del servicio de atrás.

import type { PropuestaDelCelular } from "./propuestas.js";

export type CodigoDelAsistente = "asistente_no_disponible" | "asistente_saturado" | "asistente_ocupado" | "contexto_excedido" | "no_reintentable" | "error_interno";

export const ESTADO_DE_CODIGO: Readonly<Record<CodigoDelAsistente, number>> = {
  asistente_no_disponible: 503,
  asistente_saturado: 503,
  asistente_ocupado: 409,
  contexto_excedido: 422,
  no_reintentable: 409,
  error_interno: 500,
};

export const MENSAJE_DE_CODIGO: Readonly<Record<CodigoDelAsistente, string>> = {
  asistente_no_disponible: "El asistente no está disponible ahora",
  asistente_saturado: "El asistente está ocupado, probá en un momento",
  asistente_ocupado: "Todavía estoy respondiendo la pregunta anterior",
  contexto_excedido: "Ese mensaje es demasiado largo para este chat",
  no_reintentable: "Ese mensaje ya no se puede reintentar",
  error_interno: "No pude contestar",
};

/** Un fallo al hablar con el servicio. `sinConfiguracion`: el servicio perdió lo que se le publicó y hay que publicarlo de nuevo. */
export class ErrorDelAsistente extends Error {
  constructor(
    readonly codigo: CodigoDelAsistente,
    readonly sinConfiguracion = false,
  ) {
    super(MENSAJE_DE_CODIGO[codigo]);
    this.name = "ErrorDelAsistente";
  }
}

/** De lo que dice el servicio de atrás a lo que entiende la app. Lo que no se conoce es un error interno, no se repite tal cual. */
export function traducirCodigo(codigoDelServicio: string): CodigoDelAsistente {
  switch (codigoDelServicio) {
    case "chat_ocupado":
      return "asistente_ocupado";
    case "gateway_ocupado":
    case "cupo_agotado":
      return "asistente_saturado";
    case "contexto_excedido":
      return "contexto_excedido";
    case "no_reintentable":
      return "no_reintentable";
    case "sin_configuracion":
    case "proveedor_no_disponible":
    case "credencial_invalida":
    case "modelo_no_disponible":
    case "ruta_inexistente":
      return "asistente_no_disponible";
    default:
      return "error_interno";
  }
}

/** Lo que la app manda en cada mensaje. */
export interface MensajeAlAsistente {
  /** Se reutiliza al reintentar: así el mismo mensaje no se duplica. */
  readonly id_cliente: string;
  readonly texto: string;
  /** Lo que se sabe en este momento (fecha, nombre, viaje en pantalla): el servicio lo usa pero no lo guarda. */
  readonly datos?: Readonly<Record<string, unknown>>;
}

export type EventoDeRespuesta =
  | { readonly tipo: "texto"; readonly parte: string }
  | { readonly tipo: "herramienta"; readonly nombre: string }
  | { readonly tipo: "fin"; readonly orden: number }
  | { readonly tipo: "error"; readonly codigo: CodigoDelAsistente }
  | { readonly tipo: "propuesta"; readonly propuesta: PropuestaDelCelular }
  /** Una señal de vida del servicio, para que nadie corte la conexión durante un silencio. */
  | { readonly tipo: "latido" };

export interface MensajeDelChat {
  readonly orden: number;
  readonly id_cliente: string;
  readonly rol: "usuario" | "asistente";
  readonly texto: string;
  readonly estado: "en_curso" | "completo" | "fallido";
  readonly creado_en: number;
}

export interface HistorialDelChat {
  readonly respondiendo: boolean;
  readonly mensajes: readonly MensajeDelChat[];
}

export interface HerramientaPublicada {
  readonly nombre: string;
  readonly descripcion: string;
  readonly parametros: Readonly<Record<string, unknown>>;
}

/** Lo que se le publica al servicio: cómo debe comportarse el asistente y qué datos puede pedir. */
export interface ConfiguracionPublicada {
  readonly instrucciones: string;
  readonly herramientas: readonly HerramientaPublicada[];
  readonly url_herramientas: string;
  readonly modelo: string;
  readonly version: string;
}

export interface ClienteDelAsistente {
  /**
   * Manda el mensaje y devuelve la respuesta en partes. Los rechazos que llegan antes de empezar (ocupado, sin configuración…)
   * se lanzan como `ErrorDelAsistente`; una vez empezada, un fallo llega como evento `error`. La respuesta siempre termina en
   * `fin` o `error`. Al abortarse la señal se deja de leer; el servicio igual termina y guarda su respuesta.
   */
  enviar(persona: string, mensaje: MensajeAlAsistente, senal: AbortSignal): Promise<AsyncIterable<EventoDeRespuesta>>;
  historial(persona: string, antes: number | null, limite: number, senal: AbortSignal): Promise<HistorialDelChat>;
  /** Borra el chat de esa persona; no es un error que no exista. */
  borrar(persona: string, senal: AbortSignal): Promise<void>;
  publicar(configuracion: ConfiguracionPublicada, senal: AbortSignal): Promise<void>;
}
