package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.model.ContactoPrivado;
import bo.umss.encuestas.model.RespuestaBase;
import bo.umss.encuestas.repository.ContactoRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;
import java.util.List;
import java.util.Set;

/** Limpia el Excel y lo guarda en una sola transacción (todo o nada). */
@Service
public class CargaService {

    private final ExcelImportService importador;
    private final ContactoRepository contactos;

    @PersistenceContext
    private EntityManager em;

    public CargaService(ExcelImportService importador, ContactoRepository contactos) {
        this.importador = importador;
        this.contactos = contactos;
    }

    @Transactional
    public ImportReport importar(Encuesta enc, MultipartFile archivo) throws IOException {
        String nombre = archivo.getOriginalFilename() == null ? "archivo.xlsx" : archivo.getOriginalFilename();
        if (!nombre.toLowerCase().endsWith(".xlsx")) {
            throw new IllegalArgumentException("Solo se admiten archivos .xlsx");
        }
        Set<String> huellas = new HashSet<>();
        Set<String> empresas = new HashSet<>();
        cargarExistentes(enc, huellas, empresas);
        ResultadoImportacion r;
        try (InputStream in = archivo.getInputStream()) {
            r = importador.procesar(enc, in, nombre, huellas, empresas);
        }
        // 1) contactos (genera el UUID id_participante)  2) respuestas enlazadas por ese UUID
        List<ContactoPrivado> cs = contactos.saveAll(r.contactos());
        for (int i = 0; i < cs.size(); i++) {
            RespuestaBase resp = r.respuestas().get(i);
            resp.setIdParticipante(cs.get(i).getIdParticipante());
            em.persist(resp);
        }
        em.flush();
        return r.reporte();
    }

    /** Huellas (respuesta completa) y empresas de lo que ya está guardado, para no duplicar. */
    private void cargarExistentes(Encuesta enc, Set<String> huellas, Set<String> empresas) {
        Map<UUID, String> empresaPorParticipante = new HashMap<>();
        for (ContactoPrivado c : contactos.findByTipoPerfil(enc.tipoPerfil)) {
            empresaPorParticipante.put(c.getIdParticipante(), c.getNombreEmpresa());
            String k = TextCleaner.claveEmpresa(c.getNombreEmpresa());
            if (k != null) empresas.add(k);
        }
        List<? extends RespuestaBase> existentes =
                em.createQuery("select e from " + enc.entidad.getSimpleName() + " e", enc.entidad).getResultList();
        for (RespuestaBase e : existentes) {
            huellas.add(importador.huella(enc, e, empresaPorParticipante.get(e.getIdParticipante())));
        }
    }
}
