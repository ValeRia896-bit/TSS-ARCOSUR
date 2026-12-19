package bo.umss.encuestas.publico.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.util.HexFormat;
import java.util.Locale;
import java.util.regex.Pattern;

public final class Sanitizer {
    private Sanitizer() {}
    private static final Pattern BAD = Pattern.compile("[<>\"'`\\\\|{}\\[\\]]");

    /** Texto seguro para CSV/Excel/HTML: sin saltos de línea, comas, ';', comillas, etiquetas ni fórmulas iniciales. */
    public static String clean(String s) {
        if (s == null) return "";
        String t = Normalizer.normalize(s, Normalizer.Form.NFKC);
        t = t.replaceAll("\\p{C}", " ").replace(',', ' ').replace(';', ' ');
        t = BAD.matcher(t).replaceAll("");
        t = t.replaceAll("\\s+", " ").trim();
        t = t.replaceFirst("^[=+\\-@]+", "").trim();
        return t;
    }

    /** Clave de comparación de nombres de empresa: sin tildes, minúsculas, solo letras y números. */
    public static String companyKey(String s) {
        String t = Normalizer.normalize(clean(s), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return t.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
    }

    public static String sha256(String s) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
