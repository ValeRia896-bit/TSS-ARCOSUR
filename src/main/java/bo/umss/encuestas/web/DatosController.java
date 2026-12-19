package bo.umss.encuestas.web;

import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.service.DatosService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class DatosController {

    private static final int TAMANO = 15;
    private final DatosService datos;

    public DatosController(DatosService datos) {
        this.datos = datos;
    }

    @GetMapping("/datos")
    public String listar(@RequestParam(defaultValue = "titulados") String tab,
                         @RequestParam(required = false) String origen,
                         @RequestParam(required = false) String q,
                         @RequestParam(defaultValue = "0") int page,
                         Model model) {
        Encuesta enc = Encuesta.of(tab);
        model.addAttribute("activo", "datos");
        model.addAttribute("tab", enc.slug);
        model.addAttribute("origen", origen == null ? "" : origen);
        model.addAttribute("q", q == null ? "" : q);
        model.addAttribute("columnas", datos.columnasListado(enc));
        model.addAttribute("pagina", datos.listar(enc, origen, q, page, TAMANO));
        return "datos";
    }
}
