package bo.umss.encuestas.publico.web;

import bo.umss.encuestas.publico.service.ExportService;
import bo.umss.encuestas.publico.survey.Catalog;
import org.springframework.http.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/admin")
public class AdminController {
    private static final MediaType XLSX = MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ExportService export;

    public AdminController(ExportService e) { this.export = e; }

    @GetMapping("/login")
    public String login() { return "admin/login"; }

    @GetMapping({"", "/"})
    public String panel(Model m) {
        m.addAllAttributes(export.stats());
        m.addAttribute("activo", "admin");
        return "admin/panel";
    }

    /** tabla: titulados | empleadores | anonimas (solo xlsx, dos hojas) | contacto — formato: csv | xlsx */
    @GetMapping("/export")
    public ResponseEntity<byte[]> exportar(@RequestParam String tabla, @RequestParam(defaultValue = "xlsx") String formato) {
        boolean csv = formato.equals("csv");
        byte[] body; String base;
        switch (tabla) {
            case "titulados" -> { var t = export.anonima(Catalog.TITULADOS); body = csv ? export.csv(t) : export.xlsx(List.of(t)); base = "respuestas_titulados"; }
            case "empleadores" -> { var t = export.anonima(Catalog.EMPLEADORES); body = csv ? export.csv(t) : export.xlsx(List.of(t)); base = "respuestas_empleadores"; }
            case "anonimas" -> { body = export.xlsx(List.of(export.anonima(Catalog.TITULADOS), export.anonima(Catalog.EMPLEADORES))); base = "respuestas_anonimas"; csv = false; }
            case "contacto" -> { var t = export.contacto(); body = csv ? export.csv(t) : export.xlsx(List.of(t)); base = "datos_contacto_privados"; }
            default -> { return ResponseEntity.badRequest().build(); }
        }
        String name = base + "_" + LocalDate.now() + (csv ? ".csv" : ".xlsx");
        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(name).build().toString())
            .header("Cache-Control", "no-store")
            .contentType(csv ? new MediaType("text", "csv", java.nio.charset.StandardCharsets.UTF_8) : XLSX)
            .body(body);
    }
}
