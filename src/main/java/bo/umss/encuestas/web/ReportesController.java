package bo.umss.encuestas.web;

import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.service.ModeloSimulacion.Params;
import bo.umss.encuestas.service.ReporteService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

@Controller
public class ReportesController {
    private static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReporteService reportes;

    public ReportesController(ReporteService reportes) {
        this.reportes = reportes;
    }

    @GetMapping("/reportes")
    public String vista(Model model) {
        model.addAttribute("activo", "reportes");
        return "reportes";
    }

    /** Excel con gráficos nativos. cruceIds = números de los atajos de /analisis-cruces (1–40) separados por coma. */
    @GetMapping("/reportes/xlsx")
    public ResponseEntity<byte[]> xlsx(@RequestParam(defaultValue = "true") boolean limpieza, @RequestParam(defaultValue = "true") boolean univariado,
                                       @RequestParam(defaultValue = "true") boolean cruces, @RequestParam(defaultValue = "true") boolean proyeccion,
                                       @RequestParam(defaultValue = "true") boolean datos, @RequestParam(defaultValue = "true") boolean validacion,
                                       @RequestParam(defaultValue = "") String cruceIds) {
        List<Integer> ids = Arrays.stream(cruceIds.split(",")).map(String::trim).filter(s -> s.matches("\\d{1,3}")).map(Integer::valueOf).toList();
        byte[] body;
        try {
            body = reportes.xlsx(new ReporteService.Seleccion(limpieza, univariado, cruces, proyeccion, datos, validacion, ids, Params.porDefecto()));
        } catch (Throwable ex) {
            org.slf4j.LoggerFactory.getLogger(ReportesController.class).error("Error generando el reporte", ex);
            Throwable raiz = ex;
            while (raiz.getCause() != null && raiz.getCause() != raiz) raiz = raiz.getCause();
            String msg = "No se pudo generar el reporte.\n" + ex.getClass().getName() + ": " + ex.getMessage()
                    + "\nCausa raíz: " + raiz.getClass().getName() + ": " + raiz.getMessage();
            return ResponseEntity.status(500).contentType(new MediaType("text", "plain", StandardCharsets.UTF_8)).body(msg.getBytes(StandardCharsets.UTF_8));
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("reporte_arcusur_" + LocalDate.now() + ".xlsx").build().toString())
                .header("Cache-Control", "no-store")
                .contentType(XLSX).body(body);
    }

    /** CSV de datos limpios (UTF-8 con BOM, sin datos personales): tabla = titulados | empleadores. */
    @GetMapping("/reportes/csv")
    public ResponseEntity<byte[]> csv(@RequestParam String tabla) {
        Encuesta enc;
        try {
            enc = Encuesta.of(tabla);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("datos_" + enc.slug + "_limpios_" + LocalDate.now() + ".csv").build().toString())
                .header("Cache-Control", "no-store")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8)).body(reportes.csv(enc));
    }
}
