package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.TipoVariable;
import bo.umss.encuestas.service.PruebasEstadisticas.Chi2;
import bo.umss.encuestas.service.PruebasEstadisticas.Correlacion;
import bo.umss.encuestas.service.PruebasEstadisticas.Prueba;

import java.util.*;

/**
 * Motor de cruces bivariados SIN dependencias de Spring/BD: recibe filas ya convertidas
 * (cada celda es Double para numéricas o List&lt;String&gt; de etiquetas para categóricas) y elige la técnica:
 * Cat×Cat → contingencia + χ² + V de Cramér | Cat×Num → resumen por grupo + t/ANOVA (+ MW/KW) | Num×Num → Pearson/Spearman.
 */
public final class MotorCruces {

    public static final int MAX_CATEGORIAS = 10;
    public static final int MAX_GRUPOS = 12;
    public static final int MAX_PUNTOS = 1500;

    public record Var(String columna, String etiqueta, TipoVariable tipo, List<String> orden) {
        public boolean numerica() { return tipo == TipoVariable.NUMERICA; }
        public boolean multiple() { return tipo == TipoVariable.MULTIPLE; }
    }

    public record Contingencia(List<String> filas, List<String> columnas, int[][] obs, double[][] esperados,
                               int[] totFila, int[] totCol, int total, boolean multiple, Chi2 chi2) {}

    public record GrupoStats(String nombre, int n, Double media, Double mediana, Double desviacion,
                             Double minimo, Double maximo, Double q1, Double q3) {}

    public record Grupos(String catEtiqueta, String numEtiqueta, List<GrupoStats> grupos,
                         Prueba parametrica, Prueba noParametrica) {}

    public record Dispersion(String xEtiqueta, String yEtiqueta, Correlacion correlacion, List<double[]> puntos,
                             boolean recortado, double[] recta) {}

    public record Segmento(String nombre, int filas, int nEfectivo, int excluidos, String tipo,
                           Contingencia contingencia, Grupos grupos, Dispersion dispersion,
                           List<String> advertencias, List<String> interpretacion) {}

    private MotorCruces() {}

    @SuppressWarnings("unchecked")
    static List<String> cats(Object o) {
        return o instanceof List<?> l ? (List<String>) l : List.of();
    }

    static boolean presente(Object o) {
        if (o instanceof Double) return true;
        return o instanceof List<?> l && !l.isEmpty();
    }

    // ------------------------------------------------------------------ entrada

    /** Cada fila: [0] = valor de x, [1] = valor de y (otros índices se ignoran aquí). */
    public static Segmento analizar(String nombre, List<Object[]> filas, Var x, Var y) {
        List<Object[]> validas = new ArrayList<>();
        for (Object[] f : filas) if (presente(f[0]) && presente(f[1])) validas.add(f);
        int n = validas.size(), excl = filas.size() - n;

        List<String> adv = new ArrayList<>();
        if (n == 0) adv.add("No hay registros con respuesta en ambas variables: no se puede calcular el cruce.");
        else if (n < 5) adv.add("n efectivo = " + n + " (< 5): el segmento es demasiado pequeño para inferir conclusiones.");
        else if (n < 30) adv.add("n efectivo = " + n + " (< 30): muestra pequeña, interprete los resultados solo como orientativos.");
        if (x.multiple() || y.multiple()) {
            adv.add("Selección múltiple: cada mención se cuenta por separado, por lo que los porcentajes pueden sumar más de 100 % "
                    + "por respuesta múltiple y las pruebas de significancia (que suponen observaciones independientes) son solo orientativas.");
        }

        boolean xn = x.numerica(), yn = y.numerica();
        if (n == 0) return new Segmento(nombre, filas.size(), 0, excl, tipoDe(xn, yn), null, null, null, adv,
                List.of(InterpretadorCruce.resumenN(0, excl)));
        if (!xn && !yn) return catCat(nombre, filas.size(), validas, excl, x, y, adv);
        if (xn && yn) return numNum(nombre, filas.size(), validas, excl, x, y, adv);
        return catNum(nombre, filas.size(), validas, excl, x, y, adv);
    }

    static String tipoDe(boolean xn, boolean yn) {
        return xn && yn ? "NUM_NUM" : (!xn && !yn ? "CAT_CAT" : "CAT_NUM");
    }

    // ------------------------------------------------------------------ categorías

    private record Orden(List<String> categorias, Map<String, Integer> indice) {}

