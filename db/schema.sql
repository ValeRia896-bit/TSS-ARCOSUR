-- Habilitar extensión para generar UUID automáticamente
CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- ============================================================
-- 1. TABLA PRIVADA (Solo datos sensibles / contacto / empresa)
-- ============================================================
CREATE TABLE datos_contacto_privados (
    id_participante UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    tipo_perfil VARCHAR(20) NOT NULL CHECK (tipo_perfil IN ('Titulado', 'Empleador', 'Ambos')),
    origen_dato VARCHAR(30) NOT NULL DEFAULT 'FORMULARIO_WEB', -- 'EXCEL_HISTORICO' o 'FORMULARIO_WEB'
    acepta_privacidad BOOLEAN NOT NULL DEFAULT TRUE,
    acepta_red_contactos BOOLEAN DEFAULT FALSE,
    correo VARCHAR(150),
    telefono_whatsapp VARCHAR(40),
    linkedin_url TEXT,
    nombre_empresa VARCHAR(200),
    fecha_registro TIMESTAMP DEFAULT NOW()
);

-- ============================================================
-- 2. TABLA ANÓNIMA: TITULADOS (Lista para Python/Pandas)
-- ============================================================
CREATE TABLE respuestas_titulados (
    id_respuesta UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    id_participante UUID NOT NULL REFERENCES datos_contacto_privados(id_participante) ON DELETE CASCADE,
    origen_dato VARCHAR(30) NOT NULL DEFAULT 'FORMULARIO_WEB',
    fecha_registro TIMESTAMP DEFAULT NOW(),

    -- Datos generales
    edad_rango VARCHAR(50),
    genero VARCHAR(30),

    -- Formación complementaria / Posgrado
    realizo_posgrado BOOLEAN,
    nivel_posgrado VARCHAR(80),
    institucion_posgrado_cursado VARCHAR(120),
    financiamiento_posgrado VARCHAR(120),
    nombre_programa_posgrado TEXT,
    interes_posgrado BOOLEAN,
    area_interes_posgrado VARCHAR(100),
    institucion_posgrado_interes VARCHAR(120),
    opinion_posgrado_fcyt SMALLINT, -- Escala 1 a 4/5

    -- Experiencia y situación laboral (numéricos ya estandarizados)
    anios_vida_profesional NUMERIC(5,2),
    tiempo_desempleado_meses NUMERIC(6,2),
    situacion_laboral_actual VARCHAR(120),
    rubro_organizacion VARCHAR(120),
    otro_rubro TEXT,
    sector_laboral VARCHAR(30),
    departamento_trabajo VARCHAR(50),
    areas_desempeno TEXT, -- Separadas por ';' o JSON
    otra_area TEXT,
    cargo_actual VARCHAR(100),
    otro_cargo TEXT,
    pertinencia_labores SMALLINT, -- Escala Likert
    antiguedad_trabajo_actual VARCHAR(80),
    medio_obtencion_trabajo VARCHAR(120),
    remuneracion_promedio_rango VARCHAR(80),

    -- Sección emprendimiento (solo si aplica)
    origen_emprendimiento VARCHAR(100),
    tipo_entregable_negocio VARCHAR(50),
    financiamiento_externo_negocio VARCHAR(100),
    satisfaccion_rendimiento_negocio SMALLINT,
    importancia_formacion_negocio SMALLINT,

    -- Trayectoria laboral
    es_primer_empleo BOOLEAN,
    razon_no_trabaja_area TEXT,
    tuvo_trabajo_antes BOOLEAN,
    tiempo_primer_empleo VARCHAR(80),
    cantidad_empleos_titulado VARCHAR(50),

    -- Evaluación de la carrera
    satisfaccion_global_formacion SMALLINT,
    concordancia_formacion_requerimientos SMALLINT,
    aspectos_utiles TEXT,
    aspectos_mejorar TEXT,
    asignaturas_ventaja TEXT,
    otra_asignatura_ventaja TEXT,
    asignaturas_poca_utilidad TEXT,
    otra_asignatura_poca_utilidad TEXT
);

-- ============================================================
-- 3. TABLA ANÓNIMA: EMPLEADORES (Lista para Python/Pandas)
-- ============================================================
CREATE TABLE respuestas_empleadores (
    id_respuesta UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    id_participante UUID NOT NULL REFERENCES datos_contacto_privados(id_participante) ON DELETE CASCADE,
    origen_dato VARCHAR(30) NOT NULL DEFAULT 'FORMULARIO_WEB',
    fecha_registro TIMESTAMP DEFAULT NOW(),

    -- Perfil de la organización (sin nombre ni correo aquí)
    tipo_organizacion VARCHAR(30),
    tamano_organizacion VARCHAR(80),
    rubro_principal VARCHAR(120),

    -- Empleabilidad y demanda
    contrato_ultimos_5_anios BOOLEAN,
    posibilidad_contratacion_futura VARCHAR(120),
    nivel_formacion_demandado VARCHAR(80),
    medio_convocatoria VARCHAR(120),
    tipos_cargos_titulados TEXT,
    nuevas_areas_emergentes TEXT,
    nuevas_herramientas_tec TEXT,
    habilidades_fundamentales TEXT,

    -- Matriz Likert (18 ítems en la encuesta de empleadores)
    likert_01_confianza_formadora SMALLINT,
    likert_02_titulo_consistente SMALLINT,
    likert_03_autoridades_consultan SMALLINT,
    likert_04_conoce_perfil_profesional SMALLINT,
    likert_05_perfil_coherente_desempeno SMALLINT,
    likert_06_formacion_desempeno_integral SMALLINT,
    likert_07_considera_opinion_practicas SMALLINT,
    likert_08_evidencia_competencias_lab SMALLINT,
    likert_09_demuestran_valores_etica SMALLINT,
    likert_10_participo_evaluacion SMALLINT,
    likert_11_vinculos_oportunidades_lab SMALLINT,
    likert_12_participo_vinculacion_tec SMALLINT,
    likert_13_participo_difusion_pasantias SMALLINT,
    likert_14_participo_vinculacion_docentes SMALLINT,
    likert_15_consultado_retroalimentacion SMALLINT,
    likert_16_consultado_pertinencia SMALLINT,
    likert_17_recurre_umss_talento SMALLINT,
    likert_18_consultado_autoevaluacion SMALLINT
);

-- Activar seguridad por filas (RLS) para proteger las tablas
ALTER TABLE datos_contacto_privados ENABLE ROW LEVEL SECURITY;
ALTER TABLE respuestas_titulados ENABLE ROW LEVEL SECURITY;
ALTER TABLE respuestas_empleadores ENABLE ROW LEVEL SECURITY;