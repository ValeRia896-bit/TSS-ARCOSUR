package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.Catalogo;
import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.catalog.TipoVariable;
import bo.umss.encuestas.catalog.VariableDef;
import bo.umss.encuestas.service.Estadistica.Numerico;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.*;

/** Análisis univariado en tiempo real: lee la columna desde Supabase y calcula según el tipo de variable. */
@Service
public class AnalisisService {

    public record FilaFrecuencia(String categoria, int fi, double hi, int acumulada, double hiAcumulada, Double pctCasos) {}

    public record Categorico(int validos, int nulos, int total, int totalSelecciones, boolean multiple, boolean likert,
                             List<FilaFrecuencia> tabla, List<String> moda, int frecuenciaModa, double pctModa,
                             String medianaCategoria, int categoriasRaras) {}

    public record Resultado(String encuesta, String columna, String etiqueta, TipoVariable tipo, String origen,
                            int totalRegistros, Numerico numerico, Categorico categorico, List<String> interpretacion) {}

    private static final Set<String> ORIGENES = Set.of("TODOS", "EXCEL_HISTORICO", "FORMULARIO_WEB");
    private static final double UMBRAL_RARA = 5.0;

    private final JdbcTemplate jdbc;
    private final Catalogo catalogo;

    public AnalisisService(JdbcTemplate jdbc, Catalogo catalogo) {
        this.jdbc = jdbc;
        this.catalogo = catalogo;
    }

    public List<VariableDef> variables(Encuesta enc) {
        return catalogo.analizables(enc);
    }

    public Resultado analizar(Encuesta enc, String columna, String origen) {
        VariableDef def = catalogo.porColumna(enc, columna).filter(VariableDef::analizable)
                .orElseThrow(() -> new IllegalArgumentException("Variable no analizable: " + columna));
        String org = origen == null || origen.isBlank() ? "TODOS" : origen.toUpperCase(Locale.ROOT);
        if (!ORIGENES.contains(org)) throw new IllegalArgumentException("Origen inválido: " + origen);

        // columna y tabla provienen de listas blancas (catálogo/enum): no hay inyección SQL posible
        String sql = "SELECT \"" + def.columna() + "\" FROM " + enc.tabla + (org.equals("TODOS") ? "" : " WHERE origen_dato = ?");
        List<Object> valores = org.equals("TODOS")
                ? jdbc.queryForList(sql, Object.class)
                : jdbc.queryForList(sql, Object.class, org);

        Numerico num = null;
        Categorico cat = null;
        List<String> texto;
        if (def.tipo() == TipoVariable.LIKERT || def.tipo() == TipoVariable.BOOLEANA) {
            valores = valores.stream().map(o -> etiqueta(def, o)).toList(); // código/booleano -> texto
        }
        if (def.tipo() == TipoVariable.NUMERICA) {
            List<Double> datos = new ArrayList<>();
            int nulos = 0;
            for (Object o : valores) {
                if (o instanceof Number n) datos.add(n.doubleValue());
                else nulos++;
            }
            num = Estadistica.numerico(datos, nulos);
            texto = Interpretador.numerica(def, num);
        } else {
            cat = categorica(def, valores);
            texto = Interpretador.categorica(def, cat);
        }
        return new Resultado(enc.nombre, def.columna(), def.etiqueta(), def.tipo(), org, valores.size(), num, cat, texto);
    }

    /** SMALLINT Likert -> etiqueta de la escala; boolean -> Sí/No. */
    static Object etiqueta(VariableDef def, Object o) {
        if (o == null) return null;
        if (o instanceof Boolean b) return b ? "Sí" : "No";
        if (o instanceof Number n) {
            int i = def.codigos().indexOf(n.intValue());
            return i >= 0 ? def.orden().get(i) : "Nivel " + n.intValue() + " (escala del formulario web)";
        }
        return o.toString();
    }

    // -------------------------------------------------------------- categóricas

