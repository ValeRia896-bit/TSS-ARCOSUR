package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.publico.service.Sanitizer;
import bo.umss.encuestas.service.CrucesSugeridos.Atajo;
import bo.umss.encuestas.service.ModeloSimulacion.Escenario;
import bo.umss.encuestas.service.ModeloSimulacion.Params;
import bo.umss.encuestas.service.MotorCruces.Segmento;
import bo.umss.encuestas.service.PruebasEstadisticas.Chi2;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.ResultSetMetaData;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Auditoría y validación estadística para el Informe de acreditación ARCUSUR.
 * Solo lee conteos y agregados: nunca devuelve correos, teléfonos, nombres de empresa ni identificadores.
 */
@Service
public class ValidacionService {

    // ------------------------------------------------------------------ DTOs

    public record AlfaFila(String nombre, String items, int k, int n, Double sumaVarianzas, Double varianzaTotal, Double alfa, String interpretacion) {}

    public record ItemFila(int num, String indicador, String subdimension, int nValido, int nNoSabe, double pctNoSabe, Double media,
                           Double desviacion, Double varianza, Double ritCorregida, Double alfaSinItem, Double deltaAlfa, String diagnostico) {}

    public record Confiabilidad(boolean excluirNoSabe, String origen, int nRegistros, AlfaFila global, List<AlfaFila> subdimensiones,
                                List<ItemFila> items, int itemsNoSabeAlto, double pctItemsNoSabeAlto, String alertaCalidad, List<String> notas) {}

    public record Indicador(String nombre, int valor, double pct) {}

    public record FilaIntegridad(String bloque, String variable, String subgrupo, int esperado, int nEfectivo, int excluidos,
                                 double coberturaTotal, double coberturaSubgrupo, String estado) {}

    public record Empresas(int registrosConNombre, int empresasUnicas, int coincidenciasLegitimas, int empresasConVariosInformantes,
                           int maxInformantesPorEmpresa, int marcadasRepetidas, int totalContactos, int contactosTitulado, int contactosEmpleador,
                           int contactosAmbos, int titsuSinContacto, int empleadoresSinContacto, int contactosSinRespuesta,
                           int valoresFueraDeRango, int desempleoMayorQueVida, int columnasPersonalesEnRespuestas, boolean desacopladoOk, String mensaje) {}

    public record Integridad(int nTitulados, int nEmpleadores, List<Indicador> resumenTitulados, List<FilaIntegridad> filas, Empresas empresas) {}

    public record Normalidad(String variable, String columna, int n, int nulos, Double minimo, Double maximo, Double rango, Double media, Double mediana,
                             List<Double> moda, Double desviacion, Double cv, Double q1, Double q3, Double iqr, Double limiteInferior, Double limiteSuperior,
                             int nOutliers, double pctOutliers, List<Double> outliers, Double asimetria, Double curtosisExceso, Double jarqueBera, Double pJarqueBera,
                             String recomendacion, List<Estadistica.Intervalo> histograma, Estadistica.Boxplot boxplot) {}

    public record FilaCruce(int num, String encuesta, String grupo, String titulo, String tipo, String tabla, Integer gl, int nEfectivo,
                            Double pctCeldasBajas, boolean celdaMenorQue1, Double chi2, Double p, Double cramerV, String fuerza, String estado,
                            String dictamen, String recomendacion) {}

    public record AuditoriaCruces(int total, int cumplen, int advertencia, int noCalculables, int noAplica, List<FilaCruce> filas) {}

    public record Verificacion(String parametro, String enSimulacion, String enBaseDatos, String estado) {}

    public record Sensibilidad(String parametro, String metrica, int variacionPct, double valorParametro, double conservador, double base, double optimista, double deltaBasePct) {}

    public record Coherencia(String serie, String detalle, String estado) {}

    public record AuditoriaSimulacion(List<Verificacion> verificacion, List<Sensibilidad> sensibilidad, List<Coherencia> coherencia, String coherenciaGlobal,
                                      Map<String, List<Double>> demanda, Map<String, List<Double>> red) {}

    public record Certificacion(String generado, String zona, int totalTitulados, int totalEmpleadores, int empresasUnicas, String huellaTitulados,
                                String huellaEmpleadores, String huellaGlobal, String enlaceExcel, String mensaje) {}

    public record Informe(String generado, Confiabilidad confiabilidad, Integridad integridad, List<Normalidad> normalidad, AuditoriaCruces cruces,
                          AuditoriaSimulacion simulacion, Certificacion certificacion) {}

    // ------------------------------------------------------------------ constantes

