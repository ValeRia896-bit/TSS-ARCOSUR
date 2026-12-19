package bo.umss.encuestas.publico.survey;

import java.util.List;
import java.util.Map;

/** Condición de visibilidad: el campo {@code field} contiene (eq) o no contiene (ne) {@code value}. */
public record Show(String field, boolean eq, String value) {
    public static Show eq(String field, String value) { return new Show(field, true, value); }
    public static Show ne(String field, String value) { return new Show(field, false, value); }

    public boolean test(Map<String, List<String>> answers) {
        boolean has = answers.getOrDefault(field, List.of()).contains(value);
        return eq == has;
    }
    public String encode() { return field + "|" + (eq ? "eq" : "ne") + "|" + value; }
}
