package bo.umss.encuestas.service;

import bo.umss.encuestas.service.ModeloSimulacion.Escenario;
import bo.umss.encuestas.service.ModeloSimulacion.Params;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

/** Lee indicadores reales de Supabase y los combina con ModeloSimulacion. Nunca lee ni expone datos personales. */
@Service
public class SimulacionService {

    public record Categoria(String etiqueta, int n, double pct, String clase) {}
    public record Serie(String escenario, List<Double> valores) {}
    public record Demanda(int nEmpleadores, List<Categoria> categorias, int sinClasificar, double shareAlta, double shareMedia, double shareBaja,
                          List<Integer> anios, List<Serie> series) {}
    public record AreaPosgrado(String area, int n, double pctDeInteresados, double pctUmss, Map<String, Double> cohorte, Map<String, Double> cohorteFcyt) {}
    public record Posgrado(int nTitulados, int nConRespuesta, int nInteresados, double pctInteres, List<AreaPosgrado> areas,
                           List<Categoria> instituciones, List<Categoria> financiamiento, Map<String, Double> totalCohorte, Map<String, Double> totalCohorteFcyt) {}
    public record Red(int nParticipantes, int nAcepta, double pctAcepta, List<Integer> anios, List<Serie> series) {}
    public record Indicador(String id, String nombre, Double valor, String unidad, int n, String detalle) {}
    public record FilaArcusur(String indicador, Double valor, String unidad, int n, String autoevaluacion, String plan, String red) {}
    public record Resultado(Params params, Demanda demanda, Posgrado posgrado, Red red, List<FilaArcusur> arcusur, List<String> notas) {}

    private final JdbcTemplate jdbc;

    public SimulacionService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public Resultado simular(Params pIn) {
        Params p = pIn.acotar();
        List<String> notas = new ArrayList<>();
        Demanda d = demanda(p);
        Posgrado pg = posgrado(p);
        Red r = red(p);
        List<FilaArcusur> m = arcusur(d, pg, r);
        notas.add("Las proporciones (probabilidad de contratación, interés en posgrado, áreas, instituciones, red) son datos reales de la encuesta; "
                + "el universo de organizaciones, los ingenieros por contratación, el crecimiento y las conversiones son supuestos editables.");
        notas.add("Los índices Likert se normalizan a 0–100 por escala de origen (histórico 1–3/1–4 y formulario web 1–5); «No sabe» no cuenta.");
        if (d.nEmpleadores() < 30) notas.add("Hay pocos empleadores con respuesta (" + d.nEmpleadores() + "): la proyección de demanda es solo orientativa.");
        if (pg.nConRespuesta() < 30) notas.add("Hay pocos titulados con respuesta sobre posgrado (" + pg.nConRespuesta() + "): la cohorte estimada es orientativa.");
        return new Resultado(p, d, pg, r, m, notas);
    }

    // ---------------------------------------------------------------- 1) demanda

    static String claseContratacion(String texto) {
        String k = TextCleaner.normKey(texto);
        if (k.contains("alta probabilidad")) return "ALTA";
        if (k.contains("crecimiento") || k.contains("nuevos proyectos")) return "MEDIA";
        if (k.contains("no se tiene prevista") || k.contains("prevista")) return "BAJA";
        if (k.contains("no requiere")) return "NINGUNA";
        return "OTRA";
    }

