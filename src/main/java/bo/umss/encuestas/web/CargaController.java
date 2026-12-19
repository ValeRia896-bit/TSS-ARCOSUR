package bo.umss.encuestas.web;

import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.service.CargaService;
import bo.umss.encuestas.service.ImportReport;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;

@Controller
public class CargaController {

    private final CargaService carga;

    public CargaController(CargaService carga) {
        this.carga = carga;
    }

    @GetMapping("/carga")
    public String formulario(Model model) {
        model.addAttribute("activo", "carga");
        return "carga";
    }

    @PostMapping("/carga/{encuesta}")
    public String subir(@PathVariable String encuesta, @RequestParam("archivo") MultipartFile archivo, Model model) {
        model.addAttribute("activo", "carga");
        try {
            Encuesta enc = Encuesta.of(encuesta);
            if (archivo.isEmpty()) throw new IllegalArgumentException("Seleccione un archivo .xlsx");
            ImportReport reporte = carga.importar(enc, archivo);
            model.addAttribute("reporte", reporte);
        } catch (IllegalArgumentException e) {
            model.addAttribute("error", e.getMessage());
        } catch (Exception e) {
            Throwable causa = e;
            while (causa.getCause() != null) causa = causa.getCause();
            model.addAttribute("error", "No se pudo importar (no se guardó nada): " + causa.getMessage());
        }
        return "carga";
    }
}
