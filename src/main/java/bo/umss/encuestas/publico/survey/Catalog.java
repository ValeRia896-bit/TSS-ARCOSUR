package bo.umss.encuestas.publico.survey;

import java.util.*;

import static bo.umss.encuestas.publico.survey.Field.of;

/** Definición declarativa de las dos encuestas. El formulario, la validación y la exportación salen de aquí. */
public final class Catalog {
    private Catalog() {}

    /** Cantidades exactas de asignaturas. El formulario original decía "5" en el título y "2" en la instrucción. */
    public static final int N_VENTAJA = 5;
    public static final int N_POCO_UTILES = 2;

    public static final String SI = "Sí", NO = "No";
    public static final String TRABAJA = "Trabajo en una organización";
    public static final String SIN_EMPLEO = "No trabajo actualmente";
    public static final String EMPRENDE = "Emprendimiento propio a tiempo completo";

    private static final List<Show> SIEMPRE = List.of();
    private static final String[] INSTITUCIONES = {
        "Escuela Universitaria de Posgrado (EUPG)", "Dirección de Posgrado FCyT", "IBNORCA", "Universidades internacionales",
        "Universidades públicas nacionales", "Universidades privadas nacionales", "Otro"};

    public static Survey byCode(String code) {
        return switch (code) {
            case "titulados" -> TITULADOS;
            case "empleadores" -> EMPLEADORES;
            default -> null;
        };
    }

