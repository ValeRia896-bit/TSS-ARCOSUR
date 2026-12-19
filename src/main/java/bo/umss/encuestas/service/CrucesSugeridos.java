package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.Encuesta;

import java.util.List;

/** Los 30 cruces rápidos. Cada uno apunta a columnas reales de CatalogoDatos (o a la variable virtual de contacto). */
public final class CrucesSugeridos {

    public record Atajo(int num, String encuesta, String grupo, String titulo, String x, String y, String z, String w, String nota) {}

    private CrucesSugeridos() {}

    private static Atajo t(int n, String titulo, String x, String y, String nota) {
        return new Atajo(n, Encuesta.TITULADOS.slug, "BIVARIADO", titulo, x, y, null, null, nota);
    }

    private static Atajo e(int n, String titulo, String x, String y, String nota) {
        return new Atajo(n, Encuesta.EMPLEADORES.slug, "BIVARIADO", titulo, x, y, null, null, nota);
    }

    private static Atajo mt(int n, String titulo, String x, String y, String z, String w, String nota) {
        return new Atajo(n, Encuesta.TITULADOS.slug, "MULTIVARIADO", titulo, x, y, z, w, nota);
    }

    private static Atajo me(int n, String titulo, String x, String y, String z, String w, String nota) {
        return new Atajo(n, Encuesta.EMPLEADORES.slug, "MULTIVARIADO", titulo, x, y, z, w, nota);
    }

