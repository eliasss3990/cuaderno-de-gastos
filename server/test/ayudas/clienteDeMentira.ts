import { ErrorDelAsistente, type ClienteDelAsistente, type ConfiguracionPublicada, type EventoDeRespuesta, type HistorialDelChat, type MensajeAlAsistente } from "../../src/dominio/asistente/cliente.js";

type Respuesta = readonly EventoDeRespuesta[] | Error | ((senal: AbortSignal) => AsyncIterable<EventoDeRespuesta>);

/** Un cliente del asistente que no habla con nadie: anota lo que se le pide y responde lo que la prueba le diga, en orden. */
export class ClienteDeMentira implements ClienteDelAsistente {
  /** Lo que pasa mientras se contesta (por ejemplo, una herramienta que propone algo). */
  alEnviar: (() => void) | undefined;
  readonly enviados: { persona: string; mensaje: MensajeAlAsistente; senal: AbortSignal }[] = [];
  readonly consultas: { persona: string; antes: number | null; limite: number }[] = [];
  readonly borrados: string[] = [];
  readonly publicaciones: ConfiguracionPublicada[] = [];
  /** Lo que devuelve cada `enviar`, en orden; con una sola entrada, esa se repite. */
  respuestas: Respuesta[] = [[{ tipo: "fin", orden: 2 }]];
  historialDe: HistorialDelChat | ErrorDelAsistente = { respondiendo: false, mensajes: [] };
  falloAlBorrar: ErrorDelAsistente | null = null;
  falloAlPublicar: Error | null = null;
  /** Si se pone, `enviar` espera a que se resuelva antes de contestar (el servicio tarda en responder). */
  esperarAntes: Promise<void> | null = null;

  async enviar(persona: string, mensaje: MensajeAlAsistente, senal: AbortSignal): Promise<AsyncIterable<EventoDeRespuesta>> {
    this.enviados.push({ persona, mensaje, senal });
    this.alEnviar?.();
    await this.esperarAntes;
    const r = this.respuestas.length > 1 ? this.respuestas.shift()! : this.respuestas[0]!;
    if (r instanceof Error) throw r;
    if (typeof r === "function") return r(senal);
    return (async function* () {
      yield* r;
    })();
  }

  async historial(persona: string, antes: number | null, limite: number): Promise<HistorialDelChat> {
    this.consultas.push({ persona, antes, limite });
    if (this.historialDe instanceof ErrorDelAsistente) throw this.historialDe;
    return this.historialDe;
  }

  async borrar(persona: string): Promise<void> {
    if (this.falloAlBorrar !== null) throw this.falloAlBorrar;
    this.borrados.push(persona);
  }

  async publicar(configuracion: ConfiguracionPublicada): Promise<void> {
    if (this.falloAlPublicar !== null) throw this.falloAlPublicar;
    this.publicaciones.push(configuracion);
  }
}
