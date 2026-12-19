package bo.umss.encuestas.web;

import bo.umss.encuestas.service.ModeloSimulacion.Params;
import bo.umss.encuestas.service.SimulacionService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
public class SimulacionController {

    private final SimulacionService simulacion;

    public SimulacionController(SimulacionService simulacion) {
        this.simulacion = simulacion;
    }

    @GetMapping("/simulacion")
    public String vista(Model model) {
        model.addAttribute("activo", "simulacion");
        return "simulacion";
    }

    /** Todos los parámetros son opcionales; los que faltan toman el valor por defecto y todos se acotan en el servidor. */
    @ResponseBody
    @GetMapping("/api/simulacion")
    public SimulacionService.Resultado simular(@RequestParam(required = false) Double universoOrg, @RequestParam(required = false) Double ingPorOrg,
                                               @RequestParam(required = false) Double crecimientoPct, @RequestParam(required = false) Double pAlta,
                                               @RequestParam(required = false) Double pMedia, @RequestParam(required = false) Double pBaja,
                                               @RequestParam(required = false) Double variacionEscenarioPct, @RequestParam(required = false) Double deltaCrecimientoPp,
                                               @RequestParam(required = false) Double egresadosActivos, @RequestParam(required = false) Double conversionPosgrado,
                                               @RequestParam(required = false) Double nuevosTituladosAnio, @RequestParam(required = false) Integer anios) {
        Params d = Params.porDefecto();
        return simulacion.simular(new Params(
                universoOrg != null ? universoOrg : d.universoOrg(), ingPorOrg != null ? ingPorOrg : d.ingPorOrg(),
                crecimientoPct != null ? crecimientoPct : d.crecimientoPct(), pAlta != null ? pAlta : d.pAlta(),
                pMedia != null ? pMedia : d.pMedia(), pBaja != null ? pBaja : d.pBaja(),
                variacionEscenarioPct != null ? variacionEscenarioPct : d.variacionEscenarioPct(),
                deltaCrecimientoPp != null ? deltaCrecimientoPp : d.deltaCrecimientoPp(),
                egresadosActivos != null ? egresadosActivos : d.egresadosActivos(),
                conversionPosgrado != null ? conversionPosgrado : d.conversionPosgrado(),
                nuevosTituladosAnio != null ? nuevosTituladosAnio : d.nuevosTituladosAnio(), anios != null ? anios : d.anios()));
    }
}
