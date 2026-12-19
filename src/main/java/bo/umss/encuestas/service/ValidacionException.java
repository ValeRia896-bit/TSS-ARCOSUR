package bo.umss.encuestas.service;

import java.util.Map;

public class ValidacionException extends RuntimeException {
    private final Map<String, String> errores;

    public ValidacionException(Map<String, String> errores) {
        super("Hay campos inválidos");
        this.errores = errores;
    }

    public Map<String, String> getErrores() { return errores; }
}
