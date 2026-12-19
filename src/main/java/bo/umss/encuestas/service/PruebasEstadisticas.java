package bo.umss.encuestas.service;

import java.util.*;

/** Pruebas de hipótesis y medidas de asociación para el módulo de cruces. */
public final class PruebasEstadisticas {

    public record Chi2(boolean calculable, Double chi2, Integer gl, Double p, Double cramerV, Double pctEsperadoBajo,
                       String fuerza) {}

    /** Resultado genérico de una prueba de comparación de grupos. */
    public record Prueba(String nombre, String estadistico, Double valor, Double gl1, Double gl2, Double p,
                         String efectoNombre, Double efecto) {}

    public record Correlacion(int n, Double pearson, Double pPearson, Double spearman, Double pSpearman, Double r2,
                              Double pendiente, Double intercepto) {}

    private PruebasEstadisticas() {}

    private static Double r(double v, int d) {
        if (Double.isNaN(v) || Double.isInfinite(v)) return null;
        double f = Math.pow(10, d);
        return Math.round(v * f) / f;
    }

    private static Double rp(double p) { // p-valores: más decimales
        if (Double.isNaN(p)) return null;
        return Math.round(p * 1e8) / 1e8;
    }

    // ------------------------------------------------------------ chi²

    public static String fuerzaV(double v) {
        if (v < 0.10) return "muy débil (casi nula)";
        if (v < 0.30) return "débil";
        if (v < 0.50) return "moderada";
        return "fuerte";
    }

    /** esperados se rellena con las frecuencias esperadas bajo independencia. */
    public static Chi2 chiCuadrada(int[][] obs, double[][] esperados) {
        int f = obs.length, c = f == 0 ? 0 : obs[0].length;
        double total = 0;
        double[] tf = new double[f], tc = new double[c];
        for (int i = 0; i < f; i++) for (int j = 0; j < c; j++) { tf[i] += obs[i][j]; tc[j] += obs[i][j]; total += obs[i][j]; }
        if (f < 2 || c < 2 || total == 0) return new Chi2(false, null, null, null, null, null, null);
        double chi = 0;
        int bajos = 0;
        for (int i = 0; i < f; i++) {
            for (int j = 0; j < c; j++) {
                double e = tf[i] * tc[j] / total;
                esperados[i][j] = e;
                if (e < 5) bajos++;
                if (e > 0) chi += (obs[i][j] - e) * (obs[i][j] - e) / e;
            }
        }
        int gl = (f - 1) * (c - 1);
        double v = Math.sqrt(chi / (total * Math.min(f - 1, c - 1)));
        return new Chi2(true, r(chi, 4), gl, rp(Distribuciones.pChi2(chi, gl)), r(v, 4),
                r(bajos * 100.0 / (f * c), 2), fuerzaV(v));
    }

    // ------------------------------------------------------------ utilidades

    static double media(double[] x) {
        double s = 0;
        for (double v : x) s += v;
        return s / x.length;
    }

    static double varianza(double[] x) {
        if (x.length < 2) return 0;
        double m = media(x), s = 0;
        for (double v : x) s += (v - m) * (v - m);
        return s / (x.length - 1);
    }

    /** Rangos promedio (empates) de la lista; tamTies recibe los tamaños de cada grupo de empates. */
    static double[] rangos(double[] x, List<Integer> tamTies) {
        int n = x.length;
        Integer[] idx = new Integer[n];
        for (int i = 0; i < n; i++) idx[i] = i;
        Arrays.sort(idx, Comparator.comparingDouble(i -> x[i]));
        double[] rk = new double[n];
        int i = 0;
        while (i < n) {
            int j = i;
            while (j + 1 < n && x[idx[j + 1]] == x[idx[i]]) j++;
            double avg = (i + j) / 2.0 + 1;
            for (int k = i; k <= j; k++) rk[idx[k]] = avg;
            if (tamTies != null) tamTies.add(j - i + 1);
            i = j + 1;
        }
        return rk;
    }

    // ------------------------------------------------------------ 2 grupos

    public static Prueba tWelch(double[] a, double[] b) {
        int n1 = a.length, n2 = b.length;
        double v1 = varianza(a), v2 = varianza(b);
        double se2 = v1 / n1 + v2 / n2;
        if (se2 == 0) return new Prueba("t de Student (Welch)", "t", null, null, null, null, "d de Cohen", null);
        double t = (media(a) - media(b)) / Math.sqrt(se2);
        double gl = se2 * se2 / ((v1 / n1) * (v1 / n1) / (n1 - 1) + (v2 / n2) * (v2 / n2) / (n2 - 1));
        double sp = Math.sqrt(((n1 - 1) * v1 + (n2 - 1) * v2) / (n1 + n2 - 2));
        Double d = sp > 0 ? r(Math.abs(media(a) - media(b)) / sp, 3) : null;
        return new Prueba("t de Student (Welch)", "t", r(t, 4), r(gl, 2), null, rp(Distribuciones.pT(t, gl)), "d de Cohen", d);
    }

