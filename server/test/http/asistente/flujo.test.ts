import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";
import { aSse, escribirYEsperar, PLAZO_DE_VACIADO_MS, type SalidaDeFlujo } from "../../../src/http/asistente/flujo.js";

describe("aSse", () => {
  it("escribe cada evento con su nombre y sus datos en JSON", () => {
    expect(aSse({ tipo: "texto", parte: "Hola" })).toBe('event: texto\ndata: {"parte":"Hola"}\n\n');
    expect(aSse({ tipo: "herramienta", nombre: "total_gastado" })).toBe('event: herramienta\ndata: {"nombre":"total_gastado"}\n\n');
    expect(aSse({ tipo: "fin", orden: 4 })).toBe('event: fin\ndata: {"orden":4}\n\n');
    expect(aSse({ tipo: "error", codigo: "asistente_ocupado" })).toBe('event: error\ndata: {"codigo":"asistente_ocupado"}\n\n');
    expect(aSse({ tipo: "latido" })).toBe(":\n\n");
  });

  it("el texto con saltos de línea, comillas o algo que parezca otro evento no puede romper el flujo", () => {
    const peligroso = 'línea 1\n\nevent: fin\ndata: {"orden":9}\n\r\n"comillas"   ñ 🎒';
    const salida = aSse({ tipo: "texto", parte: peligroso });
    // una sola línea de datos y un solo evento: lo demás va escapado dentro del JSON
    expect(salida.split("\n").filter((l) => l !== "")).toHaveLength(2);
    expect(salida.endsWith("}\n\n")).toBe(true);
    expect(JSON.parse(salida.slice(salida.indexOf("data: ") + 6))).toEqual({ parte: peligroso });
  });
});

class Salida implements SalidaDeFlujo {
  destroyed = false;
  escrito: string[] = [];
  llena = false;
  private oyentes = new Map<string, () => void>();
  write(t: string): boolean {
    this.escrito.push(t);
    return !this.llena;
  }
  once(evento: "drain" | "close", escuchar: () => void): this {
    this.oyentes.set(evento, escuchar);
    return this;
  }
  off(evento: "drain" | "close", _escuchar: () => void): this {
    this.oyentes.delete(evento);
    return this;
  }
  destroy(): void {
    this.destroyed = true;
  }
  emitir(evento: "drain" | "close"): void {
    this.oyentes.get(evento)?.();
  }
  get conOyentes(): number {
    return this.oyentes.size;
  }
}

describe("escribirYEsperar", () => {
  beforeEach(() => vi.useFakeTimers());
  afterEach(() => vi.useRealTimers());

  it("escribe y sigue si el socket tiene lugar", async () => {
    const s = new Salida();
    expect(await escribirYEsperar(s, "a")).toBe(true);
    expect(s.escrito).toEqual(["a"]);
  });

  it("con el socket lleno espera a que se vacíe y no deja oyentes colgados", async () => {
    const s = new Salida();
    s.llena = true;
    const r = escribirYEsperar(s, "a");
    await vi.advanceTimersByTimeAsync(100);
    s.emitir("drain");
    expect(await r).toBe(true);
    expect(s.conOyentes).toBe(0);
    expect(s.destroyed).toBe(false);
  });

  it("si el cliente se va mientras espera, devuelve falso y corta", async () => {
    const s = new Salida();
    s.llena = true;
    const r = escribirYEsperar(s, "a");
    s.emitir("close");
    expect(await r).toBe(false);
    expect(s.destroyed).toBe(true);
    expect(s.conOyentes).toBe(0);
  });

  it("un cliente que no lee nunca se corta pasado el plazo", async () => {
    const s = new Salida();
    s.llena = true;
    const r = escribirYEsperar(s, "a");
    await vi.advanceTimersByTimeAsync(PLAZO_DE_VACIADO_MS - 1);
    expect(s.destroyed).toBe(false);
    await vi.advanceTimersByTimeAsync(1);
    expect(await r).toBe(false);
    expect(s.destroyed).toBe(true);
    expect(vi.getTimerCount()).toBe(0);
  });

  it("si el socket ya está destruido no escribe", async () => {
    const s = new Salida();
    s.destroyed = true;
    expect(await escribirYEsperar(s, "a")).toBe(false);
    expect(s.escrito).toEqual([]);
  });
});
