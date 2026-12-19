package bo.umss.encuestas.web;

import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.service.CrucesService;
import bo.umss.encuestas.service.CrucesSugeridos;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@Controller
public class CrucesController {

    private final CrucesService cruces;

    public CrucesController(CrucesService cruces) {
        this.cruces = cruces;
    }

    @GetMapping("/analisis-cruces")
    public String vista(Model model) {
        model.addAttribute("activo", "cruces");
        return "analisis-cruces";
    }

    @ResponseBody
    @GetMapping("/api/cruces/variables")
    public ResponseEntity<?> variables(@RequestParam String encuesta) {
        try {
            return ResponseEntity.ok(cruces.variables(Encuesta.of(encuesta)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", e.getMessage()));
        }
    }

    @ResponseBody
    @GetMapping("/api/cruces/sugeridos")
    public Object sugeridos() {
        return CrucesSugeridos.todos();
    }

    @ResponseBody
    @GetMapping("/api/cruces/valores")
    public ResponseEntity<?> valores(@RequestParam String encuesta, @RequestParam String variable,
                                     @RequestParam(defaultValue = "TODOS") String origen) {
        try {
            return ResponseEntity.ok(cruces.valores(encuesta, origen, variable));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", e.getMessage()));
        }
    }

    @ResponseBody
    @GetMapping("/api/cruces")
    public ResponseEntity<?> cruzar(@RequestParam String encuesta, @RequestParam(defaultValue = "TODOS") String origen,
                                    @RequestParam String x, @RequestParam String y,
                                    @RequestParam(required = false) String z, @RequestParam(required = false) String w,
                                    @RequestParam(required = false) String wValor) {
        try {
            return ResponseEntity.ok(cruces.cruzar(new CrucesService.Peticion(encuesta, origen, x, y, z, w, wValor)));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", e.getMessage()));
        }
    }
}
