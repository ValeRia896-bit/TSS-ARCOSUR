package bo.umss.encuestas.service;

/** Funciones de distribución (sin librerías externas): p-valores de chi², t, F y normal. */
public final class Distribuciones {

    private static final double EPS = 3e-14;
    private static final int MAX_IT = 500;
    private static final double FPMIN = 1e-300;

    private Distribuciones() {}

    private static double lgamma(double x) {
        double[] c = {76.18009172947146, -86.50532032941677, 24.01409824083091, -1.231739572450155,
                0.1208650973866179e-2, -0.5395239384953e-5};
        double y = x, tmp = x + 5.5;
        tmp -= (x + 0.5) * Math.log(tmp);
        double ser = 1.000000000190015;
        for (double cj : c) ser += cj / ++y;
        return -tmp + Math.log(2.5066282746310005 * ser / x);
    }

    /** Gamma incompleta regularizada superior Q(a, x). */
    static double gammq(double a, double x) {
        if (x < 0 || a <= 0) return Double.NaN;
        if (x == 0) return 1.0;
        if (x < a + 1) {
            double ap = a, sum = 1.0 / a, del = sum;
            for (int n = 0; n < MAX_IT; n++) {
                ap += 1;
                del *= x / ap;
                sum += del;
                if (Math.abs(del) < Math.abs(sum) * EPS) break;
            }
            return 1.0 - sum * Math.exp(-x + a * Math.log(x) - lgamma(a));
        }
        double b = x + 1 - a, c = 1.0 / FPMIN, d = 1.0 / b, h = d;
        for (int i = 1; i < MAX_IT; i++) {
            double an = -i * (i - a);
            b += 2;
            d = an * d + b; if (Math.abs(d) < FPMIN) d = FPMIN;
            c = b + an / c; if (Math.abs(c) < FPMIN) c = FPMIN;
            d = 1.0 / d;
            double del = d * c;
            h *= del;
            if (Math.abs(del - 1.0) < EPS) break;
        }
        return Math.exp(-x + a * Math.log(x) - lgamma(a)) * h;
    }

    private static double betacf(double a, double b, double x) {
        double qab = a + b, qap = a + 1, qam = a - 1, c = 1, d = 1 - qab * x / qap;
        if (Math.abs(d) < FPMIN) d = FPMIN;
        d = 1 / d;
        double h = d;
        for (int m = 1; m <= MAX_IT; m++) {
            int m2 = 2 * m;
            double aa = m * (b - m) * x / ((qam + m2) * (a + m2));
            d = 1 + aa * d; if (Math.abs(d) < FPMIN) d = FPMIN;
            c = 1 + aa / c; if (Math.abs(c) < FPMIN) c = FPMIN;
            d = 1 / d; h *= d * c;
            aa = -(a + m) * (qab + m) * x / ((a + m2) * (qap + m2));
            d = 1 + aa * d; if (Math.abs(d) < FPMIN) d = FPMIN;
            c = 1 + aa / c; if (Math.abs(c) < FPMIN) c = FPMIN;
            d = 1 / d;
            double del = d * c;
            h *= del;
            if (Math.abs(del - 1.0) < EPS) break;
        }
        return h;
    }

    /** Beta incompleta regularizada I_x(a, b). */
    static double betai(double a, double b, double x) {
        if (x < 0 || x > 1) return Double.NaN;
        if (x == 0 || x == 1) return x;
        double bt = Math.exp(lgamma(a + b) - lgamma(a) - lgamma(b) + a * Math.log(x) + b * Math.log(1 - x));
        return x < (a + 1) / (a + b + 2) ? bt * betacf(a, b, x) / a : 1 - bt * betacf(b, a, 1 - x) / b;
    }

    /** P(X >= x) para chi² con gl grados de libertad. */
    public static double pChi2(double x, double gl) {
        return x <= 0 ? 1.0 : gammq(gl / 2, x / 2);
    }

    /** p-valor bilateral de una t de Student. */
    public static double pT(double t, double gl) {
        if (Double.isNaN(t) || gl <= 0) return Double.NaN;
        return betai(gl / 2, 0.5, gl / (gl + t * t));
    }

    /** P(F >= f) para F(d1, d2). */
    public static double pF(double f, double d1, double d2) {
        if (f <= 0) return 1.0;
        return betai(d2 / 2, d1 / 2, d2 / (d2 + d1 * f));
    }

    /** p-valor bilateral de una normal estándar. */
    public static double pNormal(double z) {
        return gammq(0.5, z * z / 2);
    }
}
