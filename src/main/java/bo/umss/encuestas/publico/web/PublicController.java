package bo.umss.encuestas.publico.web;

import bo.umss.encuestas.publico.service.*;
import bo.umss.encuestas.publico.survey.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.*;

@Controller
public class PublicController {
    private static final SecureRandom RNG = new SecureRandom();
    private static final List<String> ORDEN = List.of("titulados", "empleadores");

    private final SurveyService service;
    private final RateLimiter limiter;
    private final int minSeconds;

    public PublicController(SurveyService service, RateLimiter limiter, @Value("${app.min-seconds:20}") int minSeconds) {
        this.service = service; this.limiter = limiter; this.minSeconds = minSeconds;
    }

    // ---------- 1) Aviso de privacidad + consentimiento
    @GetMapping("/")
    public String inicio(HttpSession session, Model model) {
        int a = 2 + RNG.nextInt(8), b = 2 + RNG.nextInt(8);
        session.setAttribute("captcha", a + b);
        model.addAttribute("pregunta", a + " + " + b);
        return "inicio";
    }

    @PostMapping("/inicio")
    public String aceptar(@RequestParam(required = false) String acepto, @RequestParam(defaultValue = "") String captcha,
                          @RequestParam(name = "sitio_web", defaultValue = "") String honeypot,
                          HttpSession session, HttpServletRequest req, Model model) {
        if (!honeypot.isBlank()) return "redirect:/";                    // bot: se ignora en silencio
        Object esperado = session.getAttribute("captcha");
        String error = null;
        if (acepto == null) error = "Debe aceptar el tratamiento confidencial de sus datos para continuar.";
        else if (esperado == null || !String.valueOf(esperado).equals(captcha.trim())) error = "La suma no es correcta. Inténtelo de nuevo.";
        else if (!limiter.allow("consent:" + req.getRemoteAddr())) error = "Demasiados intentos desde su conexión. Intente más tarde.";
        if (error != null) {
            model.addAttribute("error", error);
            return inicio(session, model);
        }
        session.setAttribute("pid", UUID.randomUUID());
        session.setAttribute("consentimiento", Instant.now());
        return "redirect:/filtro";
    }

    // ---------- 2) Preguntas filtro
    @GetMapping("/filtro")
    public String filtro(HttpSession session) {
        return session.getAttribute("pid") == null ? "redirect:/" : "filtro";
    }

    @PostMapping("/filtro")
    public String filtroPost(@RequestParam(required = false) String q1, @RequestParam(required = false) String q2,
                             HttpSession session, Model model) {
        UUID pid = (UUID) session.getAttribute("pid");
        if (pid == null) return "redirect:/";
        boolean valid = (Catalog.SI.equals(q1) || Catalog.NO.equals(q1)) && (Catalog.SI.equals(q2) || Catalog.NO.equals(q2));
        if (!valid) { model.addAttribute("error", "Responda las dos preguntas."); return "filtro"; }
        boolean tit = Catalog.SI.equals(q1), emp = Catalog.SI.equals(q2);
        if (!tit && !emp) {                                              // no se guarda nada
            session.invalidate();
            return "sin-perfil";
        }
        List<String> habilitadas = new ArrayList<>();
        if (tit) habilitadas.add("titulados");
        if (emp) habilitadas.add("empleadores");
        service.registrarParticipante(pid, tit && emp ? "Ambos" : tit ? "Titulado" : "Empleador", (Instant) session.getAttribute("consentimiento"));
        session.setAttribute("habilitadas", habilitadas);
        session.setAttribute("completadas", new HashSet<String>());
        return "redirect:/encuesta/" + habilitadas.get(0);
    }

    // ---------- 3) Encuestas
    @GetMapping("/encuesta/{code}")
    public String encuesta(@PathVariable String code, HttpSession session, Model model) {
        String guard = guard(code, session);
        if (guard != null) return guard;
        session.setAttribute("t0", System.currentTimeMillis());
        return render(code, session, model, new HashMap<>(), new HashMap<>());
    }

    @PostMapping("/encuesta/{code}")
    public String enviar(@PathVariable String code, @RequestParam MultiValueMap<String, String> params,
                         HttpSession session, HttpServletRequest req, Model model) {
        String guard = guard(code, session);
        if (guard != null) return guard;
        Survey survey = Catalog.byCode(code);

        if (!params.getOrDefault("sitio_web", List.of()).stream().allMatch(String::isBlank)) return "redirect:/gracias"; // honeypot
        Long t0 = (Long) session.getAttribute("t0");
        if (t0 == null || System.currentTimeMillis() - t0 < minSeconds * 1000L)
            return render(code, session, model, new HashMap<>(params), Map.of("_form", "Envío demasiado rápido. Revise sus respuestas y vuelva a enviar."));
        if (!limiter.allow("submit:" + req.getRemoteAddr()))
            return render(code, session, model, new HashMap<>(params), Map.of("_form", "Demasiados envíos desde su conexión. Intente más tarde."));

        var result = FormValidator.validate(survey, params);
        if (!result.ok()) return render(code, session, model, result.echo(), result.errors());

        try {
            service.guardar((UUID) session.getAttribute("pid"), survey, result);
        } catch (DuplicateException e) {
            @SuppressWarnings("unchecked") Set<String> done = (Set<String>) session.getAttribute("completadas");
            if (e.getMessage().startsWith("Esta encuesta")) { done.add(code); return siguiente(session); }
            return render(code, session, model, result.echo(), Map.of("_form", e.getMessage()));
        }
        @SuppressWarnings("unchecked") Set<String> done = (Set<String>) session.getAttribute("completadas");
        done.add(code);
        return siguiente(session);
    }

    @GetMapping("/gracias")
    public String gracias() { return "gracias"; }

    // ---------- helpers
    private String guard(String code, HttpSession session) {
        if (Catalog.byCode(code) == null) return "redirect:/";
        @SuppressWarnings("unchecked") List<String> hab = (List<String>) session.getAttribute("habilitadas");
        if (hab == null || !hab.contains(code)) return "redirect:/";
        @SuppressWarnings("unchecked") Set<String> done = (Set<String>) session.getAttribute("completadas");
        if (done.contains(code)) return siguiente(session);
        return null;
    }

    private String siguiente(HttpSession session) {
        @SuppressWarnings("unchecked") List<String> hab = (List<String>) session.getAttribute("habilitadas");
        @SuppressWarnings("unchecked") Set<String> done = (Set<String>) session.getAttribute("completadas");
        for (String c : ORDEN) if (hab.contains(c) && !done.contains(c)) return "redirect:/encuesta/" + c;
        session.invalidate();
        return "redirect:/gracias";
    }

    private String render(String code, HttpSession session, Model model, Map<String, List<String>> values, Map<String, String> errors) {
        @SuppressWarnings("unchecked") List<String> hab = (List<String>) session.getAttribute("habilitadas");
        model.addAttribute("survey", Catalog.byCode(code));
        model.addAttribute("v", new Vals(values));
        model.addAttribute("errors", errors);
        model.addAttribute("ambos", hab.size() == 2);
        model.addAttribute("pasoPerfil", hab.indexOf(code) + 1);
        return "encuesta";
    }
}
