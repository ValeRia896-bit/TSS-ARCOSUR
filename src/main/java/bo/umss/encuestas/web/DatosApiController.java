package bo.umss.encuestas.web;

import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.service.DatosService;
import bo.umss.encuestas.service.LimpiezaRapidaService;
import bo.umss.encuestas.service.ValidacionException;
import jakarta.persistence.NoResultException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** API JSON usada por el modal de edición y los botones de eliminar / limpieza rápida. */
@RestController
@RequestMapping("/api/datos/{tab}")
public class DatosApiController {

    private final DatosService datos;
    private final LimpiezaRapidaService limpieza;

    public DatosApiController(DatosService datos, LimpiezaRapidaService limpieza) {
        this.datos = datos;
        this.limpieza = limpieza;
    }

    @GetMapping("/meta")
    public List<DatosService.Campo> meta(@PathVariable String tab) {
        return datos.campos(Encuesta.of(tab));
    }

    @GetMapping("/{id}")
    public Map<String, Object> obtener(@PathVariable String tab, @PathVariable UUID id) {
        return datos.obtener(Encuesta.of(tab), id);
    }

    @PutMapping("/{id}")
    public Map<String, Object> actualizar(@PathVariable String tab, @PathVariable UUID id,
                                          @RequestBody Map<String, Object> valores) {
        datos.actualizar(Encuesta.of(tab), id, valores);
        return Map.of("ok", true);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> eliminar(@PathVariable String tab, @PathVariable UUID id) {
        datos.eliminar(Encuesta.of(tab), id);
        return Map.of("ok", true);
    }

    @PostMapping("/limpieza-rapida")
    public LimpiezaRapidaService.Resumen limpiezaRapida(@PathVariable String tab) {
        return limpieza.limpiar(Encuesta.of(tab));
    }

    @ExceptionHandler(ValidacionException.class)
    public ResponseEntity<Map<String, Object>> invalido(ValidacionException e) {
        return ResponseEntity.badRequest().body(Map.of("ok", false, "errores", e.getErrores()));
    }

    @ExceptionHandler(NoResultException.class)
    public ResponseEntity<Map<String, Object>> noEncontrado(NoResultException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("ok", false, "mensaje", e.getMessage()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> malaPeticion(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("ok", false, "mensaje", e.getMessage()));
    }
}
