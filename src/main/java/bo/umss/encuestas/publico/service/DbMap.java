package bo.umss.encuestas.publico.service;

import bo.umss.encuestas.publico.survey.Field;
import bo.umss.encuestas.publico.survey.Survey;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

/** Correspondencia entre las claves del catálogo y las columnas de las tablas de Supabase. */
public final class DbMap {
    private DbMap() {}

    /** La respuesta no va a la tabla de respuestas (se guarda en datos_contacto_privados). */
    public static final String SKIP = "@skip";
    public static final String SEP = ";";

    private static final Set<String> BOOL = Set.of("realizo_posgrado", "interes_posgrado", "es_primer_empleo",
        "tuvo_trabajo_antes", "contrato_ultimos_5_anios");

    private static final Map<String, String> TIT = new LinkedHashMap<>();
    private static final Map<String, String> EMP = new LinkedHashMap<>();

    private static final String[] LIKERT = {
        "confianza_formadora", "titulo_consistente", "autoridades_consultan", "conoce_perfil_profesional",
        "perfil_coherente_desempeno", "formacion_desempeno_integral", "considera_opinion_practicas",
        "evidencia_competencias_lab", "demuestran_valores_etica", "participo_evaluacion", "vinculos_oportunidades_lab",
        "participo_vinculacion_tec", "participo_difusion_pasantias", "participo_vinculacion_docentes",
        "consultado_retroalimentacion", "consultado_pertinencia", "recurre_umss_talento", "consultado_autoevaluacion"};

    static {
        String[][] t = {
            {"edad_rango", "edad_rango"}, {"genero", "genero"},
            {"formacion_complementaria", "realizo_posgrado"}, {"nivel_formacion", "nivel_posgrado"},
            {"institucion_formacion", "institucion_posgrado_cursado"}, {"institucion_formacion_otro", "institucion_posgrado_cursado_otro"},
            {"financiamiento_formacion", "financiamiento_posgrado"}, {"nombre_programa", "nombre_programa_posgrado"},
            {"interes_posgrado", "interes_posgrado"}, {"area_posgrado", "area_interes_posgrado"},
            {"institucion_posgrado", "institucion_posgrado_interes"}, {"institucion_posgrado_otro", "institucion_posgrado_interes_otro"},
            {"op_posgrado_fcyt", "opinion_posgrado_fcyt"},
            {"meses_vida_profesional", "anios_vida_profesional"}, {"meses_desempleo", "tiempo_desempleado_meses"},
            {"situacion_laboral", "situacion_laboral_actual"}, {"rubro", "rubro_organizacion"}, {"rubro_otro", "otro_rubro"},
            {"sector", "sector_laboral"}, {"departamento", "departamento_trabajo"},
            {"area_organizacion", "areas_desempeno"}, {"area_organizacion_otro", "otra_area"},
            {"cargo", "cargo_actual"}, {"cargo_otro", "otro_cargo"}, {"pertinencia_laboral", "pertinencia_labores"},
            {"antiguedad_empleo", "antiguedad_trabajo_actual"}, {"medio_empleo", "medio_obtencion_trabajo"},
            {"medio_empleo_otro", "medio_obtencion_trabajo_otro"}, {"remuneracion", "remuneracion_promedio_rango"},
            {"origen_emprendimiento", "origen_emprendimiento"}, {"origen_emprendimiento_otro", "origen_emprendimiento_otro"},
            {"entregable", "tipo_entregable_negocio"}, {"financiamiento_negocio", "financiamiento_externo_negocio"},
            {"satisfaccion_negocio", "satisfaccion_rendimiento_negocio"}, {"importancia_formacion_negocio", "importancia_formacion_negocio"},
            {"razon_sin_empleo", "razon_no_trabaja_area"}, {"razon_sin_empleo_otro", "razon_no_trabaja_otro"},
            {"trabajo_antes", "tuvo_trabajo_antes"}, {"primer_empleo", "es_primer_empleo"},
            {"tiempo_primer_trabajo", "tiempo_primer_empleo"}, {"num_empleos", "cantidad_empleos_titulado"},
            {"satisfaccion_global", "satisfaccion_global_formacion"}, {"concordancia_formacion", "concordancia_formacion_requerimientos"},
            {"aspectos_utiles", "aspectos_utiles"}, {"aspectos_mejorar", "aspectos_mejorar"},
            {"asignaturas_ventaja", "asignaturas_ventaja"}, {"asignaturas_ventaja_otro", "otra_asignatura_ventaja"},
            {"asignaturas_poco_utiles", "asignaturas_poca_utilidad"}, {"asignaturas_poco_utiles_otro", "otra_asignatura_poca_utilidad"},
            {"red_contactos", SKIP}};
        for (String[] p : t) TIT.put(p[0], p[1]);

        String[][] e = {
            {"tipo_organizacion", "tipo_organizacion"}, {"tamano_organizacion", "tamano_organizacion"},
            {"rubro_organizacion", "rubro_principal"}, {"rubro_organizacion_otro", "rubro_principal_otro"},
            {"contrato_ultimos_5", "contrato_ultimos_5_anios"}, {"prob_contratacion", "posibilidad_contratacion_futura"},
            {"nivel_formacion_demandado", "nivel_formacion_demandado"},
            {"medio_convocatoria", "medio_convocatoria"}, {"medio_convocatoria_otro", "medio_convocatoria_otro"},
            {"cargos", "tipos_cargos_titulados"}, {"cargos_otro", "tipos_cargos_otro"},
            {"areas_emergentes", "nuevas_areas_emergentes"}, {"areas_emergentes_otro", "nuevas_areas_otra"},
            {"herramientas", "nuevas_herramientas_tec"}, {"herramientas_otro", "nuevas_herramientas_otra"},
            {"competencias", "habilidades_fundamentales"}, {"competencias_otro", "habilidades_otra"}};
        for (String[] p : e) EMP.put(p[0], p[1]);
        for (int i = 0; i < LIKERT.length; i++) EMP.put(String.format("crit_%02d", i + 1), String.format("likert_%02d_%s", i + 1, LIKERT[i]));
    }

