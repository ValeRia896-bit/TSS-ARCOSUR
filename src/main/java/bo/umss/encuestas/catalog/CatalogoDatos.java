package bo.umss.encuestas.catalog;

import java.util.List;

/** GENERADO: definición de variables por encuesta (columna BD, etiqueta, tipo y escala ordinal). */
final class CatalogoDatos {
    private CatalogoDatos() {}

    // Escalas Likert: etiqueta y el código SMALLINT con que se guarda en la BD (misma posición en ambas listas).
    static final List<String> ESC_ACUERDO4 = List.of("Totalmente en desacuerdo", "En desacuerdo", "De acuerdo", "Totalmente de acuerdo");
    static final List<Integer> COD_ACUERDO4 = List.of(1, 2, 3, 4);
    static final List<String> ESC_SATISFACCION3 = List.of("Insatisfecho", "Algo satisfecho", "Satisfecho");
    static final List<Integer> COD_SATISFACCION3 = List.of(1, 2, 3);
    static final List<String> ESC_IMPORTANCIA4 = List.of("No es importante", "Poco importante", "Importante", "Muy importante");
    static final List<Integer> COD_IMPORTANCIA4 = List.of(1, 2, 3, 4);
    /** Empleadores: "No sabe" no es ordinal, se guarda como 0. */
    static final List<String> ESC_EMPLEADOR = List.of("Totalmente desacuerdo", "Parcialmente de acuerdo", "Totalmente de acuerdo", "No sabe");
    static final List<Integer> COD_EMPLEADOR = List.of(1, 2, 3, 0);

    private static VariableDef d(String col, String etiqueta, TipoVariable tipo, List<String> orden, List<Integer> codigos, int maxLen) {
        return new VariableDef(col, VariableDef.aCamel(col), etiqueta, tipo, orden, codigos, maxLen);
    }

    static List<VariableDef> titulados() {
        return List.of(
        d("edad_rango", "Edad actual", TipoVariable.CATEGORICA, null, null, 50),
        d("genero", "Género", TipoVariable.CATEGORICA, null, null, 30),
        d("realizo_posgrado", "¿Realizó/realiza formación complementaria?", TipoVariable.BOOLEANA, null, null, 0),
        d("nivel_posgrado", "Programa de formación complementaria de mayor nivel", TipoVariable.CATEGORICA, null, null, 80),
        d("institucion_posgrado_cursado", "Dónde cursó el programa", TipoVariable.CATEGORICA, null, null, 120),
        d("financiamiento_posgrado", "Fuente de financiamiento del programa", TipoVariable.CATEGORICA, null, null, 120),
        d("nombre_programa_posgrado", "Nombre del programa", TipoVariable.TEXTO, null, null, 0),
        d("interes_posgrado", "Interés en estudios de posgrado", TipoVariable.BOOLEANA, null, null, 0),
        d("area_interes_posgrado", "Área de interés para el posgrado", TipoVariable.CATEGORICA, null, null, 100),
        d("institucion_posgrado_interes", "Organización preferida para el posgrado", TipoVariable.CATEGORICA, null, null, 120),
        d("opinion_posgrado_fcyt", "Posgrado FCyT: programas afines a Ing. en Sistemas", TipoVariable.LIKERT, ESC_ACUERDO4, COD_ACUERDO4, 0),
        d("anios_vida_profesional", "Años de vida profesional", TipoVariable.NUMERICA, null, null, 0),
        d("tiempo_desempleado_meses", "Tiempo desempleado (meses)", TipoVariable.NUMERICA, null, null, 0),
        d("situacion_laboral_actual", "Situación laboral actual", TipoVariable.CATEGORICA, null, null, 120),
        d("rubro_organizacion", "Rubro de la organización", TipoVariable.CATEGORICA, null, null, 120),
        d("otro_rubro", "Otro rubro", TipoVariable.TEXTO, null, null, 0),
        d("sector_laboral", "Sector del trabajo (público/privado)", TipoVariable.CATEGORICA, null, null, 30),
        d("departamento_trabajo", "Departamento donde trabaja", TipoVariable.CATEGORICA, null, null, 50),
        d("areas_desempeno", "Área dentro de la organización", TipoVariable.MULTIPLE, null, null, 0),
        d("otra_area", "Otra área", TipoVariable.TEXTO, null, null, 0),
        d("cargo_actual", "Cargo que desempeña", TipoVariable.CATEGORICA, null, null, 100),
        d("otro_cargo", "Otro cargo", TipoVariable.TEXTO, null, null, 0),
        d("pertinencia_labores", "Labores pertinentes a su formación", TipoVariable.LIKERT, ESC_ACUERDO4, COD_ACUERDO4, 0),
        d("antiguedad_trabajo_actual", "Antigüedad en el trabajo actual", TipoVariable.CATEGORICA, null, null, 80),
        d("medio_obtencion_trabajo", "Medio de obtención del trabajo", TipoVariable.CATEGORICA, null, null, 120),
        d("remuneracion_promedio_rango", "Remuneración promedio mensual", TipoVariable.CATEGORICA, null, null, 80),
        d("origen_emprendimiento", "Origen del emprendimiento", TipoVariable.CATEGORICA, null, null, 100),
        d("tipo_entregable_negocio", "Tipo de entregable del negocio", TipoVariable.CATEGORICA, null, null, 50),
        d("financiamiento_externo_negocio", "Financiamiento externo del negocio", TipoVariable.CATEGORICA, null, null, 100),
        d("satisfaccion_rendimiento_negocio", "Satisfacción con el rendimiento del negocio", TipoVariable.LIKERT, ESC_SATISFACCION3, COD_SATISFACCION3, 0),
        d("importancia_formacion_negocio", "Importancia de la formación para el negocio", TipoVariable.LIKERT, ESC_IMPORTANCIA4, COD_IMPORTANCIA4, 0),
        d("es_primer_empleo", "¿Es su primer empleo?", TipoVariable.BOOLEANA, null, null, 0),
        d("razon_no_trabaja_area", "Razón por la que no trabaja en el área", TipoVariable.TEXTO, null, null, 0),
        d("tuvo_trabajo_antes", "¿Ha tenido trabajo antes?", TipoVariable.BOOLEANA, null, null, 0),
        d("tiempo_primer_empleo", "Tiempo para conseguir el primer trabajo", TipoVariable.CATEGORICA, null, null, 80),
        d("cantidad_empleos_titulado", "N.º de empleos desde la titulación", TipoVariable.CATEGORICA, null, null, 50),
        d("satisfaccion_global_formacion", "Satisfacción global con la formación recibida", TipoVariable.LIKERT, ESC_ACUERDO4, COD_ACUERDO4, 0),
        d("concordancia_formacion_requerimientos", "Concordancia formación - requerimientos", TipoVariable.LIKERT, ESC_ACUERDO4, COD_ACUERDO4, 0),
        d("aspectos_utiles", "Aspectos de la carrera más útiles", TipoVariable.MULTIPLE, null, null, 0),
        d("aspectos_mejorar", "Aspectos de la carrera a mejorar", TipoVariable.MULTIPLE, null, null, 0),
        d("asignaturas_ventaja", "Asignaturas con ventaja competitiva", TipoVariable.MULTIPLE, null, null, 0),
        d("otra_asignatura_ventaja", "Otra asignatura (ventaja)", TipoVariable.TEXTO, null, null, 0),
        d("asignaturas_poca_utilidad", "Asignaturas poco útiles", TipoVariable.MULTIPLE, null, null, 0),
        d("otra_asignatura_poca_utilidad", "Otra asignatura (poco útil)", TipoVariable.TEXTO, null, null, 0)
        );
    }