    // ------------------------------------------------------------------ TITULADOS
    private static Survey titulados() {
        Show formacion = Show.eq("formacion_complementaria", SI);
        Show interes = Show.eq("interes_posgrado", SI);

        List<Section> s = List.of(
            sec("generales", "Datos generales", null, SIEMPRE,
                of("edad_rango", "Edad actual", "radio").opts("Menos de 25 años", "25 a 29 años", "30 a 34 años", "35 años o más"),
                of("genero", "Género", "radio").opts("Hombre", "Mujer", "Prefiero no responder")),

            sec("formacion", "Formación complementaria", "Estudios posteriores al pregrado: diplomados, especialidades, maestrías, etc.", SIEMPRE,
                of("formacion_complementaria", "Después del pregrado, ¿realizó o está realizando algún programa de formación complementaria?", "radio").opts(SI, NO),
                of("nivel_formacion", "¿Cuál es el programa de mayor nivel que concluyó o que está realizando?", "radio")
                    .opts("Diplomado", "Especialidad", "Maestría", "Doctorado", "Posdoctorado").when(formacion),
                of("institucion_formacion", "¿Dónde cursó ese programa?", "select").opts(INSTITUCIONES).when(formacion),
                of("financiamiento_formacion", "¿Cuál fue la fuente de financiamiento?", "radio")
                    .opts("Recursos propios", "Beca total", "Beca parcial").when(formacion),
                of("nombre_programa", "Nombre del programa", "text").when(formacion)),

            sec("posgrado", "Interés en posgrado", null, SIEMPRE,
                of("interes_posgrado", "¿Le interesaría estudiar un posgrado en las áreas de la Ingeniería en Sistemas?", "radio").opts(SI, NO),
                of("area_posgrado", "¿En qué área le interesaría?", "radio")
                    .opts("IA", "Robótica", "Ingeniería de Software", "Base de Datos", "Redes de Datos y Seguridad").when(interes),
                of("institucion_posgrado", "¿En qué organización educativa optaría por estudiarlo?", "select").opts(INSTITUCIONES).when(interes),
                of("op_posgrado_fcyt", "Existen programas de posgrado en la Dirección de Posgrado de la FCyT afines a las áreas de un Ingeniero en Sistemas.", "likert")),

            sec("trayectoria", "Trayectoria profesional", "Puede usar años o meses; el sistema los convierte a meses.", SIEMPRE,
                of("vida_profesional", "Tiempo de vida profesional hasta la fecha", "number_unit"),
                of("desempleo", "De ese tiempo, ¿cuánto estuvo desempleado/a? (escriba 0 si nunca)", "number_unit"),
                of("situacion_laboral", "¿Cuál afirmación describe mejor su situación laboral actual?", "radio").opts(TRABAJA, SIN_EMPLEO, EMPRENDE)),

            sec("empleo", "Su empleo actual", null, List.of(Show.eq("situacion_laboral", TRABAJA)),
                of("rubro", "Rubro de la organización", "select")
                    .opts("Desarrollo de Software", "Redes de Computadoras", "Banca", "Telecomunicaciones", "Salud", "Educación", "Otro"),
                of("sector", "Sector", "radio").opts("Privado", "Público"),
                of("departamento", "Departamento donde trabaja", "select")
                    .opts("Cochabamba", "La Paz", "Santa Cruz", "Oruro", "Potosí", "Chuquisaca", "Tarija", "Beni", "Pando", "Extranjero"),
                of("area_organizacion", "Áreas donde desarrolla sus actividades (una o más)", "checkbox")
                    .opts("Desarrollo", "Cómputo", "Administración", "Contabilidad", "Otro"),
                of("cargo", "Cargo que desempeña", "select").opts("Ejecutivo", "Desarrollo", "Técnico", "Help Desk", "Otro"),
                of("pertinencia_laboral", "Las labores de mi puesto son pertinentes a mi formación como Ingeniero de Sistemas.", "likert"),
                of("antiguedad_empleo", "Antigüedad en el trabajo actual", "select")
                    .opts("Menos de 1 año", "De 1 a menos de 2 años", "De 2 a menos de 5 años", "De 5 a menos de 8 años",
                          "De 8 a menos de 11 años", "De 11 a menos de 15 años", "De 15 a menos de 20 años", "20 años o más"),
                of("medio_empleo", "¿Cómo obtuvo su trabajo actual?", "select")
                    .opts("Medios escritos o audiovisuales", "Internet y redes sociales", "Postulación competitiva (convocatorias)", "Recomendación de terceros", "Otro"),
                of("remuneracion", "Remuneración mensual promedio", "select")
                    .opts("Menor a Bs. 2.500", "De Bs. 2.500 a 3.500", "De Bs. 3.501 a 5.000", "De Bs. 5.001 a 7.000",
                          "De Bs. 7.001 a 10.000", "Más de Bs. 10.000", "Prefiero no responder")),

            sec("emprendimiento", "Su emprendimiento", null, List.of(Show.eq("situacion_laboral", EMPRENDE)),
                of("origen_emprendimiento", "Origen del emprendimiento", "radio")
                    .opts("Idea propia", "Idea conjunta con compañeros", "StartUp", "Spin Off (derivado de un proyecto de la Universidad)", "Otro"),
                of("entregable", "¿Qué genera el negocio?", "radio").opts("Producto", "Servicio", "Ambos"),
                of("financiamiento_negocio", "¿Requirió financiamiento externo?", "radio")
                    .opts("Sí (préstamos bancarios)", "Sí (inversores)", "No (financiamiento propio)"),
                of("satisfaccion_negocio", "Satisfacción con el rendimiento actual del negocio", "likert").scale("Muy insatisfecho", "Muy satisfecho"),
                of("importancia_formacion_negocio", "Importancia de su formación en Sistemas para iniciar y gestionar el negocio", "likert").scale("Nada importante", "Muy importante")),

            sec("sin_empleo", "Situación sin empleo", null, List.of(Show.eq("situacion_laboral", SIN_EMPLEO)),
                of("razon_sin_empleo", "Razón principal por la que no trabaja en un empleo relacionado con Sistemas", "radio")
                    .opts("Incumplimiento de requisitos de experiencia profesional", "Incumplimiento de requisitos en habilidades específicas",
                          "Demanda laboral inexistente", "Red de contactos limitada", "Ofertas laborales con remuneración muy baja",
                          "Habilidades deficientes en las entrevistas", "Otro"),
                of("trabajo_antes", "¿Ha tenido algún trabajo antes?", "radio").opts(SI, NO)),

            sec("insercion", "Inserción laboral", null, SIEMPRE,
                of("primer_empleo", "¿Su trabajo actual es su primer empleo?", "radio").opts(SI, NO).when(Show.ne("situacion_laboral", SIN_EMPLEO)),
                of("tiempo_primer_trabajo", "Tras titularse, ¿cuánto demoró en conseguir su primer trabajo relacionado con Sistemas?", "radio")
                    .opts("Ya trabajaba antes de titularse", "Menos de 1 mes", "1 a 3 meses", "4 a 7 meses", "8 a 12 meses", "Más de 12 meses")
                    .when(Show.ne("trabajo_antes", NO)),
                of("num_empleos", "Desde que se tituló, ¿en cuántos empleos se ha desempeñado? (incluya el actual)", "radio")
                    .opts("1", "2", "3", "Más de 3").when(Show.ne("trabajo_antes", NO))),

            sec("valoracion", "Valoración de la carrera", null, SIEMPRE,
                of("satisfaccion_global", "De manera global, estoy satisfecho/a con la formación profesional recibida en la Carrera.", "likert"),
                of("concordancia_formacion", "Existe concordancia entre la formación recibida y los requerimientos del mercado laboral.", "likert"),
                of("aspectos_utiles", "¿Qué aspectos de la Carrera le resultaron de bastante utilidad?", "checkbox")
                    .opts("Aplicación práctica de conceptos teóricos en proyectos reales", "Pasantías o prácticas profesionales",
                          "Distribución de los horarios de clases", "Desarrollo de habilidades analíticas y de resolución de problemas",
                          "Colaboración en equipos multidisciplinarios", "Enseñanza de herramientas y software específico de la industria"),
                of("aspectos_mejorar", "¿Qué aspectos de la Carrera pueden mejorarse?", "checkbox")
                    .opts("Mayor integración de la teoría con aplicaciones prácticas", "Mayor relación con las empresas mediante prácticas profesionales",
                          "Distribución de horarios (horario para trabajadores)", "Actualización constante del plan de estudios",
                          "Más actividades extracurriculares (investigación)", "Más opciones de especialización")),

            sec("asignaturas", "Asignaturas", "Si marca «Otra», indique cuál; cuenta como una de sus selecciones.", SIEMPRE,
                of("asignaturas_ventaja", "Asignaturas que le dieron ventaja competitiva al buscar trabajo", "checkbox")
                    .opts("Introducción", "Base de Datos", "Inteligencia Artificial", "Redes de Computadoras", "Electivas", "T.I.S.",
                          "Básicas (Física y Cálculo)", "Planificación de Proyectos y Gestión", "Tecnología Redes Avanzadas", "Otra")
                    .exact(N_VENTAJA),
                of("asignaturas_poco_utiles", "Asignaturas que le resultaron poco útiles en su vida profesional", "checkbox")
                    .opts("Básicas (Física y Cálculo)", "Aplicaciones Interactivas para Televisión Digital", "Telefonía IP", "Web Semántica",
                          "Graficación por Computadora", "Robótica", "Taller de Programación en Bajo Nivel", "Teoría de Autómatas y Lenguajes Formales",
                          "Programación Funcional", "Teoría de Grafos", "Contabilidad Básica", "Otra")
                    .exact(N_POCO_UTILES)),

            sec("red", "Red de contactos (opcional)", "Si dice «No», su encuesta queda 100 % anónima.", SIEMPRE,
                of("red_contactos", "¿Le interesaría formar parte de una red oficial de contactos de la Carrera para compartir experiencias, proyectos y ofertas laborales?", "radio").opts(SI, NO),
                of("correo", "Correo electrónico", "email").when(Show.eq("red_contactos", SI)).asPrivate(),
                of("whatsapp", "Número de WhatsApp (con código de país, por ejemplo +59171234567)", "tel").when(Show.eq("red_contactos", SI)).asPrivate(),
                of("linkedin", "Perfil de LinkedIn (linkedin.com/in/su-usuario)", "url").when(Show.eq("red_contactos", SI)).asPrivate(),
                of("empresa", "Empresa u organización donde trabaja (opcional)", "text").optional().when(Show.eq("red_contactos", SI)).asPrivate())
        );
        return check(new Survey("titulados", "Encuesta de Opinión a Titulados de Ingeniería en Sistemas",
            "Su opinión alimenta el Plan de Desarrollo Estratégico de la Carrera. Toma entre 8 y 12 minutos.", s));
    }

