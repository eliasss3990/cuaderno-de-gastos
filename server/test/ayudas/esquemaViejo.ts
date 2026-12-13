/**
 * Lo que hay que deshacer en una base actual para que quede como la de la versión 3 del esquema (antes de la huella del pepper,
 * de las altas con clave y del asistente). Cada migración nueva se suma acá y no en cada prueba que simula una base vieja.
 */
export const VOLVER_A_LA_VERSION_3 =
  "DROP INDEX ix_invitation_pendiente; ALTER TABLE invitation DROP COLUMN por_administrador; DROP TABLE servidor_parametro; DROP TABLE alta_idempotente; DROP TABLE asistente_persona_dispositivo; DROP TABLE asistente_propuesta; DELETE FROM schema_migration WHERE version >= 4;";
