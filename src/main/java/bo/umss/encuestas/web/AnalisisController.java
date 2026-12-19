package bo.umss.encuestas.web;

import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.catalog.VariableDef;
import bo.umss.encuestas.service.AnalisisService;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Controller
public class AnalisisController {

    private final AnalisisService analisis;

    public AnalisisController(AnalisisService analisis) {
        this.analisis = analisis;
    }

    @GetMapping("/analisis-univariado")
    public String vista(Model model) {
        model.addAttribute("activo", "analisis");
        return "analisis";
    }

    @ResponseBody
    @GetMapping("/api/analisis/variables")
    public List<VariableDef> variables(@RequestParam String encuesta) {
        return analisis.variables(Encuesta.of(encuesta));
    }

    @ResponseBody
    @GetMapping("/api/analisis")
    public ResponseEntity<?> analizar(@RequestParam String encuesta, @RequestParam String variable,
                                      @RequestParam(defaultValue = "TODOS") String origen) {
        try {
            return ResponseEntity.ok(analisis.analizar(Encuesta.of(encuesta), variable, origen));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", e.getMessage()));
        }
    }
}
