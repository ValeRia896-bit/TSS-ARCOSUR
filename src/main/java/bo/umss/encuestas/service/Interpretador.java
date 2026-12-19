package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.VariableDef;
import bo.umss.encuestas.service.AnalisisService.Categorico;
import bo.umss.encuestas.service.AnalisisService.FilaFrecuencia;
import bo.umss.encuestas.service.Estadistica.Numerico;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/** Genera la interpretación en lenguaje natural a partir de los resultados calculados. */
public final class Interpretador {

    private Interpretador() {}

    private static String n(Double v) {
        if (v == null) return "—";
        return v == Math.rint(v) ? String.valueOf(v.longValue()) : String.format(Locale.US, "%.2f", v);
    }

    private static String pct(double v) {
        return String.format(Locale.US, "%.2f%%", v);
    }

    private static String pct1(double v) {
        return String.format(Locale.US, "%.1f%%", v);
    }

    // ------------------------------------------------------------------ numéricas

    public static List<String> numerica(VariableDef def, Numerico s) {
        List<String> t = new ArrayList<>();
        String nombre = def.etiqueta().toLowerCase(Locale.ROOT);
        if (s.n() == 0) {
            t.add("No hay valores numéricos válidos para «" + def.etiqueta() + "» con los filtros elegidos (" + s.nulos()
                    + " registros nulos). Verifique el origen de datos o cargue/complete la información.");
            return t;
        }
        double pNulos = s.total() == 0 ? 0 : s.nulos() * 100.0 / s.total();
        t.add("Se analizaron " + s.n() + " valores válidos de " + s.total() + " registros; hay " + s.nulos()
                + " nulos (" + pct1(pNulos) + "), que no entran en los cálculos. Los valores van de " + n(s.minimo())
                + " a " + n(s.maximo()) + " (rango R = " + n(s.rango()) + ").");

        // Tendencia central y forma
        StringBuilder c = new StringBuilder("Tendencia central: la media es x̄ = " + n(s.media()) + " y la mediana Me = "
                + n(s.mediana()) + ". ");
        double dif = s.media() - s.mediana();
        boolean casiIgual = s.desviacion() != null && s.desviacion() > 0
                ? Math.abs(dif) < 0.05 * s.desviacion() : Math.abs(dif) < 1e-9;
        if (casiIgual) {
            c.append("Como x̄ ≈ Me, la distribución es aproximadamente simétrica.");
        } else if (dif > 0) {
            c.append("Como x̄ > Me, existe asimetría a la derecha: unos pocos valores altos elevan el promedio por encima del valor central.");
        } else {
            c.append("Como x̄ < Me, existe asimetría a la izquierda: unos pocos valores bajos arrastran el promedio por debajo del valor central.");
        }
        if (s.asimetria() != null) {
            double a = Math.abs(s.asimetria());
            c.append(" El coeficiente de asimetría (").append(n(s.asimetria())).append(") indica un sesgo ")
                    .append(a < 0.5 ? "leve" : a < 1 ? "moderado" : "fuerte").append(".");
        }
        if (s.moda().isEmpty()) {
            c.append(" No hay moda: ningún valor se repite.");
        } else {
            c.append(" La moda es Mo = ").append(s.moda().stream().map(Interpretador::n).collect(Collectors.joining(", ")))
                    .append(" (se repite ").append(s.frecuenciaModa()).append(" veces).");
        }
        t.add(c.toString());

        // Dispersión
        if (s.n() > 1 && s.desviacion() != null) {
            StringBuilder d = new StringBuilder("Dispersión: desviación estándar s = " + n(s.desviacion()) + " y varianza s² = "
                    + n(s.varianza()) + ". ");
            if (s.cv() == null) {
                d.append("El coeficiente de variación no se puede calcular porque la media es 0.");
            } else if (s.cv() > 30) {
                d.append("El coeficiente de variación CV = ").append(pct1(s.cv()))
                        .append(" supera el 30 %: hay dispersión/variabilidad alta, los datos son heterogéneos y la media es poco representativa.");
            } else if (s.cv() > 15) {
                d.append("El coeficiente de variación CV = ").append(pct1(s.cv())).append(" indica variabilidad moderada.");
            } else {
                d.append("El coeficiente de variación CV = ").append(pct1(s.cv()))
                        .append(" es bajo (≤ 15 %): los datos son homogéneos y la media es representativa.");
            }
            t.add(d.toString());
        }

        // Posición
        t.add("Posición: Q₁ = " + n(s.q1()) + ", Q₂ = " + n(s.q2()) + ", Q₃ = " + n(s.q3()) + " (IQR = " + n(s.iqr())
                + "). El 50 % central de los casos está entre " + n(s.q1()) + " y " + n(s.q3()) + " " + unidad(nombre)
                + ". El percentil 90 es P₉₀ = " + n(s.p90()) + ": el 90 % de los casos tiene un valor menor o igual.");

        // Atípicos
        if (s.atipicos().isEmpty()) {
            t.add("Valores atípicos: según la regla de Tukey (límites " + n(s.limiteInferior()) + " y " + n(s.limiteSuperior())
                    + ") no se detectan outliers.");
        } else {
            String lista = s.atipicos().stream().limit(10).map(Interpretador::n).collect(Collectors.joining(", "));
            t.add("Valores atípicos: la regla de Tukey (límites " + n(s.limiteInferior()) + " y " + n(s.limiteSuperior())
                    + ") detecta " + s.atipicos().size() + " outlier(s): " + lista
                    + (s.atipicos().size() > 10 ? ", …" : "") + ". Conviene verificar si son errores de digitación o casos reales.");
        }
        return t;
    }