    public static Prueba mannWhitney(double[] a, double[] b) {
        int n1 = a.length, n2 = b.length, n = n1 + n2;
        double[] todos = new double[n];
        System.arraycopy(a, 0, todos, 0, n1);
        System.arraycopy(b, 0, todos, n1, n2);
        List<Integer> ties = new ArrayList<>();
        double[] rk = rangos(todos, ties);
        double r1 = 0;
        for (int i = 0; i < n1; i++) r1 += rk[i];
        double u1 = r1 - n1 * (n1 + 1) / 2.0, u2 = (double) n1 * n2 - u1;
        double mu = n1 * n2 / 2.0;
        double sumT = 0;
        for (int t : ties) sumT += (double) t * t * t - t;
        double sigma2 = (double) n1 * n2 / 12.0 * ((n + 1) - sumT / ((double) n * (n - 1)));
        if (sigma2 <= 0) return new Prueba("U de Mann-Whitney", "U", r(Math.min(u1, u2), 2), null, null, null, "r (rango biserial)", null);
        double z = (Math.max(u1, u2) - mu - 0.5) / Math.sqrt(sigma2);
        double p = Math.min(1.0, Distribuciones.pNormal(z));
        double rb = 1 - 2 * Math.min(u1, u2) / ((double) n1 * n2);
        return new Prueba("U de Mann-Whitney", "U", r(Math.min(u1, u2), 2), null, null, rp(p), "r (rango biserial)", r(rb, 3));
    }

    // ------------------------------------------------------------ 3+ grupos

    public static Prueba anova(List<double[]> g) {
        int k = g.size(), n = 0;
        double suma = 0;
        for (double[] x : g) { n += x.length; for (double v : x) suma += v; }
        double gm = suma / n, ssb = 0, ssw = 0;
        for (double[] x : g) {
            double m = media(x);
            ssb += x.length * (m - gm) * (m - gm);
            for (double v : x) ssw += (v - m) * (v - m);
        }
        double d1 = k - 1, d2 = n - k;
        if (d2 <= 0 || ssw == 0) return new Prueba("ANOVA de un factor", "F", null, d1, d2 > 0 ? d2 : null, null, "η²", null);
        double f = (ssb / d1) / (ssw / d2);
        return new Prueba("ANOVA de un factor", "F", r(f, 4), d1, d2, rp(Distribuciones.pF(f, d1, d2)), "η²", r(ssb / (ssb + ssw), 4));
    }

    public static Prueba kruskalWallis(List<double[]> g) {
        int k = g.size(), n = 0;
        for (double[] x : g) n += x.length;
        double[] todos = new double[n];
        int pos = 0;
        for (double[] x : g) { System.arraycopy(x, 0, todos, pos, x.length); pos += x.length; }
        List<Integer> ties = new ArrayList<>();
        double[] rk = rangos(todos, ties);
        double h = 0;
        pos = 0;
        for (double[] x : g) {
            double s = 0;
            for (int i = 0; i < x.length; i++) s += rk[pos + i];
            h += s * s / x.length;
            pos += x.length;
        }
        h = 12.0 / ((double) n * (n + 1)) * h - 3.0 * (n + 1);
        double sumT = 0;
        for (int t : ties) sumT += (double) t * t * t - t;
        double corr = 1 - sumT / ((double) n * n * n - n);
        if (corr <= 0) return new Prueba("Kruskal-Wallis", "H", null, null, null, null, "ε²", null);
        h /= corr;
        double gl = k - 1;
        return new Prueba("Kruskal-Wallis", "H", r(h, 4), gl, null, rp(Distribuciones.pChi2(h, gl)), "ε²",
                r(h / ((double) (n * n - 1) / (n + 1)), 4));
    }

    // ------------------------------------------------------------ correlación

    public static Correlacion correlacion(double[] x, double[] y) {
        int n = x.length;
        if (n < 3) return new Correlacion(n, null, null, null, null, null, null, null);
        double mx = media(x), my = media(y), sxy = 0, sxx = 0, syy = 0;
        for (int i = 0; i < n; i++) {
            sxy += (x[i] - mx) * (y[i] - my);
            sxx += (x[i] - mx) * (x[i] - mx);
            syy += (y[i] - my) * (y[i] - my);
        }
        Double pe = null, pp = null, r2 = null, m = null, b = null;
        if (sxx > 0 && syy > 0) {
            double rr = sxy / Math.sqrt(sxx * syy);
            pe = r(rr, 4);
            pp = rp(pValorR(rr, n));
            r2 = r(rr * rr, 4);
        }
        if (sxx > 0) {
            double sl = sxy / sxx;
            m = r(sl, 6);
            b = r(my - sl * mx, 6);
        }
        double[] rx = rangos(x, null), ry = rangos(y, null);
        double mrx = media(rx), mry = media(ry), a = 0, bx = 0, by = 0;
        for (int i = 0; i < n; i++) {
            a += (rx[i] - mrx) * (ry[i] - mry);
            bx += (rx[i] - mrx) * (rx[i] - mrx);
            by += (ry[i] - mry) * (ry[i] - mry);
        }
        Double rho = null, prho = null;
        if (bx > 0 && by > 0) {
            double rs = a / Math.sqrt(bx * by);
            rho = r(rs, 4);
            prho = rp(pValorR(rs, n));
        }
        return new Correlacion(n, pe, pp, rho, prho, r2, m, b);
    }

    private static double pValorR(double r, int n) {
        if (Math.abs(r) >= 1) return 0.0;
        double t = r * Math.sqrt((n - 2) / (1 - r * r));
        return Distribuciones.pT(t, n - 2);
    }
}
