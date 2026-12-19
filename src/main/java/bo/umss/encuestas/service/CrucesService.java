package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.Catalogo;
import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.catalog.TipoVariable;
import bo.umss.encuestas.catalog.VariableDef;
import bo.umss.encuestas.service.MotorCruces.Segmento;
import bo.umss.encuestas.service.MotorCruces.Var;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

/** Orquesta el cruce: lee columnas (lista blanca), convierte valores, filtra (W), segmenta (Z) y delega en MotorCruces. */
@Service
public class CrucesService {

    public static final String VIRTUAL_RED = "acepta_red_contactos";
    private static final VariableDef DEF_RED = new VariableDef(VIRTUAL_RED, "aceptaRedContactos",
            "Interés en red de egresados", TipoVariable.BOOLEANA, null, null, 0);
    private static final Set<String> ORIGENES = Set.of("TODOS", "EXCEL_HISTORICO", "FORMULARIO_WEB");
    private static final int MAX_SEGMENTOS_Z = 8;

    public record Peticion(String encuesta, String origen, String x, String y, String z, String w, String wValor) {}

    public record Resultado(String encuesta, String origen, String tipo, String x, String y, String z, String w,
                            List<String> filtrosActivos, int registrosOrigen, int registrosTrasFiltro,
                            List<String> advertencias, List<Segmento> segmentos) {}

    public record Valor(String valor, int n) {}

    private final JdbcTemplate jdbc;
    private final Catalogo catalogo;

    public CrucesService(JdbcTemplate jdbc, Catalogo catalogo) {
        this.jdbc = jdbc;
        this.catalogo = catalogo;
    }

    // ------------------------------------------------------------------ variables

    public List<VariableDef> variables(Encuesta enc) {
        List<VariableDef> l = new ArrayList<>(catalogo.analizables(enc));
        if (enc == Encuesta.TITULADOS) l.add(DEF_RED);
        return l;
    }

    private VariableDef def(Encuesta enc, String columna) {
        if (columna == null || columna.isBlank()) return null;
        if (enc == Encuesta.TITULADOS && VIRTUAL_RED.equals(columna)) return DEF_RED;
        VariableDef d = catalogo.porColumna(enc, columna)
                .orElseThrow(() -> new IllegalArgumentException("Variable desconocida: " + columna));
        if (!d.analizable()) {
            throw new IllegalArgumentException("«" + d.etiqueta() + "» es un campo de texto libre y no se puede cruzar. "
                    + "Elija una variable numérica, categórica, Likert, sí/no o de selección múltiple.");
        }
        return d;
    }

    private static Var aVar(VariableDef d) {
        return new Var(d.columna(), d.etiqueta(), d.tipo(), d.orden());
    }

    private static String origen(String o) {
        String org = o == null || o.isBlank() ? "TODOS" : o.toUpperCase(Locale.ROOT);
        if (!ORIGENES.contains(org)) throw new IllegalArgumentException("Origen inválido: " + o);
        return org;
    }

    // ------------------------------------------------------------------ lectura

