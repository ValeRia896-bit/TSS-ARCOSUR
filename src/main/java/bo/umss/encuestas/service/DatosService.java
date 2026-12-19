package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.Catalogo;
import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.catalog.TipoVariable;
import bo.umss.encuestas.catalog.VariableDef;
import bo.umss.encuestas.model.ContactoPrivado;
import bo.umss.encuestas.model.RespuestaBase;
import jakarta.persistence.EntityManager;
import jakarta.persistence.NoResultException;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.*;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/** CRUD de respuestas (Titulados / Empleadores) con paginación, búsqueda, edición validada y borrado seguro. */
@Service
public class DatosService {

    public record Columna(String propiedad, String etiqueta) {}

    public record Campo(String propiedad, String etiqueta, String tipo, List<String> orden, List<Integer> codigos) {}

    public record Pagina(List<Map<String, Object>> filas, int pagina, int tamano, long total, int totalPaginas) {}

    private final Catalogo catalogo;
    private final Validator validator;

    @PersistenceContext
    private EntityManager em;

    public DatosService(Catalogo catalogo, Validator validator) {
        this.catalogo = catalogo;
        this.validator = validator;
    }

    // ------------------------------------------------------------ metadatos

    /** Columnas visibles en la tabla del listado (las demás se ven/editan en el modal). */
    public List<Columna> columnasListado(Encuesta enc) {
        List<String> props = enc == Encuesta.TITULADOS
                ? List.of("edadRango", "genero", "situacionLaboralActual", "aniosVidaProfesional", "rubroOrganizacion")
                : List.of("nombreEmpresa", "tipoOrganizacion", "tamanoOrganizacion", "rubroPrincipal", "posibilidadContratacionFutura");
        List<Columna> out = new ArrayList<>();
        for (String p : props) {
            if (p.equals("nombreEmpresa")) out.add(new Columna(p, "Empresa / Institución"));
            else out.add(new Columna(p, catalogo.porPropiedad(enc, p).map(VariableDef::etiqueta).orElse(p)));
        }
        return out;
    }

    /** Campos que se pueden editar en el modal. */
    public List<Campo> campos(Encuesta enc) {
        List<Campo> out = new ArrayList<>();
        if (enc == Encuesta.EMPLEADORES) out.add(new Campo("nombreEmpresa", "Empresa / Institución", "TEXTO", null, null));
        for (VariableDef d : catalogo.todas(enc)) {
            out.add(new Campo(d.propiedad(), d.etiqueta(), d.tipo().name(), d.orden(), d.codigos()));
        }
        return out;
    }

    // ------------------------------------------------------------ listar

    @Transactional(readOnly = true)
    public Pagina listar(Encuesta enc, String origen, String q, int pagina, int tamano) {
        return listarTipado(enc.entidad, enc, origen, q, Math.max(0, pagina), tamano);
    }

    private <T extends RespuestaBase> Pagina listarTipado(Class<T> tipo, Encuesta enc, String origen, String q,
                                                          int pagina, int tamano) {
        CriteriaBuilder cb = em.getCriteriaBuilder();

        CriteriaQuery<Long> cc = cb.createQuery(Long.class);
        Root<T> rc = cc.from(tipo);
        cc.select(cb.count(rc)).where(predicados(cb, cc, rc, enc, origen, q));
        long total = em.createQuery(cc).getSingleResult();

        CriteriaQuery<T> cq = cb.createQuery(tipo);
        Root<T> r = cq.from(tipo);
        cq.select(r).where(predicados(cb, cq, r, enc, origen, q)).orderBy(cb.asc(r.get("idRespuesta")));
        List<T> datos = em.createQuery(cq).setFirstResult(pagina * tamano).setMaxResults(tamano).getResultList();

        Map<UUID, ContactoPrivado> contactos = new HashMap<>();
        if (enc == Encuesta.EMPLEADORES && !datos.isEmpty()) {
            List<UUID> ids = datos.stream().map(RespuestaBase::getIdParticipante).toList();
            em.createQuery("select c from ContactoPrivado c where c.idParticipante in :ids", ContactoPrivado.class)
                    .setParameter("ids", ids).getResultList().forEach(c -> contactos.put(c.getIdParticipante(), c));
        }

        List<Map<String, Object>> filas = new ArrayList<>();
        for (T e : datos) {
            Map<String, Object> fila = new LinkedHashMap<>();
            BeanWrapper bw = new BeanWrapperImpl(e);
            fila.put("id", e.getIdRespuesta());
            fila.put("origenDato", e.getOrigenDato());
            for (Columna c : columnasListado(enc)) {
                if (c.propiedad().equals("nombreEmpresa")) {
                    ContactoPrivado cp = contactos.get(e.getIdParticipante());
                    fila.put("nombreEmpresa", cp == null ? null : cp.getNombreEmpresa());
                } else {
                    fila.put(c.propiedad(), bw.getPropertyValue(c.propiedad()));
                }
            }
            filas.add(fila);
        }
        int totalPaginas = (int) Math.max(1, Math.ceil(total / (double) tamano));
        return new Pagina(filas, pagina, tamano, total, totalPaginas);
    }

