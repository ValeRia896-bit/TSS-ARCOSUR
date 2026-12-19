package bo.umss.encuestas.service;

import java.util.*;

/** Estadística descriptiva univariada para variables numéricas. */
public final class Estadistica {

    public record Intervalo(String etiqueta, double inferior, double superior, double marca,
                            int fi, double hi, int acumulada, double hiAcumulada) {}

    public record Boxplot(double minimo, double q1, double mediana, double q3, double maximo, List<Double> atipicos) {}

    public record Numerico(int n, int nulos, int total,
                           Double media, Double mediana, List<Double> moda, Integer frecuenciaModa,
                           Double desviacion, Double varianza, Double minimo, Double maximo, Double rango, Double cv,
                           Double q1, Double q2, Double q3, Double iqr, Double p90, Double asimetria,
                           Double limiteInferior, Double limiteSuperior, List<Double> atipicos,
                           int k, Double amplitud, List<Intervalo> intervalos, Boxplot boxplot) {}

    private Estadistica() {}

    public static double r(double x, int d) {
        double f = Math.pow(10, d);
        return Math.round(x * f) / f;
    }

    /** Percentil por interpolación lineal (equivale a PERCENTIL.INC / CUARTIL.INC de Excel). */
    public static double percentil(double[] ordenado, double p) {
        int n = ordenado.length;
        if (n == 1) return ordenado[0];
        double pos = (n - 1) * p;
        int lo = (int) Math.floor(pos), hi = (int) Math.ceil(pos);
        return ordenado[lo] + (pos - lo) * (ordenado[hi] - ordenado[lo]);
    }

    public static Numerico numerico(List<Double> datos, int nulos) {
        double[] x = datos.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        int n = x.length;
        int total = n + nulos;
        if (n == 0) {
            return new Numerico(0, nulos, total, null, null, List.of(), null, null, null, null, null, null, null,
                    null, null, null, null, null, null, null, null, List.of(), 0, null, List.of(), null);
        }
        double suma = 0;
        for (double v : x) suma += v;
        double media = suma / n;
        double ss = 0;
        for (double v : x) ss += (v - media) * (v - media);
        double var = n > 1 ? ss / (n - 1) : 0;
        double s = Math.sqrt(var);
        double min = x[0], max = x[n - 1], rango = max - min;

        double q1 = percentil(x, 0.25), q2 = percentil(x, 0.5), q3 = percentil(x, 0.75), p90 = percentil(x, 0.90);
        double iqr = q3 - q1;
        double li = q1 - 1.5 * iqr, ls = q3 + 1.5 * iqr;

        List<Double> atipicos = new ArrayList<>();
        double wMin = Double.NaN, wMax = Double.NaN;
        for (double v : x) {
            if (v < li || v > ls) atipicos.add(r(v, 4));
            else {
                if (Double.isNaN(wMin)) wMin = v;
                wMax = v;
            }
        }
        if (Double.isNaN(wMin)) { wMin = min; wMax = max; }

        // Moda (valores redondeados para evitar ruido de coma flotante)
        TreeMap<Double, Integer> cont = new TreeMap<>();
        for (double v : x) cont.merge(r(v, 4), 1, Integer::sum);
        int maxF = Collections.max(cont.values());
        List<Double> moda = new ArrayList<>();
        if (!(maxF == 1 && n > 1)) cont.forEach((val, f) -> { if (f == maxF) moda.add(val); });

        // Asimetría de Fisher-Pearson ajustada (G1)
        Double asim = null;
        if (n >= 3 && s > 0) {
            double m3 = 0;
            for (double v : x) m3 += Math.pow((v - media) / s, 3);
            asim = r(n * m3 / ((n - 1.0) * (n - 2.0)), 4);
        }
        Double cv = media != 0 ? r(s / Math.abs(media) * 100, 2) : null;

        // Intervalos por regla de Sturges
        int k = rango == 0 ? 1 : (int) Math.ceil(1 + 3.322 * Math.log10(n));
        double amp = rango == 0 ? 0 : rango / k;
        int[] fi = new int[k];
        for (double v : x) {
            int idx = rango == 0 ? 0 : Math.min(k - 1, (int) Math.floor((v - min) / amp));
            fi[idx]++;
        }
        List<Intervalo> intervalos = new ArrayList<>();
        int acum = 0;
        for (int i = 0; i < k; i++) {
            double a = min + i * amp, b = (i == k - 1) ? max : min + (i + 1) * amp;
            acum += fi[i];
            String et = rango == 0 ? "[" + fmt(a) + "]"
                    : "[" + fmt(a) + " – " + fmt(b) + (i == k - 1 ? "]" : ")");
            intervalos.add(new Intervalo(et, r(a, 4), r(b, 4), r((a + b) / 2, 4), fi[i],
                    r(fi[i] * 100.0 / n, 2), acum, r(acum * 100.0 / n, 2)));
        }

        Boxplot box = new Boxplot(r(wMin, 4), r(q1, 4), r(q2, 4), r(q3, 4), r(wMax, 4), atipicos);
        return new Numerico(n, nulos, total, r(media, 4), r(q2, 4), moda, maxF,
                r(s, 4), r(var, 4), r(min, 4), r(max, 4), r(rango, 4), cv,
                r(q1, 4), r(q2, 4), r(q3, 4), r(iqr, 4), r(p90, 4), asim,
                r(li, 4), r(ls, 4), atipicos, k, r(amp, 4), intervalos, box);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.US, "%.2f", v);
    }
}
