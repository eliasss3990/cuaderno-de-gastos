import { describe, expect, it } from "vitest";
import { diaEnLaZona, diasContandoAmbos } from "../../../src/dominio/base/estadoViaje.js";

describe("diaEnLaZona", () => {
  it("el día que marca el reloj de la zona, no el de UTC", () => {
    // 02:30 UTC es todavía la noche anterior en Asunción (UTC-3) y ya es mañana en Tokio
    const ms = Date.parse("2027-02-18T02:30:00Z");
    expect(diaEnLaZona(ms, "America/Asuncion")).toBe("2027-02-17");
    expect(diaEnLaZona(ms, "UTC")).toBe("2027-02-18");
    expect(diaEnLaZona(Date.parse("2027-02-17T20:00:00Z"), "Asia/Tokyo")).toBe("2027-02-18");
  });

  it("cambia justo a la medianoche local, con un cambio de horario de por medio", () => {
    // Nueva York salta de 02:00 a 03:00 el 14 de marzo de 2027
    expect(diaEnLaZona(Date.parse("2027-03-14T04:59:59Z"), "America/New_York")).toBe("2027-03-13");
    expect(diaEnLaZona(Date.parse("2027-03-14T05:00:00Z"), "America/New_York")).toBe("2027-03-14");
    expect(diaEnLaZona(Date.parse("2027-03-15T03:59:59Z"), "America/New_York")).toBe("2027-03-14");
    expect(diaEnLaZona(Date.parse("2027-03-15T04:00:00Z"), "America/New_York")).toBe("2027-03-15");
  });
});

describe("diasContandoAmbos", () => {
  it.each([
    ["2027-02-15", "2027-02-28", 14],
    ["2027-02-15", "2027-02-15", 1],
    ["2027-02-15", "2027-02-16", 2],
    ["2027-12-30", "2028-01-02", 4],
    ["2028-02-28", "2028-03-01", 3],
    ["2027-02-28", "2027-03-01", 2],
    ["2027-02-18", "2027-02-17", 0],
    ["2027-02-18", "2027-02-15", -2],
  ])("de %s a %s, contando los dos, son %i", (desde, hasta, esperado) => {
    expect(diasContandoAmbos(desde, hasta)).toBe(esperado);
  });

  it("una fecha que no es una fecha es un error, no un número raro", () => {
    expect(() => diasContandoAmbos("ayer", "2027-02-15")).toThrow(RangeError);
    expect(() => diasContandoAmbos("2027-02-15", "2027-2-5")).toThrow(RangeError);
  });
});