    private static final List<Atajo> TODOS = List.of(
            t(1, "Sector laboral × Remuneración", "sector_laboral", "remuneracion_promedio_rango", null),
            t(2, "Años de vida profesional × Tiempo de desempleo", "anios_vida_profesional", "tiempo_desempleado_meses", null),
            t(3, "Género × Remuneración", "genero", "remuneracion_promedio_rango", null),
            t(4, "Género × Situación laboral", "genero", "situacion_laboral_actual", null),
            t(5, "Rango de edad × Sector laboral", "edad_rango", "sector_laboral", null),
            t(6, "Años de vida profesional × Remuneración", "anios_vida_profesional", "remuneracion_promedio_rango", null),
            t(7, "Condición laboral × Remuneración", "situacion_laboral_actual", "remuneracion_promedio_rango",
                    "La encuesta no tiene una variable separada de «modalidad de trabajo»; se usó la situación laboral actual."),
            t(8, "Situación laboral × Tiempo de desempleo", "situacion_laboral_actual", "tiempo_desempleado_meses", null),
            t(9, "Área de interés de posgrado × Institución preferida", "area_interes_posgrado", "institucion_posgrado_interes", null),
            t(10, "Realizó posgrado × Remuneración", "realizo_posgrado", "remuneracion_promedio_rango", null),
            t(11, "Área de interés de posgrado × Financiamiento", "area_interes_posgrado", "financiamiento_posgrado", null),
            t(12, "Nivel de posgrado × Sector laboral", "nivel_posgrado", "sector_laboral", null),
            t(13, "Opinión posgrado FCyT × Interés en posgrado", "opinion_posgrado_fcyt", "interes_posgrado", null),
            t(14, "Años de vida profesional × Interés en posgrado", "anios_vida_profesional", "interes_posgrado", null),
            t(15, "Interés en red de egresados × Situación laboral", "acepta_red_contactos", "situacion_laboral_actual",
                    "El interés en la red de egresados proviene de la tabla de contactos (se une por id_participante; no se muestra ningún dato personal)."),
            e(16, "Tamaño de organización × Posibilidad de contratación", "tamano_organizacion", "posibilidad_contratacion_futura", null),
            e(17, "Tipo de organización × Nivel de formación demandado", "tipo_organizacion", "nivel_formacion_demandado", null),
            e(18, "Tipo de organización × Rubro principal", "tipo_organizacion", "rubro_principal", null),
            e(19, "Rubro × Posibilidad de contratación", "rubro_principal", "posibilidad_contratacion_futura", null),
            e(20, "Tamaño × Tipo de organización", "tamano_organizacion", "tipo_organizacion", null),
            e(21, "Tamaño × Nivel de formación demandado", "tamano_organizacion", "nivel_formacion_demandado", null),
            e(22, "Tipo de organización × Posibilidad de contratación", "tipo_organizacion", "posibilidad_contratacion_futura", null),
            e(23, "Tipo de organización × Satisfacción general (Likert)", "tipo_organizacion", "likert_01_confianza_formadora",
                    "No existe un ítem exacto de «satisfacción general»; se usó el más cercano: confianza en la carrera como formadora."),
            e(24, "Tamaño × Competencias técnicas (Likert)", "tamano_organizacion", "likert_02_titulo_consistente",
                    "Ítem más cercano a competencias técnicas: el título es consistente con las competencias."),
            e(25, "Rubro × Competencias SW/BD/IA (Likert)", "rubro_principal", "likert_06_formacion_desempeno_integral",
                    "La encuesta no separa SW/BD/IA; se usó formación y desempeño integral como aproximación."),
            e(26, "Tipo de organización × Ética y responsabilidad social (Likert)", "tipo_organizacion", "likert_09_demuestran_valores_etica", null),
            e(27, "Tamaño × Trabajo en equipo / comunicación (Likert)", "tamano_organizacion", "likert_08_evidencia_competencias_lab",
                    "Ítem más cercano: evidencian competencias laborales."),
            e(28, "Rubro × Resolución de problemas (Likert)", "rubro_principal", "likert_05_perfil_coherente_desempeno",
                    "Ítem más cercano: perfil profesional coherente con el desempeño."),
            e(29, "Tipo de organización × Interés en convenios / pasantías / red (Likert)", "tipo_organizacion", "likert_11_vinculos_oportunidades_lab", null),
            e(30, "Tamaño × Interés en convenios / pasantías / red (Likert)", "tamano_organizacion", "likert_13_participo_difusion_pasantias", null),

            // ---------------- Multivariados (3 y 4 variables) ----------------
            mt(31, "Sector laboral × Remuneración, por Género", "sector_laboral", "remuneracion_promedio_rango", "genero", null, null),
            mt(32, "Área de interés de posgrado × Institución preferida, por Rango de edad", "area_interes_posgrado", "institucion_posgrado_interes", "edad_rango", null, null),
            mt(33, "Realizó posgrado × Remuneración, por Sector laboral", "realizo_posgrado", "remuneracion_promedio_rango", "sector_laboral", null, null),
            mt(34, "Situación laboral × Remuneración, por Género y Realizó posgrado", "situacion_laboral_actual", "remuneracion_promedio_rango", "genero", "realizo_posgrado",
                    "4 variables: se generan pestañas para cada combinación Género × Realizó posgrado."),
            mt(35, "Años de vida profesional × Tiempo de desempleo, por Situación laboral", "anios_vida_profesional", "tiempo_desempleado_meses", "situacion_laboral_actual", null, null),
            me(36, "Tamaño × Posibilidad de contratación, por Tipo de organización", "tamano_organizacion", "posibilidad_contratacion_futura", "tipo_organizacion", null, null),
            me(37, "Tipo de organización × Nivel de formación demandado, por Tamaño", "tipo_organizacion", "nivel_formacion_demandado", "tamano_organizacion", null, null),
            me(38, "Rubro × Satisfacción general (Likert), por Tipo de organización", "rubro_principal", "likert_01_confianza_formadora", "tipo_organizacion", null,
                    "No existe un ítem exacto de «satisfacción general»; se usó el más cercano: confianza en la carrera como formadora."),
            me(39, "Tamaño × Ética y valores (Likert), por Tipo de organización", "tamano_organizacion", "likert_09_demuestran_valores_etica", "tipo_organizacion", null, null),
            me(40, "Tipo de organización × Interés en convenios / pasantías, por Tamaño y Rubro", "tipo_organizacion", "likert_11_vinculos_oportunidades_lab", "tamano_organizacion", "rubro_principal",
                    "4 variables: pestañas para cada combinación Tamaño × Rubro (las más frecuentes). Ítem más cercano a convenios/pasantías: vínculos y oportunidades laborales.")
    );

    public static List<Atajo> todos() { return TODOS; }
}
