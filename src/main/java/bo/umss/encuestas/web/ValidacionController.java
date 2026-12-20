package bo.umss.encuestas.web;

import bo.umss.encuestas.service.ValidacionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

/** Auditoría y validación estadística (Informe 3 de acreditación ARCUSUR). Solo administradores (regla general de seguridad). */
@Controller
public class ValidacionController {

    private final ValidacionService validacion;

    public ValidacionController(ValidacionService validacion) {
        this.validacion = validacion;
    }

    @GetMapping("/validacion")
    public String vista(Model model) {
        model.addAttribute("activo", "validacion");
        return "validacion";
    }

    /** excluirNoSabe=true usa solo respuestas válidas (1–3); origen = TODOS | EXCEL_HISTORICO | FORMULARIO_WEB. */
    @ResponseBody
    @GetMapping("/api/validacion")
    public ValidacionService.Informe informe(@RequestParam(defaultValue = "true") boolean excluirNoSabe, @RequestParam(defaultValue = "TODOS") String origen) {
        return validacion.informe(excluirNoSabe, origen);
    }
}
