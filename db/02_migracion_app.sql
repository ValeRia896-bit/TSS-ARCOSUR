-- Ajustes mínimos que necesita la aplicación sobre el esquema base. Ejecutar DESPUÉS de 01. Es idempotente.

-- Un solo registro por participante en cada encuesta (evita envíos duplicados).
CREATE UNIQUE INDEX IF NOT EXISTS uk_resp_titulados_participante   ON respuestas_titulados (id_participante);
CREATE UNIQUE INDEX IF NOT EXISTS uk_resp_empleadores_participante ON respuestas_empleadores (id_participante);
CREATE INDEX IF NOT EXISTS ix_contacto_correo ON datos_contacto_privados (lower(correo));

-- Marca de empresa repetida (nombre normalizado) en la tabla privada.
ALTER TABLE datos_contacto_privados ADD COLUMN IF NOT EXISTS empresa_repetida BOOLEAN NOT NULL DEFAULT FALSE;

-- Campos "Otro (especifique)" que el esquema base no tenía.
ALTER TABLE respuestas_titulados
  ADD COLUMN IF NOT EXISTS institucion_posgrado_cursado_otro VARCHAR(120),
  ADD COLUMN IF NOT EXISTS institucion_posgrado_interes_otro  VARCHAR(120),
  ADD COLUMN IF NOT EXISTS medio_obtencion_trabajo_otro       VARCHAR(120),
  ADD COLUMN IF NOT EXISTS origen_emprendimiento_otro         VARCHAR(120),
  ADD COLUMN IF NOT EXISTS razon_no_trabaja_otro              TEXT;

ALTER TABLE respuestas_empleadores
  ADD COLUMN IF NOT EXISTS rubro_principal_otro      TEXT,
  ADD COLUMN IF NOT EXISTS medio_convocatoria_otro   TEXT,
  ADD COLUMN IF NOT EXISTS tipos_cargos_otro         TEXT,
  ADD COLUMN IF NOT EXISTS nuevas_areas_otra         TEXT,
  ADD COLUMN IF NOT EXISTS nuevas_herramientas_otra  TEXT,
  ADD COLUMN IF NOT EXISTS habilidades_otra          TEXT;
