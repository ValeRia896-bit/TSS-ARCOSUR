package bo.umss.encuestas.publico.survey;

import java.util.List;

public record Survey(String code, String titulo, String intro, List<Section> sections) {
    public List<Field> allFields() { return sections.stream().flatMap(s -> s.fields().stream()).toList(); }
    /** Columnas de la exportación anónima, en el orden del formulario. */
    public List<Field> exportFields() { return allFields().stream().filter(f -> !f.priv()).toList(); }
}
