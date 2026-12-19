package bo.umss.encuestas.service;

import bo.umss.encuestas.service.MotorCruces.*;
import bo.umss.encuestas.service.PruebasEstadisticas.Chi2;
import bo.umss.encuestas.service.PruebasEstadisticas.Correlacion;
import bo.umss.encuestas.service.PruebasEstadisticas.Prueba;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** Interpretación automática en lenguaje natural de los cruces bivariados. */
public final class InterpretadorCruce {

    private InterpretadorCruce() {}

    private static String num(Double v) {
        if (v == null) return "—";
        return v == Math.rint(v) && Math.abs(v) < 1e9 ? String.valueOf(v.longValue()) : String.format(Locale.US, "%.2f", v);
    }

    private static String num3(Double v) {
        return v == null ? "—" : String.format(Locale.US, "%.3f", v);
    }

    static String p(Double p) {
        if (p == null) return "—";
        return p < 0.001 ? "p < 0.001" : "p = " + String.format(Locale.US, "%.3f", p);
    }

    public static String resumenN(int n, int excl) {
        return "n efectivo = " + n + " registros con respuesta válida en las variables cruzadas; "
                + excl + " registro(s) se excluyeron por vacíos / «no aplica».";
    }

    // ------------------------------------------------------------------ Cat × Cat

    public static List<String> catCat(Var x, Var y, int n, int excl, Contingencia c) {
        List<String> t = new ArrayList<>();
        t.add(resumenN(n, excl));
        Chi2 k = c.chi2();
        if (k == null || !k.calculable()) {
            t.add("No se pudo aplicar Chi-cuadrada porque alguna de las variables tiene una sola categoría en este segmento.");
        } else if (k.p() < 0.05) {
            t.add("Existe una relación estadísticamente significativa entre «" + x.etiqueta() + "» y «" + y.etiqueta() + "» ("
                    + p(k.p()) + "; χ² = " + num(k.chi2()) + ", gl = " + k.gl() + "). La fuerza de la asociación es "
                    + k.fuerza() + " (V de Cramér = " + num3(k.cramerV()) + ").");
        } else {
            t.add("No hay evidencia de una relación estadísticamente significativa: «" + x.etiqueta() + "» y «" + y.etiqueta()
                    + "» parecen independientes (" + p(k.p()) + " ≥ 0.05; χ² = " + num(k.chi2()) + ", gl = " + k.gl()
                    + ", V de Cramér = " + num3(k.cramerV()) + ").");
        }
        // celda dominante
        int bi = 0, bj = 0;
        for (int i = 0; i < c.obs().length; i++)
            for (int j = 0; j < c.obs()[i].length; j++) if (c.obs()[i][j] > c.obs()[bi][bj]) { bi = i; bj = j; }
        if (c.total() > 0) {
            double pct = c.obs()[bi][bj] * 100.0 / c.total();
            t.add("La combinación más frecuente es «" + c.filas().get(bi) + "» × «" + c.columnas().get(bj) + "» con "
                    + c.obs()[bi][bj] + " casos (" + String.format(Locale.US, "%.1f", pct) + " % del total de la tabla).");
        }
        if (c.multiple()) {
            t.add("Aclaración: al haber selección múltiple, un mismo encuestado aporta a varias celdas; los porcentajes pueden sumar más de 100 %.");
        }
        if (k != null && k.calculable() && k.pctEsperadoBajo() > 20) {
            t.add("Precaución: " + k.pctEsperadoBajo() + " % de las celdas tienen frecuencia esperada < 5, por lo que el p-valor puede no ser confiable.");
        }
        return t;
    }

    // ------------------------------------------------------------------ Cat × Num