    // ------------------------------------------------------------------ EMPLEADORES
    private static final String[] CRITERIOS = {
        "La Carrera de Ingeniería de Sistemas de la UMSS brinda confianza a nuestra organización como formadora de profesionales del área tecnológica.",
        "El título profesional otorgado por la Carrera es consistente con el nivel de formación y las competencias demostradas por sus titulados.",
        "Las autoridades de la Carrera consultan regularmente nuestra opinión como empleadores respecto al perfil profesional y las competencias requeridas en el ámbito laboral.",
        "Conozco el perfil profesional y las competencias de egreso declaradas por la Carrera.",
        "El perfil profesional declarado por la Carrera es coherente con el desempeño laboral demostrado por sus titulados.",
        "La formación de la Carrera permite a sus titulados alcanzar un desempeño destacado tanto en el ámbito profesional como en su formación integral.",
        "La Carrera considera nuestra opinión como empleadores e incorpora las necesidades del sector laboral en la definición y mejora de actividades de formación práctica, pasantías y modalidades de titulación.",
        "El desempeño de los titulados evidencia competencias laborales como comunicación efectiva, análisis y resolución de problemas, pensamiento crítico, aprendizaje continuo, trabajo en equipo, iniciativa personal y manejo adecuado de tecnologías de información.",
        "Los titulados demuestran valores y actitudes de ética profesional, responsabilidad social, inclusión, diversidad, respeto a los derechos humanos y compromiso con el medio ambiente.",
        "He participado en procesos de recopilación de información, evaluación o retroalimentación sobre el desempeño laboral de los titulados de la Carrera.",
        "La Carrera mantiene vínculos con organizaciones e instituciones que generan oportunidades laborales para sus titulados.",
        "He participado en actividades de vinculación con el entorno laboral y tecnológico organizadas por la Carrera o la Facultad de Ciencias y Tecnología.",
        "He participado en actividades de difusión de oportunidades laborales, convocatorias, pasantías o prácticas profesionales organizadas por la Carrera.",
        "He participado en actividades de vinculación entre profesionales del sector tecnológico, empleadores, docentes y estudiantes de la Carrera para el intercambio de conocimientos y trabajos conjuntos.",
        "Como empleador, he sido consultado sobre el desempeño profesional de los titulados, con el propósito de retroalimentar el perfil profesional y el plan de estudios.",
        "Como empleador, la Carrera ha consultado nuestra opinión sobre la pertinencia de la formación impartida y su correspondencia con las necesidades del sector tecnológico y laboral.",
        "Cuando requerimos profesionales del área de Sistemas, recurrimos a la UMSS y a la Carrera como fuente de búsqueda de talento.",
        "He sido consultado periódicamente por la Carrera durante sus procesos de autoevaluación y mejora continua."
    };

