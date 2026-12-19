package bo.umss.encuestas.publico.service;

import bo.umss.encuestas.publico.survey.Catalog;
import bo.umss.encuestas.publico.survey.Survey;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.UUID;

@Service
public class SurveyService {
    private static final ZoneId LA_PAZ = ZoneId.of("America/La_Paz");
    private static final String ORIGEN = "FORMULARIO_WEB";

    private final JdbcTemplate jdbc;

    public SurveyService(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        DbMap.check(Catalog.TITULADOS);
        DbMap.check(Catalog.EMPLEADORES);
    }

    /** Crea la fila del participante (solo UUID, perfil y consentimiento; los datos de contacto vienen después, si los hay). */
    @Transactional
    public void registrarParticipante(UUID id, String perfil, Instant consentimiento) {
        jdbc.update("INSERT INTO datos_contacto_privados (id_participante, tipo_perfil, origen_dato, acepta_privacidad, fecha_registro) "
            + "VALUES (?, ?, ?, TRUE, ?)", id, perfil, ORIGEN, LocalDateTime.ofInstant(consentimiento, LA_PAZ));
    }

    @Transactional
    public void guardar(UUID pid, Survey survey, FormValidator.Result r) {
        String code = survey.code(), table = DbMap.table(code);

        Integer ya = jdbc.queryForObject("SELECT count(*) FROM " + table + " WHERE id_participante = ?", Integer.class, pid);
        if (ya != null && ya > 0) throw new DuplicateException("Esta encuesta ya fue registrada. ¡Gracias!");

        String correo = r.priv().get("correo");
        if (correo != null) {
            Integer dup = jdbc.queryForObject("SELECT count(*) FROM datos_contacto_privados WHERE lower(correo) = ? AND id_participante <> ?",
                Integer.class, correo.toLowerCase(Locale.ROOT), pid);
            if (dup != null && dup > 0) throw new DuplicateException("Ya existe una respuesta registrada con ese correo.");
        }

        DbMap.Insert ins = DbMap.insert(code, pid, ORIGEN, LocalDateTime.now(LA_PAZ), r.answers());
        jdbc.update(ins.sql(), ins.args().toArray());

        // Empresa repetida (solo empleadores): se marca, no se bloquea, porque varias personas pueden responder por la misma empresa.
        String empresa = r.priv().get("empresa");
        boolean repetida = false;
        if (empresa != null && code.equals("empleadores")) {
            String key = Sanitizer.companyKey(empresa);
            repetida = jdbc.queryForList("SELECT nombre_empresa FROM datos_contacto_privados WHERE nombre_empresa IS NOT NULL AND id_participante <> ?",
                String.class, pid).stream().anyMatch(e -> Sanitizer.companyKey(e).equals(key));
        }

        Object red = r.answers().get("red_contactos");
        jdbc.update("UPDATE datos_contacto_privados SET correo = COALESCE(correo, ?), telefono_whatsapp = COALESCE(telefono_whatsapp, ?), "
                + "linkedin_url = COALESCE(linkedin_url, ?), nombre_empresa = COALESCE(nombre_empresa, ?), "
                + "empresa_repetida = (empresa_repetida OR ?), acepta_red_contactos = CASE WHEN ? THEN ? ELSE acepta_red_contactos END "
                + "WHERE id_participante = ?",
            correo, r.priv().get("whatsapp"), r.priv().get("linkedin"), empresa, repetida, red != null, Catalog.SI.equals(red), pid);
    }
}
