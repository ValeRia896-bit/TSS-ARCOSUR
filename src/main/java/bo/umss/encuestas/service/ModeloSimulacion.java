package bo.umss.encuestas.service;

import java.util.ArrayList;
import java.util.List;

/**
 * Modelo de proyección (puro, sin Spring ni BD). Toma proporciones REALES de la encuesta y las combina con
 * supuestos que el usuario controla con deslizadores. Los supuestos son editables y se muestran junto al resultado.
 */
public final class ModeloSimulacion {

    public enum Escenario {
        CONSERVADOR("Conservador", -1), BASE("Base", 0), OPTIMISTA("Optimista", 1);
        public final String nombre;
        public final int signo;
        Escenario(String nombre, int signo) { this.nombre = nombre; this.signo = signo; }
    }

    public record Params(double universoOrg, double ingPorOrg, double crecimientoPct, double pAlta, double pMedia, double pBaja,
                         double variacionEscenarioPct, double deltaCrecimientoPp, double egresadosActivos, double conversionPosgrado,
                         double nuevosTituladosAnio, int anios) {
        public static Params porDefecto() {
            return new Params(100, 1.5, 5, 0.85, 0.50, 0.10, 25, 3, 500, 0.70, 40, 5);
        }

        public Params acotar() {
            return new Params(c(universoOrg, 1, 5000), c(ingPorOrg, 0.1, 50), c(crecimientoPct, -20, 40), c(pAlta, 0, 1), c(pMedia, 0, 1), c(pBaja, 0, 1),
                    c(variacionEscenarioPct, 0, 90), c(deltaCrecimientoPp, 0, 20), c(egresadosActivos, 1, 100000), c(conversionPosgrado, 0, 1),
                    c(nuevosTituladosAnio, 0, 2000), (int) c(anios, 1, 10));
        }

        private static double c(double v, double a, double b) { return Double.isNaN(v) ? a : Math.max(a, Math.min(b, v)); }
    }

    private ModeloSimulacion() {}

    public static double factor(Params p, Escenario e) { return 1 + e.signo * p.variacionEscenarioPct() / 100.0; }

    public static double crecimiento(Params p, Escenario e) { return (p.crecimientoPct() + e.signo * p.deltaCrecimientoPp()) / 100.0; }

    /** shares = proporción real de empleadores en [alta, media, baja] (el resto = 0 de probabilidad). Devuelve ingenieros requeridos año 1..N. */
    public static List<Double> demanda(Params p, Escenario e, double shareAlta, double shareMedia, double shareBaja) {
        double f = factor(p, e), g = crecimiento(p, e);
        double pEfectiva = shareAlta * Math.min(1, p.pAlta() * f) + shareMedia * Math.min(1, p.pMedia() * f) + shareBaja * Math.min(1, p.pBaja() * f);
        List<Double> r = new ArrayList<>();
        for (int t = 1; t <= p.anios(); t++) r.add(redondear(p.universoOrg() * pEfectiva * p.ingPorOrg() * Math.pow(1 + g, t - 1)));
        return r;
    }

    /** Cohorte potencial = egresados × %interés × proporción del área × conversión (ajustada por escenario). */
    public static double cohorte(Params p, Escenario e, double pctInteres, double shareArea) {
        return redondear(p.egresadosActivos() * pctInteres * shareArea * Math.min(1, p.conversionPosgrado() * factor(p, e)));
    }

    /** Miembros de la red (año 0..N): (egresados + nuevos × t) × %acepta (ajustado por escenario, tope 100 %). */
    public static List<Double> red(Params p, Escenario e, double pctAcepta) {
        double pe = Math.min(1, pctAcepta * factor(p, e));
        List<Double> r = new ArrayList<>();
        for (int t = 0; t <= p.anios(); t++) r.add(redondear((p.egresadosActivos() + p.nuevosTituladosAnio() * t) * pe));
        return r;
    }

    public static double redondear(double v) { return Math.round(v * 10.0) / 10.0; }

    /** Índice 0–100 de un código Likert (1..max); null si el código no es una opinión (p. ej. «No sabe» = 0). */
    public static Double indiceLikert(int codigo, int max) {
        if (max < 2 || codigo < 1 || codigo > max) return null;
        return (codigo - 1) * 100.0 / (max - 1);
    }
}