    private <T extends RespuestaBase> Predicate[] predicados(CriteriaBuilder cb, AbstractQuery<?> query, Root<T> r,
                                                             Encuesta enc, String origen, String q) {
        List<Predicate> ps = new ArrayList<>();
        if (origen != null && (origen.equals("EXCEL_HISTORICO") || origen.equals("FORMULARIO_WEB"))) {
            ps.add(cb.equal(r.get("origenDato"), origen));
        }
        if (q != null && !q.isBlank()) {
            String like = "%" + q.trim().toLowerCase(Locale.ROOT) + "%";
            List<Predicate> ors = new ArrayList<>();
            for (VariableDef d : catalogo.todas(enc)) {
                if (d.tipo() == TipoVariable.CATEGORICA || d.tipo() == TipoVariable.MULTIPLE || d.tipo() == TipoVariable.TEXTO) ors.add(cb.like(cb.lower(r.get(d.propiedad())), like));
            }
            Subquery<UUID> sq = query.subquery(UUID.class);
            Root<ContactoPrivado> c = sq.from(ContactoPrivado.class);
            sq.select(c.get("idParticipante")).where(cb.like(cb.lower(c.get("nombreEmpresa")), like));
            ors.add(r.get("idParticipante").in(sq));
            ps.add(cb.or(ors.toArray(new Predicate[0])));
        }
        return ps.toArray(new Predicate[0]);
    }

    // ------------------------------------------------------------ obtener / actualizar / eliminar

    @Transactional(readOnly = true)
    public Map<String, Object> obtener(Encuesta enc, UUID id) {
        RespuestaBase e = buscar(enc, id);
        BeanWrapper bw = new BeanWrapperImpl(e);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", e.getIdRespuesta());
        out.put("origenDato", e.getOrigenDato());
        if (enc == Encuesta.EMPLEADORES) {
            ContactoPrivado c = em.find(ContactoPrivado.class, e.getIdParticipante());
            out.put("nombreEmpresa", c == null ? null : c.getNombreEmpresa());
        }
        for (VariableDef d : catalogo.todas(enc)) out.put(d.propiedad(), bw.getPropertyValue(d.propiedad()));
        return out;
    }

    @Transactional
    public void actualizar(Encuesta enc, UUID id, Map<String, Object> valores) {
        RespuestaBase e = buscar(enc, id);
        BeanWrapper bw = new BeanWrapperImpl(e);
        Map<String, String> errores = new LinkedHashMap<>();

        for (var entry : valores.entrySet()) {
            String prop = entry.getKey();
            String s = entry.getValue() == null ? null : entry.getValue().toString();
            if (enc == Encuesta.EMPLEADORES && prop.equals("nombreEmpresa")) {
                actualizarEmpresa(e, s, errores);
                continue;
            }
            Optional<VariableDef> def = catalogo.porPropiedad(enc, prop);
            if (def.isEmpty()) continue; // ignora cualquier campo que no esté en el catálogo
            TipoVariable tipo = def.get().tipo();
            if (tipo == TipoVariable.NUMERICA) {
                try {
                    bw.setPropertyValue(prop, s == null || s.isBlank() ? null : Double.valueOf(s.trim().replace(',', '.')));
                } catch (NumberFormatException ex) {
                    errores.put(prop, "Debe ser un número (use punto decimal)");
                }
            } else if (tipo == TipoVariable.LIKERT) {
                try {
                    Integer cod = s == null || s.isBlank() ? null : Integer.valueOf(s.trim());
                    if (cod != null && !def.get().codigos().contains(cod)) errores.put(prop, "Valor fuera de la escala");
                    else bw.setPropertyValue(prop, cod);
                } catch (NumberFormatException ex) {
                    errores.put(prop, "Valor fuera de la escala");
                }
            } else if (tipo == TipoVariable.BOOLEANA) {
                bw.setPropertyValue(prop, s == null || s.isBlank() ? null : Boolean.valueOf(s.trim()));
            } else {
                bw.setPropertyValue(prop, TextCleaner.collapse(s));
            }
        }
        for (ConstraintViolation<RespuestaBase> v : validator.validate(e)) {
            errores.putIfAbsent(v.getPropertyPath().toString(), v.getMessage());
        }
        if (!errores.isEmpty()) throw new ValidacionException(errores); // revierte los cambios en memoria
    }

    /** El nombre de empresa puede repetirse: distintas personas de una misma empresa pueden responder. */
    private void actualizarEmpresa(RespuestaBase e, String nuevo, Map<String, String> errores) {
        ContactoPrivado c = em.find(ContactoPrivado.class, e.getIdParticipante());
        if (c == null) return;
        String limpio = TextCleaner.collapse(nuevo);
        if (limpio != null && limpio.length() > 200) {
            errores.put("nombreEmpresa", "Máximo 200 caracteres");
            return;
        }
        c.setNombreEmpresa(limpio);
    }

    /** Borra primero la respuesta (hija) y luego el contacto (padre) para respetar la FK. */
    @Transactional
    public void eliminar(Encuesta enc, UUID id) {
        RespuestaBase e = buscar(enc, id);
        UUID participante = e.getIdParticipante();
        em.remove(e);
        em.flush();
        ContactoPrivado c = em.find(ContactoPrivado.class, participante);
        if (c != null) em.remove(c);
    }

    private RespuestaBase buscar(Encuesta enc, UUID id) {
        RespuestaBase e = em.find(enc.entidad, id);
        if (e == null) throw new NoResultException("Registro no encontrado");
        return e;
    }
}