    static List<VariableDef> empleadores() {
        return List.of(
        d("tipo_organizacion", "Tipo de organización", TipoVariable.CATEGORICA, null, null, 30),
        d("tamano_organizacion", "Tamaño de la organización", TipoVariable.CATEGORICA, null, null, 80),
        d("rubro_principal", "Rubro o sector principal", TipoVariable.CATEGORICA, null, null, 120),
        d("contrato_ultimos_5_anios", "Contrató Ings. de Sistemas en los últimos 5 años", TipoVariable.BOOLEANA, null, null, 0),
        d("posibilidad_contratacion_futura", "Posibilidad de incorporar Ings. de Sistemas", TipoVariable.CATEGORICA, null, null, 120),
        d("nivel_formacion_demandado", "Nivel de formación demandado", TipoVariable.CATEGORICA, null, null, 80),
        d("medio_convocatoria", "Medio de convocatoria de profesionales", TipoVariable.CATEGORICA, null, null, 120),
        d("tipos_cargos_titulados", "Tipos de cargos de los titulados", TipoVariable.MULTIPLE, null, null, 0),
        d("nuevas_areas_emergentes", "Áreas/tendencias emergentes importantes", TipoVariable.TEXTO, null, null, 0),
        d("nuevas_herramientas_tec", "Herramientas tecnológicas que debería conocer", TipoVariable.TEXTO, null, null, 0),
        d("habilidades_fundamentales", "Habilidades y competencias fundamentales", TipoVariable.TEXTO, null, null, 0),
        d("likert_01_confianza_formadora", "La carrera brinda confianza como formadora", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_02_titulo_consistente", "Título consistente con el nivel de formación", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_03_autoridades_consultan", "Autoridades consultan la opinión de empleadores", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_04_conoce_perfil_profesional", "Conoce el perfil profesional de egreso", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_05_perfil_coherente_desempeno", "Perfil declarado coherente con el desempeño", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_06_formacion_desempeno_integral", "Formación permite un desempeño destacado", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_07_considera_opinion_practicas", "La carrera incorpora la opinión del sector laboral", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_08_evidencia_competencias_lab", "Titulados evidencian competencias laborales", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_09_demuestran_valores_etica", "Titulados demuestran valores y ética profesional", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_10_participo_evaluacion", "Participó en procesos de retroalimentación del desempeño", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_11_vinculos_oportunidades_lab", "La carrera mantiene vínculos que generan oportunidades", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_12_participo_vinculacion_tec", "Participó en actividades de vinculación con el entorno", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_13_participo_difusion_pasantias", "Participó en difusión de oportunidades laborales", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_14_participo_vinculacion_docentes", "Participó en vinculación profesionales-docentes-estudiantes", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_15_consultado_retroalimentacion", "Fue consultado sobre el desempeño de los titulados", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_16_consultado_pertinencia", "La carrera consultó sobre la pertinencia de la formación", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_17_recurre_umss_talento", "Recurre a la UMSS al requerir profesionales de Sistemas", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0),
        d("likert_18_consultado_autoevaluacion", "Fue consultado en la autoevaluación y mejora continua", TipoVariable.LIKERT, ESC_EMPLEADOR, COD_EMPLEADOR, 0)
        );
    }
}