    /** Hasta MAX_CATEGORIAS más frecuentes (ordenadas por escala Likert si existe); el resto se agrupa en «Otras». */
    private static Orden elegir(Var v, Map<String, Integer> freq, int max) {
        List<String> porFrecuencia = new ArrayList<>(freq.keySet());
        porFrecuencia.sort(Comparator.<String>comparingInt(freq::get).reversed().thenComparing(Comparator.naturalOrder()));
        List<String> mantener = new ArrayList<>(porFrecuencia.subList(0, Math.min(max, porFrecuencia.size())));
        List<String> resto = porFrecuencia.size() > max ? porFrecuencia.subList(max, porFrecuencia.size()) : List.of();
        if (v.orden() != null) {
            List<String> claves = v.orden().stream().map(TextCleaner::normKey).toList();
            mantener.sort(Comparator.comparingInt((String s) -> {
                int i = claves.indexOf(TextCleaner.normKey(s));
                return i < 0 ? Integer.MAX_VALUE : i;
            }));
        }
        Map<String, Integer> indice = new HashMap<>();
        List<String> cats = new ArrayList<>(mantener);
        for (int i = 0; i < cats.size(); i++) indice.put(cats.get(i), i);
        if (!resto.isEmpty()) {
            cats.add("Otras (" + resto.size() + " categorías)");
            for (String r : resto) indice.put(r, cats.size() - 1);
        }
        return new Orden(cats, indice);
    }

    private static Map<String, Integer> frecuencias(List<Object[]> filas, int col) {
        Map<String, Integer> f = new HashMap<>();
        for (Object[] r : filas) for (String s : cats(r[col])) f.merge(s, 1, Integer::sum);
        return f;
    }

    // ------------------------------------------------------------------ Cat × Cat

    private static Segmento catCat(String nombre, int total, List<Object[]> v, int excl, Var x, Var y, List<String> adv) {
        Orden ox = elegir(x, frecuencias(v, 0), MAX_CATEGORIAS);
        Orden oy = elegir(y, frecuencias(v, 1), MAX_CATEGORIAS);
        if (ox.categorias.size() > MAX_CATEGORIAS || oy.categorias.size() > MAX_CATEGORIAS) {
            adv.add("Hay más de " + MAX_CATEGORIAS + " categorías en una variable: las menos frecuentes se agruparon en «Otras».");
        }
        int f = ox.categorias.size(), c = oy.categorias.size();
        int[][] obs = new int[f][c];
        for (Object[] r : v) {
            for (String a : cats(r[0])) for (String b : cats(r[1])) obs[ox.indice.get(a)][oy.indice.get(b)]++;
        }
        int[] tf = new int[f], tc = new int[c];
        int suma = 0;
        for (int i = 0; i < f; i++) for (int j = 0; j < c; j++) { tf[i] += obs[i][j]; tc[j] += obs[i][j]; suma += obs[i][j]; }
        double[][] esp = new double[f][c];
        Chi2 chi = PruebasEstadisticas.chiCuadrada(obs, esp);
        for (double[] fila : esp) for (int j = 0; j < fila.length; j++) fila[j] = Math.round(fila[j] * 100.0) / 100.0;
        if (!chi.calculable()) {
            adv.add("La prueba Chi-cuadrada requiere al menos 2 categorías en cada variable.");
        } else if (chi.pctEsperadoBajo() > 20) {
            adv.add("Advertencia: Muestra insuficiente en varias celdas; el p-valor de Chi-cuadrada podría no ser confiable "
                    + "(considere agrupar categorías). " + chi.pctEsperadoBajo() + " % de las celdas tienen frecuencia esperada < 5.");
        }
        boolean multiple = x.multiple() || y.multiple();
        Contingencia ct = new Contingencia(ox.categorias, oy.categorias, obs, esp, tf, tc, suma, multiple, chi);
        List<String> txt = InterpretadorCruce.catCat(x, y, v.size(), excl, ct);
        return new Segmento(nombre, total, v.size(), excl, "CAT_CAT", ct, null, null, adv, txt);
    }

    // ------------------------------------------------------------------ Cat × Num