    public static List<String> catNum(Var cat, Var nv, int n, int excl, Grupos g) {
        List<String> t = new ArrayList<>();
        t.add(resumenN(n, excl));
        List<GrupoStats> base = g.grupos().stream().filter(s -> s.n() >= 2).toList();
        if (base.isEmpty()) base = g.grupos();
        if (base.size() >= 2) {
            GrupoStats maxM = base.stream().max(Comparator.comparingDouble(GrupoStats::media)).get();
            GrupoStats minM = base.stream().min(Comparator.comparingDouble(GrupoStats::media)).get();
            GrupoStats maxMe = base.stream().max(Comparator.comparingDouble(GrupoStats::mediana)).get();
            GrupoStats minMe = base.stream().min(Comparator.comparingDouble(GrupoStats::mediana)).get();
            t.add("Promedio de «" + nv.etiqueta() + "» según «" + cat.etiqueta() + "»: el más alto corresponde a «" + maxM.nombre()
                    + "» (x̄ = " + num(maxM.media()) + ", n = " + maxM.n() + ") y el más bajo a «" + minM.nombre()
                    + "» (x̄ = " + num(minM.media()) + ", n = " + minM.n() + "). Por mediana, el valor más alto es «"
                    + maxMe.nombre() + "» (Me = " + num(maxMe.mediana()) + ") y el más bajo «" + minMe.nombre()
                    + "» (Me = " + num(minMe.mediana()) + ").");
        }
        Prueba a = g.parametrica(), b = g.noParametrica();
        if (a != null && a.p() != null) {
            boolean sig = a.p() < 0.05;
            String gl = a.gl2() != null ? "gl = " + num(a.gl1()) + ", " + num(a.gl2()) : "gl = " + num(a.gl1());
            t.add((sig ? "La diferencia entre grupos es estadísticamente significativa" : "No se detecta una diferencia estadísticamente significativa entre grupos")
                    + " según " + a.nombre() + " (" + a.estadistico() + " = " + num(a.valor()) + ", " + gl + ", " + p(a.p())
                    + (a.efecto() != null ? "; " + a.efectoNombre() + " = " + num3(a.efecto()) : "") + ")."
                    + (b != null && b.p() != null ? " La prueba no paramétrica (" + b.nombre() + ") " + (b.p() < 0.05 ? "también" : "no")
                    + " es significativa (" + p(b.p()) + ")." : ""));
        }
        return t;
    }

    // ------------------------------------------------------------------ Num × Num

    public static List<String> numNum(Var x, Var y, int n, int excl, Dispersion d) {
        List<String> t = new ArrayList<>();
        t.add(resumenN(n, excl));
        Correlacion c = d.correlacion();
        if (c == null || c.pearson() == null) {
            t.add("No fue posible calcular la correlación con los datos disponibles.");
            return t;
        }
        double r = c.pearson(), ar = Math.abs(r);
        String fuerza = ar < 0.10 ? "nula o insignificante" : ar < 0.30 ? "débil" : ar < 0.50 ? "moderada" : "fuerte";
        String signo = ar < 0.10 ? "sin dirección clara" : (r > 0 ? "positiva" : "negativa");
        t.add("La correlación de Pearson entre «" + x.etiqueta() + "» y «" + y.etiqueta() + "» es " + signo + " y " + fuerza
                + " (r = " + num3(r) + ", " + p(c.pPearson()) + "). " + (c.pPearson() != null && c.pPearson() < 0.05
                ? "Es estadísticamente significativa." : "No es estadísticamente significativa.")
                + " R² = " + num3(c.r2()) + ": la variable X explica aproximadamente el "
                + String.format(Locale.US, "%.1f", c.r2() * 100) + " % de la variación de Y.");
        if (c.spearman() != null) {
            t.add("Correlación de Spearman (por rangos, menos sensible a valores atípicos): ρ = " + num3(c.spearman()) + " (" + p(c.pSpearman()) + ").");
        }
        if (c.pendiente() != null) {
            t.add("Recta de tendencia: y = " + num3(c.pendiente()) + "·x " + (c.intercepto() >= 0 ? "+ " : "− ")
                    + num3(Math.abs(c.intercepto())) + ". Recuerde que correlación no implica causalidad.");
        }
        return t;
    }
}