    /** Valores crudos por variable: columna → lista alineada por registro. */
    private Map<String, List<Object>> leer(Encuesta enc, String org, Collection<VariableDef> defs) {
        List<VariableDef> lista = new ArrayList<>(defs);
        boolean unir = lista.stream().anyMatch(d -> VIRTUAL_RED.equals(d.columna()));
        StringBuilder sql = new StringBuilder("SELECT ");
        for (int i = 0; i < lista.size(); i++) {
            VariableDef d = lista.get(i);
            if (i > 0) sql.append(", ");
            sql.append(VIRTUAL_RED.equals(d.columna()) ? "c.\"" + VIRTUAL_RED + "\"" : "t.\"" + d.columna() + "\"");
        }
        sql.append(" FROM ").append(enc.tabla).append(" t");
        if (unir) sql.append(" LEFT JOIN datos_contacto_privados c ON c.id_participante = t.id_participante");
        if (!org.equals("TODOS")) sql.append(" WHERE t.origen_dato = ?");
        List<Map<String, Object>> filas = org.equals("TODOS") ? jdbc.queryForList(sql.toString())
                : jdbc.queryForList(sql.toString(), org);
        Map<String, List<Object>> out = new LinkedHashMap<>();
        for (VariableDef d : lista) out.put(d.columna(), new ArrayList<>(filas.size()));
        for (Map<String, Object> f : filas) {
            for (VariableDef d : lista) {
                Object v = f.get(d.columna());
                out.get(d.columna()).add(v);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ conversión

    /** Convierte la columna cruda a: Double (numérica), List<String> (categorías) o null (vacío / no aplica). */
    static List<Object> convertir(VariableDef d, List<Object> crudo) {
        List<Object> out = new ArrayList<>(crudo.size());
        if (d.tipo() == TipoVariable.NUMERICA) {
            for (Object o : crudo) out.add(o instanceof Number n ? (Object) n.doubleValue() : null);
            return out;
        }
        boolean multiple = d.tipo() == TipoVariable.MULTIPLE;
        // 1) lista de ítems por registro; 2) forma canónica = la más usada por clave normalizada
        List<List<String>> items = new ArrayList<>(crudo.size());
        Map<String, Map<String, Integer>> formas = new HashMap<>();
        for (Object o : crudo) {
            Object e = d.tipo() == TipoVariable.LIKERT || d.tipo() == TipoVariable.BOOLEANA ? AnalisisService.etiqueta(d, o) : o;
            String s = e == null ? null : TextCleaner.collapse(e.toString());
            if (s == null || TextCleaner.esRelleno(s)) { items.add(null); continue; }
            List<String> partes = multiple ? TextCleaner.dividirMultiple(s) : List.of(s);
            if (partes.isEmpty()) { items.add(null); continue; }
            List<String> fila = new ArrayList<>();
            Set<String> vistas = new HashSet<>();
            for (String p : partes) {
                if (multiple && TextCleaner.normKey(p).startsWith("otro:")) p = "Otro (especificado)";
                String k = TextCleaner.normKey(p);
                if (!vistas.add(k)) continue;
                formas.computeIfAbsent(k, x -> new HashMap<>()).merge(p, 1, Integer::sum);
                fila.add(p);
            }
            items.add(fila);
        }
        Map<String, String> canon = new HashMap<>();
        for (var en : formas.entrySet()) {
            String best = en.getValue().entrySet().stream()
                    .max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey())).get().getKey();
            if (d.orden() != null) for (String c : d.orden()) if (TextCleaner.normKey(c).equals(en.getKey())) best = c;
            canon.put(en.getKey(), best);
        }
        for (List<String> fila : items) {
            if (fila == null) { out.add(null); continue; }
            out.add(fila.stream().map(p -> canon.get(TextCleaner.normKey(p))).toList());
        }
        return out;
    }

    // ------------------------------------------------------------------ valores para el filtro W

    public List<Valor> valores(String encuesta, String origen, String variable) {
        Encuesta enc = Encuesta.of(encuesta);
        VariableDef d = def(enc, variable);
        if (d == null) throw new IllegalArgumentException("Falta la variable.");
        if (d.tipo() == TipoVariable.NUMERICA) {
            throw new IllegalArgumentException("El filtro adicional (W) debe ser una variable categórica; «" + d.etiqueta() + "» es numérica.");
        }
        List<Object> conv = convertir(d, leer(enc, origen(origen), List.of(d)).get(d.columna()));
        Map<String, Integer> f = new HashMap<>();
        for (Object o : conv) for (String s : MotorCruces.cats(o)) f.merge(s, 1, Integer::sum);
        List<Valor> out = new ArrayList<>();
        f.forEach((k, v) -> out.add(new Valor(k, v)));
        out.sort(Comparator.comparingInt(Valor::n).reversed().thenComparing(Valor::valor));
        return out;
    }

    // ------------------------------------------------------------------ cruce

    public Resultado cruzar(Peticion p) {
        Encuesta enc = Encuesta.of(p.encuesta());
        String org = origen(p.origen());
        VariableDef dx = def(enc, p.x()), dy = def(enc, p.y()), dz = def(enc, p.z()), dw = def(enc, p.w());
        if (dx == null || dy == null) throw new IllegalArgumentException("Debe elegir la variable X (filas) y la variable Y (columnas).");
        if (dx.columna().equals(dy.columna())) throw new IllegalArgumentException("X e Y deben ser variables distintas.");
        Set<String> usadas = new HashSet<>(List.of(dx.columna(), dy.columna()));
        if (dz != null && !usadas.add(dz.columna())) throw new IllegalArgumentException("La capa Z debe ser distinta de X e Y.");
        if (dw != null && !usadas.add(dw.columna())) throw new IllegalArgumentException("El filtro W debe ser distinto de X, Y y Z.");
        if (dz != null && dz.tipo() == TipoVariable.NUMERICA) throw new IllegalArgumentException("La capa Z debe ser categórica; «" + dz.etiqueta() + "» es numérica.");
        if (dw != null && dw.tipo() == TipoVariable.NUMERICA) throw new IllegalArgumentException("El filtro W debe ser categórico; «" + dw.etiqueta() + "» es numérico.");
        boolean hayW = dw != null && p.wValor() != null && !p.wValor().isBlank();

        List<VariableDef> defs = new ArrayList<>(List.of(dx, dy));
        if (dz != null) defs.add(dz);
        if (dw != null) defs.add(dw);
        Map<String, List<Object>> crudo = leer(enc, org, defs);
        int total = crudo.get(dx.columna()).size();
        Map<String, List<Object>> conv = new HashMap<>();
        for (VariableDef d : defs) conv.put(d.columna(), convertir(d, crudo.get(d.columna())));

        // filtro W
        List<Integer> idx = new ArrayList<>();
        String wk = hayW ? TextCleaner.normKey(p.wValor()) : null;
        List<String> filtros = new ArrayList<>();
        filtros.add("Origen: " + org);
        for (int i = 0; i < total; i++) {
            if (hayW) {
                boolean ok = false;
                for (String s : MotorCruces.cats(conv.get(dw.columna()).get(i))) if (TextCleaner.normKey(s).equals(wk)) { ok = true; break; }
                if (!ok) continue;
            }
            idx.add(i);
        }
        if (hayW) filtros.add(dw.etiqueta() + " = " + p.wValor());
        List<String> adv = new ArrayList<>();
        if (idx.size() < 5) adv.add("Tras aplicar los filtros quedan solo " + idx.size() + " registro(s) (< 5): los resultados no son interpretables.");

        Var vx = aVar(dx), vy = aVar(dy);
        List<Segmento> segs = new ArrayList<>();
        segs.add(MotorCruces.analizar("Todos", filas(conv, dx, dy, idx), vx, vy));
        // W sin valor elegido = segunda capa de segmentación (4 variables)
        VariableDef capaW = dw != null && !hayW ? dw : null;
        if (dz != null && capaW == null) {
            for (String c : top(conv.get(dz.columna()), idx, MAX_SEGMENTOS_Z, adv, dz.etiqueta())) {
                segs.add(MotorCruces.analizar(dz.etiqueta() + ": " + c, filas(conv, dx, dy, sub(conv.get(dz.columna()), idx, c)), vx, vy));
            }
            filtros.add("Segmentado por " + dz.etiqueta());
        } else if (dz == null && capaW != null) {
            for (String c : top(conv.get(capaW.columna()), idx, MAX_SEGMENTOS_Z, adv, capaW.etiqueta())) {
                segs.add(MotorCruces.analizar(capaW.etiqueta() + ": " + c, filas(conv, dx, dy, sub(conv.get(capaW.columna()), idx, c)), vx, vy));
            }
            filtros.add("Segmentado por " + capaW.etiqueta());
        } else if (dz != null) {
            List<Object> zc = conv.get(dz.columna()), wc = conv.get(capaW.columna());
            List<String> zs = top(zc, idx, 4, adv, dz.etiqueta()), ws = top(wc, idx, 4, adv, capaW.etiqueta());
            List<Object[]> combos = new ArrayList<>(); // {nombre, filas, n}
            for (String a1 : zs) {
                List<Integer> s1 = sub(zc, idx, a1);
                for (String b1 : ws) {
                    List<Integer> s2 = sub(wc, s1, b1);
                    if (!s2.isEmpty()) combos.add(new Object[]{dz.etiqueta() + ": " + a1 + " · " + capaW.etiqueta() + ": " + b1, s2});
                }
            }
            combos.sort((p1, p2) -> Integer.compare(((List<?>) p2[1]).size(), ((List<?>) p1[1]).size()));
            for (Object[] cb : combos) {
                @SuppressWarnings("unchecked") List<Integer> sb = (List<Integer>) cb[1];
                segs.add(MotorCruces.analizar((String) cb[0], filas(conv, dx, dy, sb), vx, vy));
            }
            filtros.add("Segmentado por " + dz.etiqueta() + " y " + capaW.etiqueta());
        }
        String tipo = segs.get(0).tipo();
        return new Resultado(enc.nombre, org, tipo, dx.etiqueta(), dy.etiqueta(), dz == null ? null : dz.etiqueta(),
                dw == null ? null : dw.etiqueta(), filtros, total, idx.size(), adv, segs);
    }

    private static List<Object[]> filas(Map<String, List<Object>> conv, VariableDef dx, VariableDef dy, List<Integer> idx) {
        List<Object[]> f = new ArrayList<>(idx.size());
        List<Object> a = conv.get(dx.columna()), b = conv.get(dy.columna());
        for (int i : idx) f.add(new Object[]{a.get(i), b.get(i)});
        return f;
    }

    /** Categorías más frecuentes de una capa (entre los registros idx). */
    private static List<String> top(List<Object> col, List<Integer> idx, int max, List<String> adv, String etiqueta) {
        Map<String, Integer> f = new HashMap<>();
        for (int i : idx) for (String s : MotorCruces.cats(col.get(i))) f.merge(s, 1, Integer::sum);
        List<String> cats = new ArrayList<>(f.keySet());
        cats.sort(Comparator.<String>comparingInt(f::get).reversed().thenComparing(Comparator.naturalOrder()));
        if (cats.isEmpty()) adv.add("La capa «" + etiqueta + "» no tiene respuestas válidas en los registros seleccionados.");
        if (cats.size() > max) {
            adv.add("La capa «" + etiqueta + "» tiene " + cats.size() + " categorías: se muestran las " + max + " más frecuentes.");
            cats = new ArrayList<>(cats.subList(0, max));
        }
        return cats;
    }

    private static List<Integer> sub(List<Object> col, List<Integer> idx, String cat) {
        List<Integer> r = new ArrayList<>();
        for (int i : idx) if (MotorCruces.cats(col.get(i)).contains(cat)) r.add(i);
        return r;
    }
}
