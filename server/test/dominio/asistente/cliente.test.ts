import { describe, expect, it } from "vitest";
import { ErrorDelAsistente, ESTADO_DE_CODIGO, MENSAJE_DE_CODIGO, traducirCodigo, type CodigoDelAsistente } from "../../../src/dominio/asistente/cliente.js";

describe("traducirCodigo: del servicio de atrás al vocabulario del asistente", () => {
  it.each<[string, CodigoDelAsistente]>([
    ["chat_ocupado", "asistente_ocupado"],
    ["gateway_ocupado", "asistente_saturado"],
    ["cupo_agotado", "asistente_saturado"],
    ["contexto_excedido", "contexto_excedido"],
    ["no_reintentable", "no_reintentable"],
    ["sin_configuracion", "asistente_no_disponible"],
    ["proveedor_no_disponible", "asistente_no_disponible"],
    ["credencial_invalida", "asistente_no_disponible"],
    ["modelo_no_disponible", "asistente_no_disponible"],
    ["ruta_inexistente", "asistente_no_disponible"],
    ["pedido_invalido", "error_interno"],
    ["error_interno", "error_interno"],
  ])("%s → %s", (de, a) => {
    expect(traducirCodigo(de)).toBe(a);
  });

  it("lo que no se conoce (o es raro) es un error interno y nunca se repite tal cual", () => {
    for (const raro of ["", "algo_nuevo", "toString", "__proto__", "<script>"]) expect(traducirCodigo(raro)).toBe("error_interno");
  });
});

describe("códigos del asistente", () => {
  const codigos = Object.keys(ESTADO_DE_CODIGO) as CodigoDelAsistente[];

  it("cada código tiene su estado HTTP y un mensaje en palabras de la persona, sin términos técnicos", () => {
    expect(Object.keys(MENSAJE_DE_CODIGO).sort()).toEqual([...codigos].sort());
    for (const c of codigos) {
      expect(ESTADO_DE_CODIGO[c]).toBeGreaterThanOrEqual(400);
      expect(MENSAJE_DE_CODIGO[c]).not.toMatch(/gateway|proveedor|token|api|http|error [0-9]/i);
    }
  });

  it("un fallo lleva su mensaje y si es por falta de configuración", () => {
    const e = new ErrorDelAsistente("asistente_no_disponible", true);
    expect(e.message).toBe(MENSAJE_DE_CODIGO.asistente_no_disponible);
    expect(e.sinConfiguracion).toBe(true);
    expect(new ErrorDelAsistente("error_interno").sinConfiguracion).toBe(false);
  });
});
