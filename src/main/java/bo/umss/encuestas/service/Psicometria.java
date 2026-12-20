package bo.umss.encuestas.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Psicometría básica sin Spring ni BD: alfa de Cronbach, correlación ítem-total corregida y alfa sin el ítem.
 * Trabaja sobre una matriz de casos completos (filas = encuestados, columnas = ítems).
 */
public final class Psicometria {

    public record Alfa(int n, int k, double sumaVarianzas, double varianzaTotal, Double alfa) {}

    private Psicometria() {}

    public static double media(double[] x) {
        double s = 0;
        for (double v : x) s += v;
        return x.length == 0 ? Double.NaN : s / x.length;
    }

    /** Varianza muestral (n − 1). */
    public static double varianza(double[] x) {
        if (x.length < 2) return Double.NaN;
        double m = media(x), ss = 0;
        for (double v : x) ss += (v - m) * (v - m);
        return ss / (x.length - 1);
    }

    public static double[] columna(double[][] m, int j) {
        double[] c = new double[m.length];
        for (int i = 0; i < m.length; i++) c[i] = m[i][j];
        return c;
    }

    /** α = k/(k−1) · (1 − Σ sᵢ² / s²_T). Devuelve alfa = null si no es calculable (n < 3, k < 2 o varianza total = 0). */
    public static Alfa alfa(double[][] m) {
        int n = m.length, k = n == 0 ? 0 : m[0].length;
        if (n < 3 || k < 2) return new Alfa(n, k, Double.NaN, Double.NaN, null);
        double suma = 0;
        double[] tot = new double[n];
        for (int j = 0; j < k; j++) {
            suma += varianza(columna(m, j));
            for (int i = 0; i < n; i++) tot[i] += m[i][j];
        }
        double vt = varianza(tot);
        if (!(vt > 0)) return new Alfa(n, k, suma, vt, null);
        return new Alfa(n, k, suma, vt, (k / (k - 1.0)) * (1 - suma / vt));
    }

    /** Matriz sin la columna j. */
    public static double[][] sinColumna(double[][] m, int j) {
        int n = m.length, k = n == 0 ? 0 : m[0].length;
        double[][] r = new double[n][k - 1];
        for (int i = 0; i < n; i++) {
            int c = 0;
            for (int q = 0; q < k; q++) if (q != j) r[i][c++] = m[i][q];
        }
        return r;
    }

    /** Correlación de Pearson; null si alguna varianza es 0 o n < 3. */
    public static Double pearson(double[] x, double[] y) {
        int n = x.length;
        if (n < 3) return null;
        double mx = media(x), my = media(y), sxy = 0, sxx = 0, syy = 0;
        for (int i = 0; i < n; i++) {
            sxy += (x[i] - mx) * (y[i] - my);
            sxx += (x[i] - mx) * (x[i] - mx);
            syy += (y[i] - my) * (y[i] - my);
        }
        if (sxx <= 0 || syy <= 0) return null;
        return sxy / Math.sqrt(sxx * syy);
    }

    /** Correlación ítem-total corregida: el ítem j contra la suma de los demás ítems. */
    public static Double itemTotalCorregida(double[][] m, int j) {
        int n = m.length, k = n == 0 ? 0 : m[0].length;
        if (n < 3 || k < 2) return null;
        double[] resto = new double[n];
        for (int i = 0; i < n; i++) for (int q = 0; q < k; q++) if (q != j) resto[i] += m[i][q];
        return pearson(columna(m, j), resto);
    }

    /** Asimetría de Fisher-Pearson ajustada (G1). */
    public static Double asimetria(double[] x) {
        int n = x.length;
        if (n < 3) return null;
        double m = media(x), s = Math.sqrt(varianza(x));
        if (!(s > 0)) return null;
        double m3 = 0;
        for (double v : x) m3 += Math.pow((v - m) / s, 3);
        return n * m3 / ((n - 1.0) * (n - 2.0));
    }

    /** Curtosis en exceso (G2, la que reporta Excel con CURTOSIS()). */
    public static Double curtosisExceso(double[] x) {
        int n = x.length;
        if (n < 4) return null;
        double m = media(x), s = Math.sqrt(varianza(x));
        if (!(s > 0)) return null;
        double m4 = 0;
        for (double v : x) m4 += Math.pow((v - m) / s, 4);
        return n * (n + 1.0) / ((n - 1.0) * (n - 2.0) * (n - 3.0)) * m4 - 3.0 * (n - 1.0) * (n - 1.0) / ((n - 2.0) * (n - 3.0));
    }

    public static String interpretar(Double alfa) {
        if (alfa == null) return "No calculable";
        if (alfa >= 0.90) return "Excelente";
        if (alfa >= 0.80) return "Buena";
        if (alfa >= 0.70) return "Aceptable";
        if (alfa >= 0.60) return "Cuestionable";
        return "Deficiente";
    }

    /** Casos completos: filas de m sin ningún NaN en las columnas indicadas. */
    public static double[][] casosCompletos(Double[][] datos, List<Integer> cols) {
        List<double[]> filas = new ArrayList<>();
        for (Double[] f : datos) {
            double[] r = new double[cols.size()];
            boolean ok = true;
            for (int c = 0; c < cols.size(); c++) {
                Double v = f[cols.get(c)];
                if (v == null) { ok = false; break; }
                r[c] = v;
            }
            if (ok) filas.add(r);
        }
        return filas.toArray(new double[0][]);
    }
}
