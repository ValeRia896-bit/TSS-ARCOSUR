package bo.umss.encuestas.service;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;

/** Utilidades de limpieza de texto (sin dependencias de BD). */
public final class TextCleaner {

    private static final Pattern ESPACIOS = Pattern.compile("[\\s\\u00A0\\u200B]+");
    private static final Pattern MARCAS = Pattern.compile("\\p{M}+");
    private static final Pattern BORDES = Pattern.compile("^[\\s.\\-_*]+|[\\s.\\-_*]+$");
    private static final ObjectMapper JSON = new ObjectMapper();

    /** Valores de relleno que no aportan información (se comparan ya normalizados). */
    private static final Set<String> RELLENO = Set.of(
            "", "x", "xx", "xxx", "n/a", "na", "n.a", "n/d", "s/d", "s/n", "null", "nulo",
            "no", "nada", "ninguno", "ninguna", "no aplica", "sin dato", "sin datos",
            "sin respuesta", "prefiero no responder", "no responde", "no contesta", "ninguno/a");

    private TextCleaner() {}

    /** minúsculas, sin tildes, espacios colapsados. */
    public static String normKey(String s) {
        if (s == null) return "";
        String n = Normalizer.normalize(s, Normalizer.Form.NFD);
        n = MARCAS.matcher(n).replaceAll("");
        n = ESPACIOS.matcher(n).replaceAll(" ").trim();
        return n.toLowerCase(Locale.ROOT);
    }

    /** trim + colapsa espacios; devuelve null si queda vacío. */
    public static String collapse(String s) {
        if (s == null) return null;
        String t = ESPACIOS.matcher(s).replaceAll(" ").trim();
        return t.isEmpty() ? null : t;
    }

    /** true si el valor es un carácter/palabra de relleno ("." "-" "X" "N/a" "Prefiero no responder"...). */
    public static boolean esRelleno(String s) {
        if (s == null) return true;
        String k = BORDES.matcher(normKey(s)).replaceAll("");
        return RELLENO.contains(k);
    }

    public static String capitalizar(String s) {
        if (s == null || s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /**
     * Divide una selección múltiple. Acepta arreglo JSON (["a","b"]), separador ';' o ',' (esta última
     * ignorando las comas dentro de paréntesis). Quita vacíos, rellenos y repetidos.
     */
    public static List<String> dividirMultiple(String s) {
        String t = collapse(s);
        if (t == null) return List.of();
        List<String> partes = new ArrayList<>();
        if (t.startsWith("[") && t.endsWith("]")) {
            try {
                partes.addAll(Arrays.asList(JSON.readValue(t, String[].class)));
            } catch (Exception e) {
                partes.addAll(dividirPor(t.substring(1, t.length() - 1).replace("\"", ""), t.contains(";") ? ';' : ','));
            }
        } else {
            partes.addAll(dividirPor(t, t.contains(";") ? ';' : ','));
        }
        LinkedHashMap<String, String> unicos = new LinkedHashMap<>();
        for (String p : partes) {
            String c = collapse(p);
            if (c == null || esRelleno(c)) continue;
            unicos.putIfAbsent(normKey(c), c);
        }
        return new ArrayList<>(unicos.values());
    }

    private static List<String> dividirPor(String s, char sep) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        StringBuilder sb = new StringBuilder();
        for (char ch : s.toCharArray()) {
            if (ch == '(') depth++;
            else if (ch == ')') depth = Math.max(0, depth - 1);
            if (ch == sep && depth == 0) {
                out.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(ch);
            }
        }
        out.add(sb.toString());
        return out;
    }

    public static String unirMultiple(List<String> items) {
        return items.isEmpty() ? null : String.join("; ", items);
    }

    /** Clave para detectar empresas duplicadas: minúsculas y sin espacios sobrantes. */
    public static String claveEmpresa(String nombre) {
        String c = collapse(nombre);
        return c == null ? null : c.toLowerCase(Locale.ROOT);
    }
}
