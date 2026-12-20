package bo.umss.encuestas.publico.service;

import bo.umss.encuestas.publico.survey.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.regex.Pattern;

/** Validación genérica dirigida por el catálogo. Sin dependencias de Spring (se puede probar sola). */
public final class FormValidator {
    private FormValidator() {}

    public record Result(Map<String, String> errors, Map<String, Object> answers, Map<String, String> priv,
                         Map<String, List<String>> echo) {
        public boolean ok() { return errors.isEmpty(); }
    }

    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");
    private static final Pattern PHONE = Pattern.compile("^\\+?\\d{8,15}$");
    private static final Pattern LINKEDIN = Pattern.compile("^(?:https?://)?(?:[a-z]{2,3}\\.|www\\.)?linkedin\\.com/in/([A-Za-z0-9\\-_%]{3,100})/?$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NUM = Pattern.compile("^\\d{1,4}(?:[.,]\\d{1,2})?$");
    private static final int MAX_MESES = 720; // 60 años

    public static Result validate(Survey survey, Map<String, List<String>> raw) {
        Map<String, String> errors = new LinkedHashMap<>();
        Map<String, Object> answers = new LinkedHashMap<>();
        Map<String, String> priv = new LinkedHashMap<>();
        Map<String, List<String>> eff = new HashMap<>();   // valores válidos de campos visibles (para evaluar condiciones)
        Map<String, List<String>> echo = new HashMap<>();  // lo que se vuelve a mostrar si hay errores

        raw.forEach((k, v) -> echo.put(k, v.stream().map(x -> x == null ? "" : x.strip()).filter(x -> !x.isEmpty()).limit(30).toList()));

        for (Section sec : survey.sections()) {
            if (!sec.showIf().stream().allMatch(s -> s.test(eff))) continue;
            for (Field f : sec.fields()) {
                if (!f.showIf().stream().allMatch(s -> s.test(eff))) continue;
                List<String> in = echo.getOrDefault(f.name(), List.of());
                switch (f.type()) {
                    case "radio", "select", "likert", "likert_ns" -> single(f, in, answers, eff, errors);
                    case "checkbox" -> multi(f, in, answers, eff, errors);
                    case "number_unit" -> number(f, echo, answers, errors);
                    default -> text(f, in, answers, priv, eff, errors);
                }
            }
        }
        // Validación cruzada: el desempleo no puede superar la vida profesional.
        if (survey.code().equals("titulados") && !errors.containsKey("desempleo") && !errors.containsKey("vida_profesional")) {
            Object v = answers.get("meses_vida_profesional"), d = answers.get("meses_desempleo");
            if (v instanceof Double vv && d instanceof Double dd && dd > vv)
                errors.put("desempleo", "El tiempo desempleado no puede ser mayor que su vida profesional.");
        }
        return new Result(errors, answers, priv, echo);
    }

    private static void single(Field f, List<String> in, Map<String, Object> answers, Map<String, List<String>> eff, Map<String, String> errors) {
        String v = in.isEmpty() ? "" : in.get(0);
        if (v.isEmpty()) { if (f.required()) errors.put(f.name(), "Seleccione una opción."); return; }
        boolean likert = f.type().startsWith("likert");
        boolean valid = likert ? v.matches("[1-5]") || (f.type().equals("likert_ns") && v.equals("NS"))
                               : f.options().stream().anyMatch(o -> o.value().equals(v));
        if (!valid) { errors.put(f.name(), "Opción no válida."); return; }
        eff.put(f.name(), List.of(v));
        if (likert) answers.put(f.name(), v.equals("NS") ? "" : Integer.valueOf(v));
        else answers.put(f.name(), v);
    }

    private static void multi(Field f, List<String> in, Map<String, Object> answers, Map<String, List<String>> eff, Map<String, String> errors) {
        Set<String> sel = new LinkedHashSet<>(in);
        for (String v : sel) {
            if (f.options().stream().noneMatch(o -> o.value().equals(v))) { errors.put(f.name(), "Opción no válida."); return; }
        }
        if (f.exact() > 0 && sel.size() != f.exact()) {
            errors.put(f.name(), "Seleccione exactamente " + f.exact() + " opciones (marcó " + sel.size() + ").");
            return;
        }
        if (f.required() && sel.isEmpty()) { errors.put(f.name(), "Seleccione al menos una opción."); return; }
        eff.put(f.name(), List.copyOf(sel));
        answers.put(f.name(), List.copyOf(sel));
    }

    private static void number(Field f, Map<String, List<String>> echo, Map<String, Object> answers, Map<String, String> errors) {
        String v = first(echo, f.name()).replace(',', '.');
        String unit = first(echo, f.name() + "_unidad");
        if (v.isEmpty()) { if (f.required()) errors.put(f.name(), "Ingrese un número."); return; }
        if (!NUM.matcher(first(echo, f.name())).matches()) { errors.put(f.name(), "Escriba solo un número (por ejemplo 2 o 1.5), sin texto."); return; }
        if (!unit.equals("Años") && !unit.equals("Meses")) { errors.put(f.name(), "Elija la unidad: Años o Meses."); return; }
        BigDecimal meses = new BigDecimal(v);
        if (unit.equals("Años")) meses = meses.multiply(BigDecimal.valueOf(12));
        if (meses.compareTo(BigDecimal.valueOf(MAX_MESES)) > 0) { errors.put(f.name(), "Valor fuera de rango (máximo 60 años)."); return; }
        answers.put(f.exportKey(), meses.setScale(1, RoundingMode.HALF_UP).doubleValue());
    }

    private static final java.util.regex.Pattern TIENE_LETRA_O_NUMERO = java.util.regex.Pattern.compile("[\\p{L}\\p{N}]");
    private static final String MSG_TEXTO_INVALIDO = "Ingrese un nombre válido que contenga letras o números.";

    private static void text(Field f, List<String> in, Map<String, Object> answers, Map<String, String> priv,
                             Map<String, List<String>> eff, Map<String, String> errors) {
        String raw = in.isEmpty() ? "" : in.get(0);
        String v;
        switch (f.type()) {
            case "tel" -> v = raw.replaceAll("[\\s\\-().]", "");
            default -> v = Sanitizer.clean(raw);
        }
        if (v.isEmpty()) { if (f.required()) errors.put(f.name(), "Este campo es obligatorio."); return; }
        if (v.length() > 120) { errors.put(f.name(), "Máximo 120 caracteres."); return; }
        switch (f.type()) {
            case "email" -> {
                v = v.toLowerCase(Locale.ROOT);
                if (!EMAIL.matcher(v).matches()) { errors.put(f.name(), "Ingrese un correo válido."); return; }
            }
            case "tel" -> {
                if (!PHONE.matcher(v).matches()) { errors.put(f.name(), "Solo dígitos, con código de país opcional (+591...)."); return; }
                if (v.matches("[67]\\d{7}")) v = "+591" + v;
            }
            case "url" -> {
                var m = LINKEDIN.matcher(v);
                if (!m.matches()) { errors.put(f.name(), "Use el formato linkedin.com/in/su-usuario."); return; }
                v = "https://www.linkedin.com/in/" + m.group(1);
            }
            default -> {
                // CP-07: rechaza entradas formadas solo por símbolos (p. ej. «#$%@!$#$»): debe haber al menos una letra o un número.
                if (!TIENE_LETRA_O_NUMERO.matcher(v).find()) { errors.put(f.name(), MSG_TEXTO_INVALIDO); return; }
            }
        }
        if (f.priv()) priv.put(f.name(), v); else answers.put(f.name(), v);
        eff.put(f.name(), List.of(v));
    }

    private static String first(Map<String, List<String>> m, String k) {
        List<String> l = m.getOrDefault(k, List.of());
        return l.isEmpty() ? "" : l.get(0);
    }
}
