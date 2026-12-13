import { createServer, type IncomingMessage, type Server, type ServerResponse } from "node:http";
import type { AddressInfo } from "node:net";

export interface PedidoRecibido {
  readonly metodo: string;
  readonly ruta: string;
  readonly autorizacion: string | undefined;
  readonly cuerpo: string;
}

/** Un servidor HTTP que hace de servicio del asistente: anota cada pedido y lo responde con lo que diga `atender`. */
export class ServicioDeMentira {
  readonly pedidos: PedidoRecibido[] = [];
  atender: (pedido: PedidoRecibido, respuesta: ServerResponse, entrada: IncomingMessage) => void = (_p, r) => {
    r.statusCode = 204;
    r.end();
  };
  private servidor: Server | null = null;

  async iniciar(): Promise<string> {
    this.servidor = createServer((entrada, respuesta) => {
      const partes: Buffer[] = [];
      entrada.on("data", (t: Buffer) => partes.push(t));
      entrada.on("end", () => {
        const pedido: PedidoRecibido = { metodo: entrada.method ?? "", ruta: entrada.url ?? "", autorizacion: entrada.headers.authorization, cuerpo: Buffer.concat(partes).toString("utf8") };
        this.pedidos.push(pedido);
        this.atender(pedido, respuesta, entrada);
      });
    });
    await new Promise<void>((listo) => this.servidor!.listen(0, "127.0.0.1", listo));
    return `http://127.0.0.1:${(this.servidor.address() as AddressInfo).port}`;
  }

  async detener(): Promise<void> {
    this.servidor?.closeAllConnections();
    await new Promise<void>((listo) => (this.servidor === null ? listo() : this.servidor.close(() => listo())));
  }
}

/** Responde con un error JSON `{ codigo, mensaje }`, como el servicio real. */
export function responderError(respuesta: ServerResponse, estado: number, codigo: string): void {
  respuesta.statusCode = estado;
  respuesta.setHeader("content-type", "application/json");
  respuesta.end(JSON.stringify({ codigo, mensaje: "x" }));
}

/** Empieza una respuesta SSE y deja que quien llama escriba los bloques. */
export function abrirSse(respuesta: ServerResponse): (texto: string) => void {
  respuesta.writeHead(200, { "content-type": "text/event-stream" });
  // sin esto las cabeceras no salen hasta la primera escritura
  respuesta.flushHeaders();
  return (texto) => respuesta.write(texto);
}