    private Demanda demanda(Params p) {
        List<String> vals = jdbc.queryForList("SELECT posibilidad_contratacion_futura FROM respuestas_empleadores WHERE posibilidad_contratacion_futura IS NOT NULL", String.class);
        Map<String, Integer> f = new LinkedHashMap<>();
        Map<String, String> clase = new HashMap<>();
        int n = 0, sin = 0;
        Map<String, Integer> porClase = new HashMap<>();
        for (String v : vals) {
            String s = TextCleaner.collapse(v);
            if (s == null || TextCleaner.esRelleno(s)) continue;
            n++;
            f.merge(s, 1, Integer::sum);
            String c = claseContratacion(s);
            clase.put(s, c);
            porClase.merge(c, 1, Integer::sum);
            if (c.equals("OTRA")) sin++;
        }
        List<Categoria> cats = new ArrayList<>();
        final int total = n;
        f.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> cats.add(new Categoria(e.getKey(), e.getValue(), total == 0 ? 0 : e.getValue() * 100.0 / total, clase.get(e.getKey()))));
        int base = Math.max(1, n);
        double a = porClase.getOrDefault("ALTA", 0) / (double) base, m = porClase.getOrDefault("MEDIA", 0) / (double) base, b = porClase.getOrDefault("BAJA", 0) / (double) base;
        List<Integer> anios = new ArrayList<>();
        for (int t = 1; t <= p.anios(); t++) anios.add(t);
        List<Serie> series = new ArrayList<>();
        for (Escenario e : Escenario.values()) series.add(new Serie(e.nombre, ModeloSimulacion.demanda(p, e, a, m, b)));
        return new Demanda(n, cats, sin, a, m, b, anios, series);
    }

    // ---------------------------------------------------------------- 2) posgrado

    private static boolean esUmss(String inst) {
        String k = TextCleaner.normKey(inst);
        return k.contains("fcyt") || k.contains("eupg") || k.contains("umss") || k.contains("san simon");
    }

    private Posgrado posgrado(Params p) {
        List<Map<String, Object>> filas = jdbc.queryForList("SELECT interes_posgrado, area_interes_posgrado, institucion_posgrado_interes, financiamiento_posgrado FROM respuestas_titulados");
        int nTit = filas.size(), conResp = 0, interesados = 0;
        Map<String, Integer> areas = new LinkedHashMap<>(), areasUmss = new HashMap<>(), inst = new LinkedHashMap<>(), fin = new LinkedHashMap<>();
        int areaTotal = 0;
        for (Map<String, Object> r : filas) {
            Object i = r.get("interes_posgrado");
            if (i == null) continue;
            conResp++;
            if (!Boolean.TRUE.equals(i)) continue;
            interesados++;
            String area = TextCleaner.collapse(str(r.get("area_interes_posgrado")));
            String in = TextCleaner.collapse(str(r.get("institucion_posgrado_interes")));
            String fi = TextCleaner.collapse(str(r.get("financiamiento_posgrado")));
            if (area != null && !TextCleaner.esRelleno(area)) {
                areas.merge(area, 1, Integer::sum);
                areaTotal++;
                if (in != null && esUmss(in)) areasUmss.merge(area, 1, Integer::sum);
            }
            if (in != null && !TextCleaner.esRelleno(in)) inst.merge(in, 1, Integer::sum);
            if (fi != null && !TextCleaner.esRelleno(fi)) fin.merge(fi, 1, Integer::sum);
        }
        double pctInteres = conResp == 0 ? 0 : interesados / (double) conResp;
        List<AreaPosgrado> lista = new ArrayList<>();
        Map<String, Double> tot = new LinkedHashMap<>(), totF = new LinkedHashMap<>();
        for (Escenario e : Escenario.values()) { tot.put(e.nombre, 0.0); totF.put(e.nombre, 0.0); }
        final int at = areaTotal;
        for (var en : areas.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).toList()) {
            double share = at == 0 ? 0 : en.getValue() / (double) at;
            double pu = en.getValue() == 0 ? 0 : areasUmss.getOrDefault(en.getKey(), 0) / (double) en.getValue();
            Map<String, Double> c = new LinkedHashMap<>(), cf = new LinkedHashMap<>();
            for (Escenario e : Escenario.values()) {
                double v = ModeloSimulacion.cohorte(p, e, pctInteres, share);
                c.put(e.nombre, v);
                cf.put(e.nombre, ModeloSimulacion.redondear(v * pu));
                tot.merge(e.nombre, v, Double::sum);
                totF.merge(e.nombre, v * pu, Double::sum);
            }
            lista.add(new AreaPosgrado(en.getKey(), en.getValue(), share * 100, pu * 100, c, cf));
        }
        tot.replaceAll((k, v) -> ModeloSimulacion.redondear(v));
        totF.replaceAll((k, v) -> ModeloSimulacion.redondear(v));
        return new Posgrado(nTit, conResp, interesados, pctInteres * 100, lista, categorias(inst), categorias(fin), tot, totF);
    }

    private static String str(Object o) { return o == null ? null : o.toString(); }

    private static List<Categoria> categorias(Map<String, Integer> f) {
        int t = f.values().stream().mapToInt(Integer::intValue).sum();
        List<Categoria> l = new ArrayList<>();
        f.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(e -> l.add(new Categoria(e.getKey(), e.getValue(), t == 0 ? 0 : e.getValue() * 100.0 / t, null)));
        return l;
    }

    // ---------------------------------------------------------------- 3) red de egresados

    private Red red(Params p) {
        Map<String, Object> r = jdbc.queryForMap("SELECT count(*) AS n, count(*) FILTER (WHERE acepta_red_contactos IS TRUE) AS si "
                + "FROM datos_contacto_privados WHERE tipo_perfil IN ('Titulado','Ambos')");
        int n = ((Number) r.get("n")).intValue(), si = ((Number) r.get("si")).intValue();
        double pct = n == 0 ? 0 : si / (double) n;
        List<Integer> anios = new ArrayList<>();
        for (int t = 0; t <= p.anios(); t++) anios.add(t);
        List<Serie> series = new ArrayList<>();
        for (Escenario e : Escenario.values()) series.add(new Serie(e.nombre, ModeloSimulacion.red(p, e, pct)));
        return new Red(n, si, pct * 100, anios, series);
    }

    // ---------------------------------------------------------------- 4) ARCUSUR

    /** Índice medio 0–100 de una columna Likert, normalizado por origen (histórico: maxHist, web: 5). */
    private Indicador indiceLikert(String id, String nombre, String tabla, String columna, int maxHist) {
        List<Map<String, Object>> filas = jdbc.queryForList("SELECT origen_dato, \"" + columna + "\" AS v FROM " + tabla + " WHERE \"" + columna + "\" IS NOT NULL");
        double suma = 0;
        int n = 0;
        for (Map<String, Object> f : filas) {
            int max = "FORMULARIO_WEB".equals(f.get("origen_dato")) ? 5 : maxHist;
            Double idx = ModeloSimulacion.indiceLikert(((Number) f.get("v")).intValue(), max);
            if (idx != null) { suma += idx; n++; }
        }
        return new Indicador(id, nombre, n == 0 ? null : Math.round(suma / n * 10.0) / 10.0, "índice 0–100", n, columna);
    }

    private List<FilaArcusur> arcusur(Demanda d, Posgrado pg, Red r) {
        List<FilaArcusur> m = new ArrayList<>();
        // Empleabilidad (titulados)
        List<String> sit = jdbc.queryForList("SELECT situacion_laboral_actual FROM respuestas_titulados WHERE situacion_laboral_actual IS NOT NULL", String.class);
        int ns = 0, ocupados = 0;
        for (String s : sit) {
            String k = TextCleaner.normKey(s);
            if (k.isBlank()) continue;
            ns++;
            if (!k.contains("no trabajo") && !k.contains("desemple") && !k.contains("sin empleo")) ocupados++;
        }
        m.add(new FilaArcusur("Titulados con ocupación (trabajan o emprenden)", ns == 0 ? null : ocupados * 100.0 / ns, "%", ns,
                "Indicador de empleabilidad y seguimiento de graduados", "Meta de inserción laboral del plan estratégico", "Segmento activo de la red"));
        Double meses = jdbc.queryForObject("SELECT avg(tiempo_desempleado_meses) FROM respuestas_titulados WHERE tiempo_desempleado_meses IS NOT NULL", Double.class);
        Integer nm = jdbc.queryForObject("SELECT count(tiempo_desempleado_meses) FROM respuestas_titulados", Integer.class);
        m.add(new FilaArcusur("Tiempo medio de desempleo tras titularse", meses == null ? null : Math.round(meses * 10.0) / 10.0, "meses", nm == null ? 0 : nm,
                "Evidencia de pertinencia de la formación", "Línea base para metas de reducción", "Mentoría y bolsa de trabajo"));
        m.add(new FilaArcusur("Empleadores con alta probabilidad de contratar", d.shareAlta() * 100, "%", d.nEmpleadores(),
                "Demanda del entorno laboral", "Dimensionamiento de cupos y oferta académica", "Oportunidades laborales para la red"));
        Integer c5 = jdbc.queryForObject("SELECT count(contrato_ultimos_5_anios) FROM respuestas_empleadores", Integer.class);
        Integer c5s = jdbc.queryForObject("SELECT count(*) FROM respuestas_empleadores WHERE contrato_ultimos_5_anios IS TRUE", Integer.class);
        m.add(new FilaArcusur("Empleadores que contrataron ingenieros en los últimos 5 años", c5 == null || c5 == 0 ? null : c5s * 100.0 / c5, "%", c5 == null ? 0 : c5,
                "Evidencia de inserción efectiva", "Indicador de vínculo con el entorno", "Empresas aliadas de la red"));
        // Competencias técnicas, ética, vinculación (empleadores)
        for (Indicador i : List.of(
                indiceLikert("tec", "Competencias técnicas: título consistente con las competencias", "respuestas_empleadores", "likert_02_titulo_consistente", 3),
                indiceLikert("tec2", "Competencias técnicas: formación y desempeño integral", "respuestas_empleadores", "likert_06_formacion_desempeno_integral", 3),
                indiceLikert("lab", "Competencias laborales evidenciadas por los titulados", "respuestas_empleadores", "likert_08_evidencia_competencias_lab", 3))) {
            m.add(new FilaArcusur(i.nombre(), i.valor(), i.unidad(), i.n(), "Evaluación del perfil de egreso por empleadores", "Ajustes curriculares y metas de competencias", "Retroalimentación de empleadores a la red"));
        }
        Indicador etica = indiceLikert("etica", "Ética y valores demostrados por los titulados", "respuestas_empleadores", "likert_09_demuestran_valores_etica", 3);
        m.add(new FilaArcusur(etica.nombre(), etica.valor(), etica.unidad(), etica.n(), "Valores y ética en el perfil de egreso", "Eje de formación integral", "Código de conducta de la red"));
        Indicador conv = indiceLikert("conv", "Vínculos y oportunidades laborales (convenios/pasantías)", "respuestas_empleadores", "likert_11_vinculos_oportunidades_lab", 3);
        Indicador pas = indiceLikert("pas", "Participación en difusión de pasantías", "respuestas_empleadores", "likert_13_participo_difusion_pasantias", 3);
        m.add(new FilaArcusur(conv.nombre(), conv.valor(), conv.unidad(), conv.n(), "Vinculación con el entorno", "Convenios y pasantías a firmar", "Pasantías para egresados y estudiantes"));
        m.add(new FilaArcusur(pas.nombre(), pas.valor(), pas.unidad(), pas.n(), "Vinculación con el entorno", "Convenios y pasantías a firmar", "Pasantías para egresados y estudiantes"));
        // Posgrado
        m.add(new FilaArcusur("Titulados interesados en posgrado", pg.nConRespuesta() == 0 ? null : pg.pctInteres(), "%", pg.nConRespuesta(),
                "Educación continua de graduados", "Oferta de posgrado FCyT (cohortes estimadas)", "Formación continua de la red"));
        Indicador op = indiceLikert("opg", "Opinión: existen programas de posgrado FCyT afines", "respuestas_titulados", "opinion_posgrado_fcyt", 4);
        m.add(new FilaArcusur(op.nombre(), op.valor(), op.unidad(), op.n(), "Percepción de graduados sobre la oferta de posgrado", "Prioridad de nuevos programas", "Difusión de programas"));
        // Red
        m.add(new FilaArcusur("Titulados que aceptan integrar la red de egresados", r.nParticipantes() == 0 ? null : r.pctAcepta(), "%", r.nParticipantes(),
                "Seguimiento de graduados", "Meta de crecimiento de la red", "Base de la red (sin exponer datos personales)"));
        return m;
    }
}
