package bo.umss.encuestas.publico.survey;

import java.util.List;
import java.util.stream.Collectors;

public record Section(String id, String title, String intro, List<Show> showIf, List<Field> fields) {
    public String showAttr() { return showIf.stream().map(Show::encode).collect(Collectors.joining(";")); }
}