    private static Segmento catNum(String nombre, int total, List<Object[]> v, int excl, Var x, Var y, List<String> adv) {
        boolean catEsX = !x.numerica();
        Var cv = catEsX ? x : y, nv = catEsX ? y : x;
        int ci = catEsX ? 0 : 1, ni = 1 - ci;

        Map<String, List<Double>> datos = new LinkedHashMap<>();
        for (Object[] r : v) for (String s : cats(r[ci])) datos.computeIfAbsent(s, k -> new ArrayList<>()).add((Double) r[ni]);

        List<String> nombres = new ArrayList<>(datos.keySet());
        nombres.sort(Comparator.<String>comparingInt(k -> datos.get(k).size()).reversed().thenComparing(Comparator.naturalOrder()));
        if (nombres.size() > MAX_GRUPOS) {
            adv.add("Se muestran solo los " + MAX_GRUPOS + " grupos con más casos (de " + nombres.size() + ").");
            nombres = new ArrayList<>(nombres.subList(0, MAX_GRUPOS));
        }
        if (cv.orden() != null) {
            List<String> claves = cv.orden().stream().map(TextCleaner::normKey).toList();
            nombres.sort(Comparator.comparingInt((String s) -> {
                int i = claves.indexOf(TextCleaner.normKey(s));
                return i < 0 ? Integer.MAX_VALUE : i;
            }));
        }

        List<GrupoStats> stats = new ArrayList<>();
        List<double[]> paraPrueba = new ArrayList<>();
        int chicos = 0, sinPrueba = 0;
        for (String g : nombres) {
            List<Double> vals = datos.get(g);
            Estadistica.Numerico s = Estadistica.numerico(vals, 0);
            stats.add(new GrupoStats(g, s.n(), s.media(), s.mediana(), s.n() > 1 ? s.desviacion() : null,
                    s.minimo(), s.maximo(), s.q1(), s.q3()));
            if (s.n() < 5) chicos++;
            if (s.n() >= 2) paraPrueba.add(vals.stream().mapToDouble(Double::doubleValue).toArray());
            else sinPrueba++;
        }
        if (chicos > 0) adv.add(chicos + " grupo(s) tienen menos de 5 casos: sus medias son poco estables.");
        if (sinPrueba > 0) adv.add(sinPrueba + " grupo(s) con un solo caso quedaron fuera de la prueba de comparación.");

        Prueba par = null, nopar = null;
        if (paraPrueba.size() == 2) {
            par = PruebasEstadisticas.tWelch(paraPrueba.get(0), paraPrueba.get(1));
            nopar = PruebasEstadisticas.mannWhitney(paraPrueba.get(0), paraPrueba.get(1));
        } else if (paraPrueba.size() >= 3) {
            par = PruebasEstadisticas.anova(paraPrueba);
            nopar = PruebasEstadisticas.kruskalWallis(paraPrueba);
        } else {
            adv.add("Se necesitan al menos 2 grupos con 2 o más casos para comparar medias.");
        }
        Grupos g = new Grupos(cv.etiqueta(), nv.etiqueta(), stats, par, nopar);
        List<String> txt = InterpretadorCruce.catNum(cv, nv, v.size(), excl, g);
        return new Segmento(nombre, total, v.size(), excl, "CAT_NUM", null, g, null, adv, txt);
    }

    // ------------------------------------------------------------------ Num × Num

    private static Segmento numNum(String nombre, int total, List<Object[]> v, int excl, Var x, Var y, List<String> adv) {
        int n = v.size();
        double[] xs = new double[n], ys = new double[n];
        for (int i = 0; i < n; i++) { xs[i] = (Double) v.get(i)[0]; ys[i] = (Double) v.get(i)[1]; }
        Correlacion c = PruebasEstadisticas.correlacion(xs, ys);
        if (n < 3) adv.add("Se necesitan al menos 3 pares de datos para calcular la correlación.");
        else if (c.pearson() == null) adv.add("Una de las variables es constante: no se puede calcular la correlación.");

        List<double[]> puntos = new ArrayList<>();
        int paso = Math.max(1, (int) Math.ceil(n / (double) MAX_PUNTOS));
        for (int i = 0; i < n; i += paso) puntos.add(new double[]{xs[i], ys[i]});
        double[] recta = null;
        if (c.pendiente() != null) {
            double mn = Arrays.stream(xs).min().orElse(0), mx = Arrays.stream(xs).max().orElse(0);
            recta = new double[]{mn, c.pendiente() * mn + c.intercepto(), mx, c.pendiente() * mx + c.intercepto()};
        }
        Dispersion d = new Dispersion(x.etiqueta(), y.etiqueta(), c, puntos, paso > 1, recta);
        List<String> txt = InterpretadorCruce.numNum(x, y, n, excl, d);
        return new Segmento(nombre, total, n, excl, "NUM_NUM", null, null, d, adv, txt);
    }
}
