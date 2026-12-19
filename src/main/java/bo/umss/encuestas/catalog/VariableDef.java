package bo.umss.encuestas.catalog;

import java.util.List;

/**
 * Describe una variable (columna) de una encuesta.
 *
 * @param columna   nombre de columna en la BD (snake_case)
 * @param propiedad nombre de la propiedad Java en la entidad (camelCase)
 * @param orden     etiquetas de la escala Likert en orden; null si no aplica
 * @param codigos   código SMALLINT guardado en la BD para cada etiqueta de `orden` (misma posición)
 * @param maxLen    longitud máxima del VARCHAR (0 = sin límite)
 */
public record VariableDef(String columna, String propiedad, String etiqueta, TipoVariable tipo, List<String> orden,
                          List<Integer> codigos, int maxLen) {

    public boolean analizable() {
        return tipo != TipoVariable.TEXTO;
    }

    public static String aCamel(String snake) {
        String[] p = snake.split("_");
        StringBuilder sb = new StringBuilder(p[0]);
        for (int i = 1; i < p.length; i++) {
            if (!p[i].isEmpty()) sb.append(Character.toUpperCase(p[i].charAt(0))).append(p[i].substring(1));
        }
        return sb.toString();
    }
}
