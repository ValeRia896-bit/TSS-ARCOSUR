package bo.umss.encuestas.publico.survey;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Definición de una pregunta. type: radio | select | checkbox | likert | likert_ns | number_unit | text | email | tel | url
 * Los campos "privados" (priv) nunca van a respuestas_anonimas: se guardan cifrados en datos_contacto_privados.
 */
public record Field(String name, String label, String type, List<Opt> options, boolean required,
                    List<Show> showIf, int exact, String lo, String hi, String hint, boolean priv) {

    public static Field of(String name, String label, String type) {
        return new Field(name, label, type, List.of(), true, List.of(), 0, null, null, null, false);
    }
    public Field opts(String... values) {
        return new Field(name, label, type, Arrays.stream(values).map(v -> new Opt(v, v)).toList(), required, showIf, exact, lo, hi, hint, priv);
    }
    public Field optional() { return new Field(name, label, type, options, false, showIf, exact, lo, hi, hint, priv); }
    public Field when(Show... s) { return new Field(name, label, type, options, required, List.of(s), exact, lo, hi, hint, priv); }
    public Field exact(int n) { return new Field(name, label, type, options, required, showIf, n, lo, hi, hint, priv); }
    public Field scale(String lo, String hi) { return new Field(name, label, type, options, required, showIf, exact, lo, hi, hint, priv); }
    public Field hint(String h) { return new Field(name, label, type, options, required, showIf, exact, lo, hi, h, priv); }
    public Field asPrivate() { return new Field(name, label, type, options, required, showIf, exact, lo, hi, hint, true); }

    public String showAttr() { return showIf.stream().map(Show::encode).collect(Collectors.joining(";")); }
    public boolean numeric() { return type.equals("likert") || type.equals("likert_ns") || type.equals("number_unit"); }
    /** Nombre de la columna en la exportación. Los campos de tiempo se convierten a meses. */
    public String exportKey() { return type.equals("number_unit") ? "meses_" + name : name; }
}