    static final String[] ITEMS = {
            "La carrera brinda confianza como formadora", "Título consistente con el nivel de formación", "Autoridades consultan la opinión de empleadores",
            "Conoce el perfil profesional de egreso", "Perfil declarado coherente con el desempeño", "Formación permite un desempeño destacado",
            "La carrera incorpora la opinión del sector laboral", "Titulados evidencian competencias laborales", "Titulados demuestran valores y ética profesional",
            "Participó en retroalimentación del desempeño", "Mantiene vínculos que generan oportunidades", "Participó en vinculación con el entorno",
            "Participó en difusión de oportunidades laborales", "Participó en vinculación prof.-doc.-estudiantes", "Fue consultado sobre desempeño de titulados",
            "Consultó sobre la pertinencia de la formación", "Recurre a la UMSS al requerir profesionales TI", "Consultado en autoevaluación y mejora continua"};
    static final String[] COLUMNAS = {
            "likert_01_confianza_formadora", "likert_02_titulo_consistente", "likert_03_autoridades_consultan", "likert_04_conoce_perfil_profesional",
            "likert_05_perfil_coherente_desempeno", "likert_06_formacion_desempeno_integral", "likert_07_considera_opinion_practicas",
            "likert_08_evidencia_competencias_lab", "likert_09_demuestran_valores_etica", "likert_10_participo_evaluacion", "likert_11_vinculos_oportunidades_lab",
            "likert_12_participo_vinculacion_tec", "likert_13_participo_difusion_pasantias", "likert_14_participo_vinculacion_docentes",
            "likert_15_consultado_retroalimentacion", "likert_16_consultado_pertinencia", "likert_17_recurre_umss_talento", "likert_18_consultado_autoevaluacion"};
    static final int[] SUB_A = {1, 2, 4, 5, 6}, SUB_B = {8, 9}, SUB_C = {3, 7, 10, 11, 12, 13, 14, 15, 16, 17, 18};
    private static final double UMBRAL_NO_SABE = 20.0;
    private static final double DELTA_REVISAR = 0.01;
    private static final Set<String> ORIGENES = Set.of("TODOS", "EXCEL_HISTORICO", "FORMULARIO_WEB");
    private static final ZoneId LA_PAZ = ZoneId.of("America/La_Paz");
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbc;
    private final CrucesService cruces;
    private final SimulacionService simulacion;

    public ValidacionService(JdbcTemplate jdbc, CrucesService cruces, SimulacionService simulacion) {
        this.jdbc = jdbc;
        this.cruces = cruces;
        this.simulacion = simulacion;
    }