    private static String unidad(String nombreMinuscula) {
        if (nombreMinuscula.contains("meses")) return "meses";
        if (nombreMinuscula.contains("años")) return "años";
        return "(unidades de la variable)";
    }

    // ------------------------------------------------------------------ categóricas

    public static List<String> categorica(VariableDef def, Categorico c) {
        List<String> t = new ArrayList<>();
        if (c.validos() == 0) {
            t.add("No hay respuestas válidas para «" + def.etiqueta() + "» con los filtros elegidos (" + c.nulos()
                    + " nulos de " + c.total() + " registros).");
            return t;
        }
        double pNulos = c.total() == 0 ? 0 : c.nulos() * 100.0 / c.total();
        StringBuilder a = new StringBuilder("Se registraron " + c.validos() + " respuestas válidas de " + c.total()
                + " registros; hay " + c.nulos() + " nulos (" + pct1(pNulos) + ").");
        if (c.multiple()) {
            a.append(" Al ser de selección múltiple, esas respuestas suman ").append(c.totalSelecciones())
                    .append(" opciones marcadas (cada opción se contó por separado), por lo que los porcentajes relativos se calculan sobre ese total.");
        }
        t.add(a.toString());

        List<FilaFrecuencia> tabla = c.tabla();
        FilaFrecuencia top = tabla.stream().max(java.util.Comparator.comparingInt(FilaFrecuencia::fi)).orElse(tabla.get(0));
        if (c.moda().size() == 1) {
            t.add("Categoría dominante (moda): «" + top.categoria() + "», con " + top.fi() + " menciones, es decir "
                    + pct(top.hi()) + (c.multiple() ? " de las opciones marcadas" : " de las respuestas válidas")
                    + (top.pctCasos() != null ? " (la eligió el " + pct(top.pctCasos()) + " de los encuestados)" : "") + ".");
        } else {
            t.add("Hay " + c.moda().size() + " categorías empatadas como moda («" + String.join("», «", c.moda()) + "»), cada una con "
                    + c.frecuenciaModa() + " menciones (" + pct(c.pctModa()) + ").");
        }

        if (tabla.size() > 3) {
            var top3 = tabla.stream().sorted((x, y) -> Integer.compare(y.fi(), x.fi())).limit(3).toList();
            double suma = top3.stream().mapToDouble(FilaFrecuencia::hi).sum();
            t.add("Las tres categorías más frecuentes («" + top3.stream().map(FilaFrecuencia::categoria).collect(Collectors.joining("», «"))
                    + "») concentran el " + pct(suma) + " de las respuestas; las otras " + (tabla.size() - 3) + " se reparten el resto.");
        } else if (tabla.size() > 1) {
            t.add("La variable tiene solo " + tabla.size() + " categorías; la distribución completa está en la tabla de frecuencias.");
        } else {
            t.add("Todas las respuestas válidas caen en una sola categoría: no hay variabilidad en esta variable.");
        }

        if (c.likert() && c.medianaCategoria() != null) {
            t.add("Por ser una escala ordinal, la categoría mediana es «" + c.medianaCategoria()
                    + "»: a partir de ella se acumula el 50 % de las respuestas (se excluye «No sabe» de este cálculo).");
        }
        if (c.categoriasRaras() > 0 && tabla.size() > 3) {
            t.add("Valores poco frecuentes: " + c.categoriasRaras() + " categoría(s) tienen menos del 5 % de las respuestas "
                    + "y pueden considerarse atípicas o candidatas a agruparse como «Otros».");
        }
        return t;
    }
}