    Categorico categorica(VariableDef def, List<Object> valores) {
        boolean multiple = def.tipo() == TipoVariable.MULTIPLE;
        boolean likert = def.tipo() == TipoVariable.LIKERT;

        // clave normalizada -> (forma original -> veces)  : agrupa "MAESTRIA" y "Maestría" como una categoría
        Map<String, Map<String, Integer>> formas = new LinkedHashMap<>();
        Map<String, Integer> casos = new HashMap<>(); // nº de encuestados que marcaron cada opción
        int nulos = 0, validos = 0, selecciones = 0;
        for (Object o : valores) {
            String s = o == null ? null : TextCleaner.collapse(o.toString());
            if (s == null) { nulos++; continue; }
            List<String> items = multiple ? TextCleaner.dividirMultiple(s) : List.of(s);
            if (items.isEmpty()) { nulos++; continue; }
            validos++;
            Set<String> yaContadas = new HashSet<>();
            for (String it : items) {
                String k = TextCleaner.normKey(it);
                if (multiple && k.startsWith("otro:")) { it = "Otro (especificado)"; k = TextCleaner.normKey(it); }
                formas.computeIfAbsent(k, x -> new HashMap<>()).merge(it, 1, Integer::sum);
                selecciones++;
                if (yaContadas.add(k)) casos.merge(k, 1, Integer::sum);
            }
        }

        // frecuencia total por clave y etiqueta visible (la forma más usada)
        List<String[]> filas = new ArrayList<>(); // {clave, etiqueta, fi}
        for (var e : formas.entrySet()) {
            int fi = e.getValue().values().stream().mapToInt(Integer::intValue).sum();
            String etiqueta = e.getValue().entrySet().stream()
                    .max(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
                    .get().getKey();
            if (likert && def.orden() != null) {
                for (String canon : def.orden()) if (TextCleaner.normKey(canon).equals(e.getKey())) etiqueta = canon;
            }
            filas.add(new String[]{e.getKey(), etiqueta, String.valueOf(fi)});
        }
        if (likert && def.orden() != null) {
            List<String> ordenKeys = def.orden().stream().map(TextCleaner::normKey).toList();
            filas.sort(Comparator.comparingInt((String[] f) -> {
                int i = ordenKeys.indexOf(f[0]);
                return i < 0 ? Integer.MAX_VALUE : i;
            }).thenComparing(f -> f[1]));
        } else {
            filas.sort(Comparator.comparingInt((String[] f) -> -Integer.parseInt(f[2])).thenComparing(f -> f[1]));
        }

        int base = selecciones; // el 100% son las selecciones totales (en opción única = respuestas válidas)
        List<FilaFrecuencia> tabla = new ArrayList<>();
        int acum = 0, raras = 0;
        for (String[] f : filas) {
            int fi = Integer.parseInt(f[2]);
            acum += fi;
            double hi = base == 0 ? 0 : Estadistica.r(fi * 100.0 / base, 2);
            if (hi < UMBRAL_RARA) raras++;
            Double pctCasos = multiple && validos > 0 ? Estadistica.r(casos.get(f[0]) * 100.0 / validos, 2) : null;
            tabla.add(new FilaFrecuencia(f[1], fi, hi, acum, base == 0 ? 0 : Estadistica.r(acum * 100.0 / base, 2), pctCasos));
        }

        int maxF = tabla.stream().mapToInt(FilaFrecuencia::fi).max().orElse(0);
        List<String> moda = new ArrayList<>();
        for (FilaFrecuencia f : tabla) if (f.fi() == maxF && maxF > 0) moda.add(f.categoria());
        double pctModa = base == 0 ? 0 : Estadistica.r(maxF * 100.0 / base, 2);

        String mediana = likert ? medianaOrdinal(tabla) : null;
        return new Categorico(validos, nulos, valores.size(), selecciones, multiple, likert, tabla, moda, maxF, pctModa,
                mediana, raras);
    }

    /** Categoría donde la frecuencia acumulada alcanza el 50 % (excluye "No sabe"). */
    private String medianaOrdinal(List<FilaFrecuencia> tabla) {
        List<FilaFrecuencia> utiles = tabla.stream()
                .filter(f -> !TextCleaner.normKey(f.categoria()).equals("no sabe")).toList();
        int total = utiles.stream().mapToInt(FilaFrecuencia::fi).sum();
        if (total == 0) return null;
        int acum = 0;
        for (FilaFrecuencia f : utiles) {
            acum += f.fi();
            if (acum * 2 >= total) return f.categoria();
        }
        return null;
    }
}