    public static String table(String code) { return code.equals("titulados") ? "respuestas_titulados" : "respuestas_empleadores"; }
    private static Map<String, String> map(String code) { return code.equals("titulados") ? TIT : EMP; }

    public record Insert(String sql, List<Object> args) {}

    public static Insert insert(String code, UUID pid, String origen, LocalDateTime fecha, Map<String, Object> answers) {
        Map<String, Object> cols = new LinkedHashMap<>();
        cols.put("id_participante", pid);
        cols.put("origen_dato", origen);
        cols.put("fecha_registro", fecha);
        answers.forEach((k, v) -> {
            String col = map(code).get(k);
            if (col == null) throw new IllegalStateException("Sin columna para la clave: " + k);
            if (col.equals(SKIP)) return;
            Object val = convert(col, v);
            if (val != null) cols.put(col, val);
        });
        String sql = "INSERT INTO " + table(code) + " (" + String.join(", ", cols.keySet()) + ") VALUES ("
            + String.join(", ", Collections.nCopies(cols.size(), "?")) + ")";
        return new Insert(sql, new ArrayList<>(cols.values()));
    }

    static Object convert(String col, Object v) {
        if (v == null || "".equals(v)) return null;
        if (BOOL.contains(col)) return "Sí".equals(v);
        if (col.equals("anios_vida_profesional"))   // el catálogo entrega meses; la columna es en años
            return BigDecimal.valueOf(((Number) v).doubleValue()).divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);
        if (v instanceof Collection<?> c) return String.join(SEP, c.stream().map(String::valueOf).toList());
        if (v instanceof Double d) return BigDecimal.valueOf(d);
        return v;
    }

    /** Falla al arrancar si alguna pregunta del catálogo no tiene columna. */
    public static void check(Survey s) {
        for (Field f : s.exportFields()) {
            if (!map(s.code()).containsKey(f.exportKey()))
                throw new IllegalStateException("Falta mapear a columna: " + s.code() + "." + f.exportKey());
        }
    }
}