    private static Double rd(double v, int d) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return null;
        double f = Math.pow(10, d);
        return Math.round(v * f) / f;
    }

    private static Double rd(Double v, int d) { return v == null ? null : rd(v.doubleValue(), d); }

    private static String origenOk(String o) {
        String s = o == null ? "TODOS" : o.trim().toUpperCase(Locale.ROOT);
        return ORIGENES.contains(s) ? s : "TODOS";
    }

    public Informe informe(boolean excluirNoSabe, String origen) {
        String org = origenOk(origen);
        return new Informe(ahora(), confiabilidad(excluirNoSabe, org), integridad(), normalidad(), auditoriaCruces(), auditoriaSimulacion(), certificacion());
    }

    private static String ahora() { return ZonedDateTime.now(LA_PAZ).format(FMT); }

    // ================================================================== A. Confiabilidad

    /** Matriz de respuestas (filas = empleadores, columnas = 18 ítems). null = ausente. */
    private Double[][] leerLikert(boolean excluirNoSabe, String origen, int[] noSabe, int[] fueraRango, int[] totalFilas) {
        String sql = "SELECT origen_dato, \"" + String.join("\", \"", COLUMNAS) + "\" FROM respuestas_empleadores"
                + ("TODOS".equals(origen) ? "" : " WHERE origen_dato = '" + origen + "'");
        List<Map<String, Object>> filas = jdbc.queryForList(sql);
        Double[][] m = new Double[filas.size()][ITEMS.length];
        totalFilas[0] = filas.size();
        for (int i = 0; i < filas.size(); i++) {
            Map<String, Object> f = filas.get(i);
            boolean web = "FORMULARIO_WEB".equals(f.get("origen_dato"));
            for (int j = 0; j < ITEMS.length; j++) {
                Object o = f.get(COLUMNAS[j]);
                if (o == null) continue;
                int v = ((Number) o).intValue();
                if (v == 0) {
                    noSabe[j]++;
                    if (!excluirNoSabe) m[i][j] = 0.0;
                    continue;
                }
                if (web) { // formulario web: escala 1–5 → se lleva linealmente a 1–3 (histórico)
                    if (v < 1 || v > 5) { fueraRango[0]++; continue; }
                    m[i][j] = 1 + (v - 1) * 0.5;
                } else {
                    if (v < 1 || v > 3) { fueraRango[0]++; continue; }
                    m[i][j] = (double) v;
                }
            }
        }
        return m;
    }

    private static List<Integer> idx(int[] items) {
        List<Integer> l = new ArrayList<>();
        for (int i : items) l.add(i - 1);
        return l;
    }

    private static AlfaFila alfaFila(String nombre, String items, Double[][] m, List<Integer> cols) {
        double[][] cc = Psicometria.casosCompletos(m, cols);
        Psicometria.Alfa a = Psicometria.alfa(cc);
        return new AlfaFila(nombre, items, cols.size(), cc.length, rd(a.sumaVarianzas(), 4), rd(a.varianzaTotal(), 4), rd(a.alfa(), 4), Psicometria.interpretar(a.alfa()));
    }

    public Confiabilidad confiabilidad(boolean excluirNoSabe, String origenIn) {
        String origen = origenOk(origenIn);
        int[] ns = new int[ITEMS.length], fuera = {0}, tot = {0};
        Double[][] m = leerLikert(excluirNoSabe, origen, ns, fuera, tot);
        int N = tot[0];
        List<Integer> todas = new ArrayList<>();
        for (int j = 0; j < ITEMS.length; j++) todas.add(j);
        AlfaFila global = alfaFila("Global (k = 18)", "1–18", m, todas);
        List<AlfaFila> subs = List.of(
                alfaFila("A · Confianza y pertinencia", "1, 2, 4, 5, 6", m, idx(SUB_A)),
                alfaFila("B · Competencias y ética", "8, 9", m, idx(SUB_B)),
                alfaFila("C · Vinculación y consulta", "3, 7, 10–18", m, idx(SUB_C)));

        double[][] cc = Psicometria.casosCompletos(m, todas);
        Double alfaGlobal = global.alfa();
        List<ItemFila> items = new ArrayList<>();
        int altos = 0;
        for (int j = 0; j < ITEMS.length; j++) {
            List<Double> vals = new ArrayList<>();
            for (Double[] f : m) if (f[j] != null) vals.add(f[j]);
            double[] x = vals.stream().mapToDouble(Double::doubleValue).toArray();
            double pctNs = N == 0 ? 0 : ns[j] * 100.0 / N;
            if (pctNs > UMBRAL_NO_SABE) altos++;
            Double rit = cc.length >= 3 ? rd(Psicometria.itemTotalCorregida(cc, j), 4) : null;
            Double sin = null, delta = null;
            if (cc.length >= 3) {
                Psicometria.Alfa a = Psicometria.alfa(Psicometria.sinColumna(cc, j));
                sin = rd(a.alfa(), 4);
                if (sin != null && alfaGlobal != null) delta = rd(sin - alfaGlobal, 4);
            }
            String diag;
            if (delta == null) diag = "No calculable";
            else if (delta >= DELTA_REVISAR) diag = "Revisar (α sube " + String.format(Locale.US, "%.3f", delta) + " al eliminarlo)";
            else if (rit != null && rit < 0.20) diag = "Revisar (r ítem-total < 0.20)";
            else diag = "Aporta consistencia";
            items.add(new ItemFila(j + 1, ITEMS[j], subdim(j + 1), x.length, ns[j], rd(pctNs, 2), x.length == 0 ? null : rd(Psicometria.media(x), 4),
                    x.length < 2 ? null : rd(Math.sqrt(Psicometria.varianza(x)), 4), x.length < 2 ? null : rd(Psicometria.varianza(x), 4), rit, sin, delta, diag));
        }
        double pctAltos = altos * 100.0 / ITEMS.length;
        String alerta = altos == 0 ? "Sin alerta: ningún ítem supera el " + (int) UMBRAL_NO_SABE + " % de «No sabe»."
                : "ALERTA de sesgo por no opinión: " + altos + " de 18 ítems (" + String.format(Locale.US, "%.1f", pctAltos) + " %) superan el " + (int) UMBRAL_NO_SABE + " % de «No sabe».";
        List<String> notas = new ArrayList<>();
        notas.add(excluirNoSabe
                ? "«No sabe» (0) se trata como valor ausente; el alfa usa casos completos (eliminación por lista), por lo que n válido puede ser menor que el total."
                : "«No sabe» (0) se incluye como un valor numérico más (0) en el cálculo.");
        notas.add("Escala: 1 = Totalmente en desacuerdo, 2 = Parcialmente de acuerdo, 3 = Totalmente de acuerdo. Las respuestas del formulario web (1–5) se llevan linealmente a 1–3; en el formulario web «No sabe» se guarda como vacío y no puede contarse como 0.");
        notas.add("Media, desviación y varianza del ítem usan todas las respuestas válidas del ítem; r ítem-total corregida y α sin el ítem usan los casos completos del análisis.");
        notas.add("«Revisar» = al eliminar el ítem el alfa global sube al menos " + DELTA_REVISAR + " o su correlación ítem-total corregida es menor que 0.20.");
        if (cc.length < 30) notas.add("n válido = " + cc.length + " (< 30): el alfa es inestable; interprételo solo como orientativo.");
        if (fuera[0] > 0) notas.add("Se descartaron " + fuera[0] + " respuesta(s) con código fuera de rango.");
        return new Confiabilidad(excluirNoSabe, origen, N, global, subs, items, altos, rd(pctAltos, 1), alerta, notas);
    }

    private static String subdim(int num) {
        for (int i : SUB_A) if (i == num) return "A";
        for (int i : SUB_B) if (i == num) return "B";
        return "C";
    }

    // ================================================================== B. Integridad

    private static boolean si(Object o) { return Boolean.TRUE.equals(o); }

    private static boolean hay(Object o) { return o != null && !(o instanceof String s && (s.isBlank() || TextCleaner.esRelleno(s))); }

    private int cnt(String sql) {
        Integer n = jdbc.queryForObject(sql, Integer.class);
        return n == null ? 0 : n;
    }

    private record Bloque(String nombre, String subgrupo, java.util.function.Predicate<Map<String, Object>> grupo, String... variables) {}

    public Integridad integridad() {
        List<Map<String, Object>> t = jdbc.queryForList("SELECT situacion_laboral_actual, realizo_posgrado, interes_posgrado, tiempo_desempleado_meses, anios_vida_profesional, "
                + "nivel_posgrado, institucion_posgrado_cursado, financiamiento_posgrado, nombre_programa_posgrado, area_interes_posgrado, institucion_posgrado_interes, "
                + "rubro_organizacion, sector_laboral, departamento_trabajo, areas_desempeno, cargo_actual, pertinencia_labores, antiguedad_trabajo_actual, "
                + "medio_obtencion_trabajo, remuneracion_promedio_rango, es_primer_empleo, tuvo_trabajo_antes, origen_emprendimiento, tipo_entregable_negocio, "
                + "financiamiento_externo_negocio, satisfaccion_rendimiento_negocio, importancia_formacion_negocio FROM respuestas_titulados");
        int N = t.size();
        java.util.function.Predicate<Map<String, Object>> trabaja = r -> clase(r) == 'T', desempl = r -> clase(r) == 'D', emprende = r -> clase(r) == 'E';
        List<Bloque> bloques = List.of(
                new Bloque("Formación complementaria", "Realizó formación complementaria = Sí", r -> si(r.get("realizo_posgrado")),
                        "nivel_posgrado", "institucion_posgrado_cursado", "financiamiento_posgrado", "nombre_programa_posgrado"),
                new Bloque("Interés en posgrado", "Interesado en nuevo posgrado = Sí", r -> si(r.get("interes_posgrado")),
                        "area_interes_posgrado", "institucion_posgrado_interes"),
                new Bloque("Empleo en organización", "Trabaja en relación de dependencia", trabaja,
                        "rubro_organizacion", "sector_laboral", "departamento_trabajo", "areas_desempeno", "cargo_actual", "pertinencia_labores",
                        "antiguedad_trabajo_actual", "medio_obtencion_trabajo", "remuneracion_promedio_rango"),
                new Bloque("Primer empleo", "Con ocupación (organización o emprendimiento)", r -> clase(r) == 'T' || clase(r) == 'E', "es_primer_empleo"),
                new Bloque("Desempleo", "Actualmente no trabaja", desempl, "tuvo_trabajo_antes"),
                new Bloque("Emprendimiento", "Emprendedor a tiempo completo", emprende,
                        "origen_emprendimiento", "tipo_entregable_negocio", "financiamiento_externo_negocio", "satisfaccion_rendimiento_negocio", "importancia_formacion_negocio"));
        List<FilaIntegridad> filas = new ArrayList<>();
        for (Bloque b : bloques) {
            int esperado = (int) t.stream().filter(b.grupo()).count();
            for (String v : b.variables()) {
                int nEf = (int) t.stream().filter(r -> hay(r.get(v))).count();
                filas.add(fila(b.nombre(), v, b.subgrupo(), esperado, nEf, N, (int) t.stream().filter(b.grupo()).filter(r -> hay(r.get(v))).count()));
            }
        }
        int nTiempo = (int) t.stream().filter(r -> r.get("tiempo_desempleado_meses") != null).count();
        filas.add(fila("Tiempo de desempleo", "tiempo_desempleado_meses", "Todos los titulados", N, nTiempo, N, nTiempo));

        List<Indicador> resumen = new ArrayList<>();
        resumen.add(ind("Total de registros (N)", N, N));
        resumen.add(ind("Con formación complementaria", (int) t.stream().filter(r -> si(r.get("realizo_posgrado"))).count(), N));
        resumen.add(ind("Interesados en nuevo posgrado", (int) t.stream().filter(r -> si(r.get("interes_posgrado"))).count(), N));
        resumen.add(ind("Trabajando en relación de dependencia", (int) t.stream().filter(trabaja).count(), N));
        resumen.add(ind("Actualmente desempleados", (int) t.stream().filter(desempl).count(), N));
        resumen.add(ind("Emprendedores a tiempo completo", (int) t.stream().filter(emprende).count(), N));
        resumen.add(ind("Con tiempo de desempleo válido", nTiempo, N));
        return new Integridad(N, cnt("SELECT count(*) FROM respuestas_empleadores"), resumen, filas, empresas());
    }

    private static Indicador ind(String n, int v, int N) { return new Indicador(n, v, N == 0 ? 0 : rd(v * 100.0 / N, 2)); }

    /** nEf = registros con respuesta en la variable (sin importar el subgrupo); enSub = los que además pertenecen al subgrupo. */
    private static FilaIntegridad fila(String bloque, String variable, String sub, int esperado, int nEf, int N, int enSub) {
        int fuera = nEf - enSub; // respuestas que están fuera del subgrupo lógico
        String estado;
        if (fuera > 0) estado = "INCONSISTENCIA — " + fuera + " respuesta(s) fuera del filtro lógico";
        else if (nEf == esperado) estado = "OK — Filtro lógico válido";
        else estado = "OK — Filtro lógico válido (faltan " + (esperado - nEf) + " respuesta(s) del subgrupo)";
        return new FilaIntegridad(bloque, variable, sub, esperado, nEf, N - nEf, N == 0 ? 0 : rd(nEf * 100.0 / N, 2), esperado == 0 ? 0 : rd(enSub * 100.0 / esperado, 2), estado);
    }

    private static char clase(Map<String, Object> r) {
        Object o = r.get("situacion_laboral_actual");
        if (o == null) return '?';
        String k = TextCleaner.normKey(o.toString());
        if (k.isBlank()) return '?';
        if (k.contains("emprendimiento")) return 'E';
        if (k.contains("no trabajo") || k.contains("desemple") || k.contains("sin empleo")) return 'D';
        return 'T';
    }

    private Empresas empresas() {
        List<String> nombres = jdbc.queryForList("SELECT nombre_empresa FROM datos_contacto_privados WHERE nombre_empresa IS NOT NULL", String.class);
        Map<String, Integer> porClave = new HashMap<>();
        for (String s : nombres) {
            String k = Sanitizer.companyKey(s);
            if (k != null && !k.isBlank()) porClave.merge(k, 1, Integer::sum);
        }
        int unicas = porClave.size(), conNombre = porClave.values().stream().mapToInt(Integer::intValue).sum();
        int varios = (int) porClave.values().stream().filter(v -> v > 1).count();
        int max = porClave.values().stream().mapToInt(Integer::intValue).max().orElse(0);
        int marcadas = cnt("SELECT count(*) FROM datos_contacto_privados WHERE empresa_repetida IS TRUE");
        int total = cnt("SELECT count(*) FROM datos_contacto_privados");
        int ct = cnt("SELECT count(*) FROM datos_contacto_privados WHERE tipo_perfil = 'Titulado'");
        int ce = cnt("SELECT count(*) FROM datos_contacto_privados WHERE tipo_perfil = 'Empleador'");
        int ca = cnt("SELECT count(*) FROM datos_contacto_privados WHERE tipo_perfil = 'Ambos'");
        int titHuerf = cnt("SELECT count(*) FROM respuestas_titulados r WHERE NOT EXISTS (SELECT 1 FROM datos_contacto_privados c WHERE c.id_participante = r.id_participante)");
        int empHuerf = cnt("SELECT count(*) FROM respuestas_empleadores r WHERE NOT EXISTS (SELECT 1 FROM datos_contacto_privados c WHERE c.id_participante = r.id_participante)");
        int sinResp = cnt("SELECT count(*) FROM datos_contacto_privados c WHERE NOT EXISTS (SELECT 1 FROM respuestas_titulados r WHERE r.id_participante = c.id_participante) "
                + "AND NOT EXISTS (SELECT 1 FROM respuestas_empleadores r WHERE r.id_participante = c.id_participante)");
        String likertFuera = "(" + String.join(" OR ", Arrays.stream(COLUMNAS).map(c -> "\"" + c + "\" < 0 OR \"" + c + "\" > 5").toList()) + ")";
        int fuera = cnt("SELECT count(*) FROM respuestas_empleadores WHERE " + likertFuera)
                + cnt("SELECT count(*) FROM respuestas_titulados WHERE anios_vida_profesional < 0 OR tiempo_desempleado_meses < 0 OR opinion_posgrado_fcyt NOT BETWEEN 0 AND 5 "
                + "OR satisfaccion_global_formacion NOT BETWEEN 0 AND 5 OR concordancia_formacion_requerimientos NOT BETWEEN 0 AND 5 OR pertinencia_labores NOT BETWEEN 0 AND 5");
        int desempMayor = cnt("SELECT count(*) FROM respuestas_titulados WHERE tiempo_desempleado_meses IS NOT NULL AND anios_vida_profesional IS NOT NULL "
                + "AND tiempo_desempleado_meses > anios_vida_profesional * 12 + 0.05");
        int colPers = cnt("SELECT count(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name IN ('respuestas_titulados','respuestas_empleadores') "
                + "AND column_name ~* '(correo|email|mail|telefono|whatsapp|celular|linkedin|nombre_empresa)'");
        boolean ok = titHuerf == 0 && empHuerf == 0 && colPers == 0;
        String msg = ok ? "OK — Las tablas de respuestas no contienen columnas de contacto y todos los registros se enlazan con datos_contacto_privados solo por UUID (id_participante)."
                : "REVISAR — " + (colPers > 0 ? colPers + " columna(s) personal(es) en tablas de respuestas. " : "") + ((titHuerf + empHuerf) > 0 ? (titHuerf + empHuerf) + " respuesta(s) huérfana(s) sin contacto asociado." : "");
        return new Empresas(conNombre, unicas, Math.max(0, conNombre - unicas), varios, max, marcadas, total, ct, ce, ca, titHuerf, empHuerf, sinResp, fuera, desempMayor, colPers, ok, msg);
    }

    // ================================================================== C. Normalidad

    public List<Normalidad> normalidad() {
        return List.of(numerica("Años de vida profesional", "anios_vida_profesional"), numerica("Tiempo desempleado (meses)", "tiempo_desempleado_meses"));
    }

    private Normalidad numerica(String nombre, String col) {
        List<Double> datos = new ArrayList<>();
        int[] nulos = {0};
        jdbc.query("SELECT \"" + col + "\" FROM respuestas_titulados", rs -> {
            Number n = (Number) rs.getObject(1);
            if (n == null) nulos[0]++; else datos.add(n.doubleValue());
        });
        Estadistica.Numerico e = Estadistica.numerico(datos, nulos[0]);
        double[] x = datos.stream().mapToDouble(Double::doubleValue).toArray();
        Double g1 = x.length >= 3 ? rd(Psicometria.asimetria(x), 4) : null, g2 = x.length >= 4 ? rd(Psicometria.curtosisExceso(x), 4) : null;
        Double jb = null, pjb = null;
        if (g1 != null && g2 != null) {
            double v = x.length / 6.0 * (g1 * g1 + g2 * g2 / 4.0);
            jb = rd(v, 4);
            pjb = rd(Distribuciones.pChi2(v, 2), 6);
        }
        int no = e.atipicos().size();
        String rec = g1 == null ? "No calculable (n insuficiente)"
                : Math.abs(g1) > 1.0 ? "Usar mediana / pruebas no paramétricas (Spearman, Kruskal-Wallis)" : "Distribución aproximadamente simétrica";
        return new Normalidad(nombre, col, e.n(), e.nulos(), e.minimo(), e.maximo(), e.rango(), e.media(), e.mediana(), e.moda(), e.desviacion(), e.cv(), e.q1(), e.q3(), e.iqr(),
                e.limiteInferior(), e.limiteSuperior(), no, e.n() == 0 ? 0 : rd(no * 100.0 / e.n(), 2), e.atipicos(), g1, g2, jb, pjb, rec, e.intervalos(), e.boxplot());
    }

    // ================================================================== D. Supuestos de los cruces

    public AuditoriaCruces auditoriaCruces() {
        List<FilaCruce> filas = new ArrayList<>();
        int cumple = 0, adv = 0, nc = 0, na = 0;
        for (Atajo a : CrucesSugeridos.todos()) {
            FilaCruce f;
            try {
                CrucesService.Resultado r = cruces.cruzar(new CrucesService.Peticion(a.encuesta(), "TODOS", a.x(), a.y(), a.z(), a.w(), null));
                f = auditar(a, r.segmentos().get(0), r.segmentos().size());
            } catch (RuntimeException ex) {
                f = new FilaCruce(a.num(), a.encuesta(), a.grupo(), a.titulo(), "ERROR", "—", null, 0, null, false, null, null, null, null, "NO_CALCULABLE",
                        "NO CALCULABLE", "No se pudo evaluar: " + ex.getMessage());
            }
            switch (f.estado()) {
                case "CUMPLE" -> cumple++;
                case "ADVERTENCIA" -> adv++;
                case "NO_APLICA" -> na++;
                default -> nc++;
            }
            filas.add(f);
        }
        return new AuditoriaCruces(filas.size(), cumple, adv, nc, na, filas);
    }

    private static FilaCruce auditar(Atajo a, Segmento s, int nSegmentos) {
        String enc = a.encuesta();
        if (!"CAT_CAT".equals(s.tipo()) || s.contingencia() == null) {
            String prueba = "NUM_NUM".equals(s.tipo()) ? "Pearson / Spearman" : "t de Welch o ANOVA (+ Mann-Whitney / Kruskal-Wallis)";
            return new FilaCruce(a.num(), enc, a.grupo(), a.titulo(), s.tipo(), "—", null, s.nEfectivo(), null, false, null, null, null, null, "NO_APLICA",
                    "NO APLICA χ²", "El cruce incluye una variable numérica: se usa " + prueba + ", que no requiere el supuesto de frecuencias esperadas.");
        }
        var ct = s.contingencia();
        int r = ct.filas().size(), c = ct.columnas().size();
        Chi2 chi = ct.chi2();
        String tabla = r + " × " + c;
        if (chi == null || !chi.calculable() || r < 2 || c < 2) {
            return new FilaCruce(a.num(), enc, a.grupo(), a.titulo(), s.tipo(), tabla, 0, s.nEfectivo(), null, false, null, null, null, null, "NO_CALCULABLE",
                    "NO CALCULABLE", "gl = 0: falta de varianza (menos de 2 categorías) por el filtro lógico del cruce. No se puede aplicar χ².");
        }
        boolean menor1 = false;
        for (double[] fila : ct.esperados()) for (double e : fila) if (e < 1) menor1 = true;
        double pctBajo = chi.pctEsperadoBajo() == null ? 0 : chi.pctEsperadoBajo();
        boolean cumple = (100 - pctBajo) >= 80 && !menor1;
        String estado = cumple ? "CUMPLE" : "ADVERTENCIA";
        String dict = cumple ? "CUMPLE χ²" : "ADVERTENCIA: Celdas < 5";
        String rec = cumple ? "Supuesto de frecuencias esperadas satisfecho (≥ 80 % de celdas con esperada ≥ 5 y ninguna < 1)."
                : "Reagrupar categorías o aplicar la prueba exacta de Fisher / simulación de Monte Carlo; el p-valor del χ² es solo indicativo."
                + (menor1 ? " Hay celdas con frecuencia esperada < 1." : "");
        return new FilaCruce(a.num(), enc, a.grupo(), a.titulo(), s.tipo(), tabla, chi.gl(), s.nEfectivo(), rd(pctBajo, 2), menor1, chi.chi2(), chi.p(), chi.cramerV(), chi.fuerza(),
                estado, dict, rec);
    }

    // ================================================================== E. Simulación

    public AuditoriaSimulacion auditoriaSimulacion() {
        Params p = Params.porDefecto().acotar();
        SimulacionService.Resultado res = simulacion.simular(p);
        List<Verificacion> ver = new ArrayList<>();
        int nTit = cnt("SELECT count(*) FROM respuestas_titulados");
        ver.add(v("Titulados en la base (N)", String.valueOf(res.posgrado().nTitulados()), String.valueOf(nTit), res.posgrado().nTitulados() == nTit));
        int conResp = cnt("SELECT count(*) FROM respuestas_titulados WHERE interes_posgrado IS NOT NULL"), inter = cnt("SELECT count(*) FROM respuestas_titulados WHERE interes_posgrado IS TRUE");
        ver.add(v("Titulados con respuesta de interés en posgrado", String.valueOf(res.posgrado().nConRespuesta()), String.valueOf(conResp), res.posgrado().nConRespuesta() == conResp));
        ver.add(v("Titulados interesados en posgrado", String.valueOf(res.posgrado().nInteresados()), String.valueOf(inter), res.posgrado().nInteresados() == inter));
        double pctI = conResp == 0 ? 0 : inter * 100.0 / conResp;
        ver.add(v("% de interés en posgrado", f2(res.posgrado().pctInteres()), f2(pctI), Math.abs(res.posgrado().pctInteres() - pctI) < 1e-6));
        int nEmp = cnt("SELECT count(*) FROM respuestas_empleadores WHERE posibilidad_contratacion_futura IS NOT NULL");
        ver.add(v("Empleadores con respuesta de contratación futura", String.valueOf(res.demanda().nEmpleadores()), String.valueOf(nEmp), res.demanda().nEmpleadores() <= nEmp,
                "La simulación descarta respuestas de relleno; debe ser ≤ al conteo bruto."));
        double suma = res.demanda().shareAlta() + res.demanda().shareMedia() + res.demanda().shareBaja();
        ver.add(v("Alta + media + baja probabilidad de contratar (proporción)", f2(suma * 100) + " %", "≤ 100 %", suma <= 1.0 + 1e-9));
        Map<String, Object> red = jdbc.queryForMap("SELECT count(*) AS n, count(*) FILTER (WHERE acepta_red_contactos IS TRUE) AS si FROM datos_contacto_privados WHERE tipo_perfil IN ('Titulado','Ambos')");
        int rn = ((Number) red.get("n")).intValue(), rs = ((Number) red.get("si")).intValue();
        ver.add(v("Participantes de la red de egresados", String.valueOf(res.red().nParticipantes()), String.valueOf(rn), res.red().nParticipantes() == rn));
        double pa = rn == 0 ? 0 : rs * 100.0 / rn;
        ver.add(v("% que acepta integrar la red", f2(res.red().pctAcepta()), f2(pa), Math.abs(res.red().pctAcepta() - pa) < 1e-6));
        Set<String> unicas = new HashSet<>();
        for (String s : jdbc.queryForList("SELECT nombre_empresa FROM datos_contacto_privados WHERE nombre_empresa IS NOT NULL", String.class)) {
            String k = Sanitizer.companyKey(s);
            if (k != null && !k.isBlank()) unicas.add(k);
        }
        ver.add(v("Empresas únicas (referencia del universo de organizaciones)", String.valueOf(unicas.size()), String.valueOf(unicas.size()), true,
                "Informativo: el universo de la simulación (" + (int) p.universoOrg() + " organizaciones) es un supuesto editable, no un dato de la base."));

        Map<String, List<Double>> dem = new LinkedHashMap<>(), rd = new LinkedHashMap<>();
        for (SimulacionService.Serie s : res.demanda().series()) dem.put(s.escenario(), s.valores());
        for (SimulacionService.Serie s : res.red().series()) rd.put(s.escenario(), s.valores());
        List<Coherencia> coh = new ArrayList<>();
        coh.add(coherencia("Demanda laboral (años 1–" + p.anios() + ")", dem));
        coh.add(coherencia("Red de egresados (años 0–" + p.anios() + ")", rd));
        Map<String, List<Double>> coh3 = new LinkedHashMap<>();
        for (Escenario e : Escenario.values()) coh3.put(e.nombre, List.of(res.posgrado().totalCohorte().get(e.nombre)));
        coh.add(coherencia("Cohorte potencial de posgrado (total)", coh3));
        Map<String, List<Double>> cohF = new LinkedHashMap<>();
        for (Escenario e : Escenario.values()) cohF.put(e.nombre, List.of(res.posgrado().totalCohorteFcyt().get(e.nombre)));
        coh.add(coherencia("Cohorte potencial de posgrado preferente UMSS/FCyT", cohF));

        List<Sensibilidad> sens = sensibilidad(p, res);
        // coherencia también en la matriz de sensibilidad
        boolean sensOk = sens.stream().allMatch(s -> s.conservador() <= s.base() + 1e-9 && s.base() <= s.optimista() + 1e-9);
        coh.add(new Coherencia("Matriz de sensibilidad (±10 % y ±20 %)", "Conservador ≤ Base ≤ Optimista en las " + sens.size() + " filas", sensOk ? "OK" : "REVISAR"));
        boolean todo = coh.stream().allMatch(c -> "OK".equals(c.estado()));
        return new AuditoriaSimulacion(ver, sens, coh, todo ? "OK — Conservador ≤ Base ≤ Optimista en todas las series" : "REVISAR — hay series que no cumplen Conservador ≤ Base ≤ Optimista", dem, rd);
    }

    private static String f2(double v) { return String.format(Locale.US, "%.2f", v); }

    private static Verificacion v(String p, String a, String b, boolean ok) { return v(p, a, b, ok, null); }

    private static Verificacion v(String p, String a, String b, boolean ok, String nota) {
        return new Verificacion(p, a, b + (nota == null ? "" : "  (" + nota + ")"), ok ? "OK" : "REVISAR");
    }

    private static Coherencia coherencia(String serie, Map<String, List<Double>> s) {
        List<Double> c = s.get(Escenario.CONSERVADOR.nombre), b = s.get(Escenario.BASE.nombre), o = s.get(Escenario.OPTIMISTA.nombre);
        boolean ok = true;
        int mal = -1;
        for (int i = 0; i < b.size(); i++) {
            if (!(c.get(i) <= b.get(i) + 1e-9 && b.get(i) <= o.get(i) + 1e-9)) { ok = false; mal = i; break; }
        }
        return new Coherencia(serie, ok ? "Conservador ≤ Base ≤ Optimista en los " + b.size() + " punto(s)" : "Se rompe en el punto " + (mal + 1), ok ? "OK" : "REVISAR");
    }

    private double cohorteTotal(Params p, Escenario e, SimulacionService.Resultado r) {
        double pct = r.posgrado().pctInteres() / 100.0, tot = 0;
        for (SimulacionService.AreaPosgrado a : r.posgrado().areas()) tot += ModeloSimulacion.cohorte(p, e, pct, a.pctDeInteresados() / 100.0);
        return ModeloSimulacion.redondear(tot);
    }

    private double demandaFinal(Params p, Escenario e, SimulacionService.Resultado r) {
        List<Double> l = ModeloSimulacion.demanda(p, e, r.demanda().shareAlta(), r.demanda().shareMedia(), r.demanda().shareBaja());
        return l.get(l.size() - 1);
    }

    private List<Sensibilidad> sensibilidad(Params base, SimulacionService.Resultado res) {
        List<Sensibilidad> out = new ArrayList<>();
        int[] vars = {-20, -10, 0, 10, 20};
        String[] nombres = {"Tasa de crecimiento anual de la demanda", "Probabilidades de contratación (alta/media/baja)", "Ingenieros por organización que contrata", "Tasa de conversión a posgrado"};
        for (int k = 0; k < nombres.length; k++) {
            double[] ref = new double[3];
            for (int var : vars) {
                double f = 1 + var / 100.0;
                Params q = (switch (k) {
                    case 0 -> new Params(base.universoOrg(), base.ingPorOrg(), base.crecimientoPct() * f, base.pAlta(), base.pMedia(), base.pBaja(), base.variacionEscenarioPct(),
                            base.deltaCrecimientoPp(), base.egresadosActivos(), base.conversionPosgrado(), base.nuevosTituladosAnio(), base.anios());
                    case 1 -> new Params(base.universoOrg(), base.ingPorOrg(), base.crecimientoPct(), base.pAlta() * f, base.pMedia() * f, base.pBaja() * f, base.variacionEscenarioPct(),
                            base.deltaCrecimientoPp(), base.egresadosActivos(), base.conversionPosgrado(), base.nuevosTituladosAnio(), base.anios());
                    case 2 -> new Params(base.universoOrg(), base.ingPorOrg() * f, base.crecimientoPct(), base.pAlta(), base.pMedia(), base.pBaja(), base.variacionEscenarioPct(),
                            base.deltaCrecimientoPp(), base.egresadosActivos(), base.conversionPosgrado(), base.nuevosTituladosAnio(), base.anios());
                    default -> new Params(base.universoOrg(), base.ingPorOrg(), base.crecimientoPct(), base.pAlta(), base.pMedia(), base.pBaja(), base.variacionEscenarioPct(),
                            base.deltaCrecimientoPp(), base.egresadosActivos(), base.conversionPosgrado() * f, base.nuevosTituladosAnio(), base.anios());
                }).acotar();
                double[] y = new double[3];
                int i = 0;
                for (Escenario e : Escenario.values()) y[i++] = k == 3 ? cohorteTotal(q, e, res) : demandaFinal(q, e, res);
                if (var == 0) ref = y;
                double valor = switch (k) { case 0 -> q.crecimientoPct(); case 1 -> q.pAlta(); case 2 -> q.ingPorOrg(); default -> q.conversionPosgrado(); };
                out.add(new Sensibilidad(nombres[k], k == 3 ? "Cohorte potencial total de posgrado" : "Demanda laboral en el año " + base.anios(), var, rd(valor, 4),
                        y[0], y[1], y[2], 0));
            }
            // Δ% de la base respecto del punto 0 (se calcula con la referencia ya conocida)
            double refBase = ref[1];
            for (int i = out.size() - vars.length; i < out.size(); i++) {
                Sensibilidad s = out.get(i);
                out.set(i, new Sensibilidad(s.parametro(), s.metrica(), s.variacionPct(), s.valorParametro(), s.conservador(), s.base(), s.optimista(),
                        refBase == 0 ? 0 : rd((s.base() - refBase) * 100.0 / refBase, 2)));
            }
        }
        return out;
    }

    // ================================================================== F. Certificación

    public Certificacion certificacion() {
        int nt = cnt("SELECT count(*) FROM respuestas_titulados"), ne = cnt("SELECT count(*) FROM respuestas_empleadores");
        Set<String> unicas = new HashSet<>();
        for (String s : jdbc.queryForList("SELECT nombre_empresa FROM datos_contacto_privados WHERE nombre_empresa IS NOT NULL", String.class)) {
            String k = Sanitizer.companyKey(s);
            if (k != null && !k.isBlank()) unicas.add(k);
        }
        String ht = huella(Encuesta.TITULADOS), he = huella(Encuesta.EMPLEADORES);
        return new Certificacion(ahora(), "America/La_Paz (UTC−04:00)", nt, ne, unicas.size(), ht, he, Sanitizer.sha256(ht + he), "/reportes/xlsx",
                "El libro Excel de /reportes y esta vista leen las mismas tablas (respuestas_titulados, respuestas_empleadores y datos_contacto_privados). "
                        + "La huella SHA-256 se calcula sobre las filas limpias (sin id_participante ni id_respuesta) y debe coincidir mientras los datos no cambien.");
    }

    /** SHA-256 de todas las filas de la tabla en el mismo orden y con las mismas columnas que exportan los reportes (sin identificadores). */
    String huella(Encuesta enc) {
        return Sanitizer.sha256(jdbc.query("SELECT * FROM " + enc.tabla + " ORDER BY fecha_registro", rs -> {
            ResultSetMetaData md = rs.getMetaData();
            List<Integer> cols = new ArrayList<>();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                String l = md.getColumnLabel(i);
                if (!l.equals("id_participante") && !l.equals("id_respuesta")) cols.add(i);
            }
            StringBuilder sb = new StringBuilder();
            while (rs.next()) {
                for (int i : cols) {
                    Object o = rs.getObject(i);
                    sb.append(o == null ? "" : o instanceof java.math.BigDecimal bd ? bd.stripTrailingZeros().toPlainString() : o.toString()).append('\u001f');
                }
                sb.append('\u001e');
            }
            return sb.toString();
        }));
    }
}
