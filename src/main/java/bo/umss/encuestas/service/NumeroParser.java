package bo.umss.encuestas.service;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extrae un número de textos como "1 año", "6 meses", "año y medio" y lo convierte a una única unidad. */
public final class NumeroParser {

    public enum Unidad { ANIOS, MESES }

    /** @param nota null si el texto ya era un número limpio; si no, explica la conversión o el descarte. */
    public record Resultado(Double valor, String nota) {}

    private static final Pattern NUM = Pattern.compile("\\d+(?:\\.\\d+)?");
    private static final Pattern PURO = Pattern.compile("^\\d+(?:\\.\\d+)?$");
    private static final Pattern MESES = Pattern.compile("\\bmes(?:es)?\\b");
    private static final Pattern ANIOS = Pattern.compile("\\bano(?:s)?\\b");
    private static final Map<String, Double> PALABRAS = Map.ofEntries(
            Map.entry("un", 1.0), Map.entry("uno", 1.0), Map.entry("una", 1.0), Map.entry("dos", 2.0),
            Map.entry("tres", 3.0), Map.entry("cuatro", 4.0), Map.entry("cinco", 5.0), Map.entry("seis", 6.0),
            Map.entry("siete", 7.0), Map.entry("ocho", 8.0), Map.entry("nueve", 9.0), Map.entry("diez", 10.0),
            Map.entry("once", 11.0), Map.entry("doce", 12.0), Map.entry("medio", 0.5), Map.entry("media", 0.5));

    private NumeroParser() {}

    public static Resultado parsear(String raw, Unidad destino) {
        String k = TextCleaner.normKey(raw);
        if (k.isEmpty()) return new Resultado(null, null);
        k = k.replaceAll("(?<=\\d),(?=\\d)", ".");

        boolean yMedio = k.matches(".*\\by (medio|media)\\b.*");
        Double base = null;
        Matcher m = NUM.matcher(k);
        if (m.find()) {
            base = Double.valueOf(m.group());
        } else {
            for (String tok : k.split("[^a-z]+")) {
                if (yMedio && (tok.equals("medio") || tok.equals("media"))) continue;
                if (PALABRAS.containsKey(tok)) { base = PALABRAS.get(tok); break; }
            }
            if (base == null && yMedio) base = 1.0; // "año y medio"
        }
        if (base == null) return new Resultado(null, "texto sin valor numérico");
        if (yMedio) base += 0.5;

        Unidad origen = MESES.matcher(k).find() ? Unidad.MESES : (ANIOS.matcher(k).find() ? Unidad.ANIOS : destino);
        double v = base;
        if (origen != destino) v = (origen == Unidad.ANIOS) ? base * 12 : base / 12;
        v = Math.round(v * 100.0) / 100.0;

        double max = destino == Unidad.ANIOS ? 60 : 720;
        if (v < 0 || v > max) return new Resultado(null, "valor fuera de rango (" + raw.trim() + ")");

        boolean limpio = PURO.matcher(k).matches() && origen == destino;
        return new Resultado(v, limpio ? null : "convertido desde '" + raw.trim() + "'");
    }
}
