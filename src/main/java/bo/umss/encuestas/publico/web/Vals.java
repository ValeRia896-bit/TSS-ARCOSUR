package bo.umss.encuestas.publico.web;

import java.util.List;
import java.util.Map;

/** Valores previos del formulario (para volver a mostrarlos si hay errores). */
public class Vals {
    private final Map<String, List<String>> m;
    public Vals(Map<String, List<String>> m) { this.m = m; }
    public boolean has(String name, String value) { return m.getOrDefault(name, List.of()).contains(value); }
    public String get(String name) { List<String> l = m.getOrDefault(name, List.of()); return l.isEmpty() ? "" : l.get(0); }
}
