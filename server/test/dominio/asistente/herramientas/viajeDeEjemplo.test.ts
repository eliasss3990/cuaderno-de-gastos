import { describe, expect, it } from "vitest";
import { viajeDeEjemplo } from "../../../ayudas/viajeDeEjemplo.js";

describe("el viaje de ejemplo se carga entero", () => {
  it("todas sus operaciones se aceptan, con un autor distinto por integrante", () => {
    const v = viajeDeEjemplo();
    expect(v.rechazadas).toEqual([]);
    const autores = v.db.prepare("SELECT DISTINCT member_id FROM op WHERE trip_id = ? AND type = 'expense.create'").all(v.tripId);
    expect(autores.length).toBeGreaterThan(1);
  });
});