    public static final Survey TITULADOS = titulados();
    public static final Survey EMPLEADORES = empleadores();

    private static Survey empleadores() {
        Field[] crit = new Field[CRITERIOS.length];
        for (int i = 0; i < crit.length; i++) {
            crit[i] = of(String.format("crit_%02d", i + 1), CRITERIOS[i], "likert_ns");
        }
        List<Section> s = List.of(
            sec("organizacion", "La organización", null, SIEMPRE,
                of("empresa", "Nombre de la empresa o institución", "text").asPrivate(),
                of("correo", "Correo electrónico de contacto", "email").asPrivate(),
                of("tipo_organizacion", "Tipo de organización", "radio").opts("Público", "Privado"),
                of("tamano_organizacion", "Tamaño de la organización", "radio")
                    .opts("Grande (100 funcionarios o más)", "Mediana (31 a 99 funcionarios)", "Pequeña (11 a 30 funcionarios)", "Micro (hasta 10 funcionarios)"),
                of("rubro_organizacion", "Rubro principal de la organización", "select")
                    .opts("Desarrollo de software", "Servicios de tecnologías de información (TI)", "Telecomunicaciones y redes",
                          "Soporte técnico y mantenimiento de sistemas", "Consultoría en sistemas o transformación digital", "Banca y servicios financieros",
                          "Instituciones públicas o gobierno", "Educación e investigación", "Industria y manufactura", "Comercio y comercio electrónico",
                          "Salud", "Seguridad informática o ciberseguridad", "Análisis de datos o inteligencia de negocios", "Startups o emprendimientos tecnológicos", "Otro")),

            sec("empleabilidad", "Empleabilidad", "Demanda laboral y desempeño de los titulados en su organización.", SIEMPRE,
                of("contrato_ultimos_5", "¿Contrataron Ingenieros de Sistemas en los últimos 5 años?", "radio").opts(Catalog.SI, Catalog.NO),
                of("prob_contratacion", "¿Existe la posibilidad de incorporar Ingenieros de Sistemas en los próximos años?", "radio")
                    .opts("Sí (alta probabilidad de contratación)", "Sí (según crecimiento o nuevos proyectos)",
                          "No se tiene prevista la contratación actualmente", "No requiere profesionales del área de Sistemas"),
                of("nivel_formacion_demandado", "Nivel de formación que demanda para contratar nuevos profesionales", "radio")
                    .opts("Licenciatura", "Diplomado", "Especialidad", "Maestría", "Doctorado", "Posdoctorado"),
                of("medio_convocatoria", "¿Por qué medio convoca profesionales?", "radio")
                    .opts("Medios escritos y audiovisuales", "Internet y redes sociales", "Postulación competitiva (convocatorias públicas y privadas)",
                          "Oferta profesional personal", "Recomendación de terceros", "Otro"),
                of("cargos", "Cargos que desempeñan los titulados en su organización (uno o más)", "checkbox")
                    .opts("De apoyo o asistencia tecnológica", "Técnico (desarrollo administración de sistemas redes bases de datos o soporte TI)",
                          "Analista (sistemas o datos o procesos o soluciones)", "Especialista (ciberseguridad o arquitectura)",
                          "Supervisor o coordinador de área tecnológica", "Jefatura o gerencia (proyectos o dirección de TI digital)",
                          "Consultor tecnológico", "Otro")),

            sec("tendencias", "Tendencias y competencias", "Marque todas las que considere importantes.", SIEMPRE,
                of("areas_emergentes", "Áreas de conocimiento y tendencias emergentes importantes para la formación", "checkbox")
                    .opts("IA y Machine Learning", "Ciberseguridad", "Cloud Computing", "Ciencia de Datos y Analítica", "DevOps y automatización",
                          "Internet de las Cosas (IoT)", "Desarrollo móvil", "Blockchain", "Transformación digital", "Arquitectura de software", "Otra"),
                of("herramientas", "Herramientas tecnológicas que debería manejar el profesional", "checkbox")
                    .opts("Python", "Java", "JavaScript o TypeScript", "SQL y bases NoSQL", "Docker y contenedores", "Git y control de versiones",
                          "Plataformas cloud (AWS Azure GCP)", "Herramientas de IA generativa", "Frameworks web (React Spring Django)",
                          "Power BI o Tableau", "Pruebas automatizadas", "Otra"),
                of("competencias", "Habilidades y competencias fundamentales", "checkbox")
                    .opts("Comunicación efectiva", "Trabajo en equipo", "Análisis y resolución de problemas", "Pensamiento crítico", "Aprendizaje continuo",
                          "Proactividad e iniciativa", "Gestión de proyectos", "Ética y responsabilidad profesional", "Inglés técnico", "Liderazgo",
                          "Orientación al cliente", "Otra")),

            sec("perfil", "Formación y perfil profesional", "Valore del 1 (totalmente en desacuerdo) al 5 (totalmente de acuerdo). Elija «No sabe» si no puede opinar.", SIEMPRE, crit)
        );
        return check(new Survey("empleadores", "Encuesta a Empleadores de Ingenieros de Sistemas",
            "Su percepción nos ayuda a identificar fortalezas y mejoras en la formación. Toma entre 6 y 9 minutos.", s));
    }

    // ------------------------------------------------------------------ helpers
    private static Section sec(String id, String title, String intro, List<Show> show, Field... fields) {
        List<Field> out = new ArrayList<>();
        for (Field f : fields) {
            out.add(f);
            f.options().stream().filter(o -> o.value().equals("Otro") || o.value().equals("Otra")).findFirst().ifPresent(o -> {
                List<Show> c = new ArrayList<>(f.showIf());
                c.add(Show.eq(f.name(), o.value()));
                out.add(of(f.name() + "_otro", "Especifique cuál", "text").optional().when(c.toArray(new Show[0])));
            });
        }
        return new Section(id, title, intro, show, List.copyOf(out));
    }

    /** Falla al arrancar si un valor de opción puede romper el CSV o si hay nombres repetidos. */
    private static Survey check(Survey s) {
        Set<String> names = new HashSet<>();
        for (Field f : s.allFields()) {
            if (!names.add(f.name())) throw new IllegalStateException("Campo repetido: " + f.name());
            for (Opt o : f.options()) {
                if (o.value().matches(".*[,;|\"'<>\\n\\\\].*"))
                    throw new IllegalStateException("Valor de opción no apto para CSV: " + o.value());
            }
        }
        return s;
    }
}
