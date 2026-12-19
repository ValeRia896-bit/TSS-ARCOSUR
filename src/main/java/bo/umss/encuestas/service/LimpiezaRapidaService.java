package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.Catalogo;
import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.catalog.TipoVariable;
import bo.umss.encuestas.catalog.VariableDef;
import bo.umss.encuestas.model.ContactoPrivado;
import bo.umss.encuestas.model.RespuestaBase;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * "Limpieza rápida" sobre datos ya guardados:
 *  - quita espacios sobrantes y textos de relleno,
 *  - unifica variantes de mayúsculas/tildes ("MAESTRIA", "Maestria", "Maestría") en la forma más usada,
 *  - en selección múltiple aplica lo mismo a cada opción.
 */
@Service
public class LimpiezaRapidaService {

    public record Resumen(int registrosRevisados, int registrosModificados, int celdasModificadas) {}

    private final Catalogo catalogo;

    @PersistenceContext
    private EntityManager em;

    public LimpiezaRapidaService(Catalogo catalogo) {
        this.catalogo = catalogo;
    }

    @Transactional
    public Resumen limpiar(Encuesta enc) {
        List<? extends RespuestaBase> todos = em.createQuery("select e from " + enc.entidad.getSimpleName() + " e", enc.entidad)
                .getResultList();
        List<VariableDef> defs = catalogo.todas(enc);

        // 1) forma canónica por columna: normKey -> forma más frecuente
        Map<String, Map<String, String>> canon = new HashMap<>();
        for (VariableDef d : defs) {
            if (!textual(d) || d.tipo() == TipoVariable.TEXTO) continue;
            Map<String, Map<String, Integer>> conteo = new HashMap<>();
            for (RespuestaBase e : todos) {
                Object v = new BeanWrapperImpl(e).getPropertyValue(d.propiedad());
                for (String item : items(d, (String) v)) {
                    conteo.computeIfAbsent(TextCleaner.normKey(item), k -> new HashMap<>()).merge(item, 1, Integer::sum);
                }
            }
            Map<String, String> mapa = new HashMap<>();
            conteo.forEach((k, formas) -> mapa.put(k, elegirForma(formas)));
            canon.put(d.columna(), mapa);
        }

        // 2) aplicar
        int modificados = 0, celdas = 0;
        for (RespuestaBase e : todos) {
            BeanWrapper bw = new BeanWrapperImpl(e);
            boolean cambio = false;
            for (VariableDef d : defs) {
                if (!textual(d)) continue;
                String viejo = (String) bw.getPropertyValue(d.propiedad());
                String nuevo = limpiarValor(d, viejo, canon.get(d.columna()));
                if (!Objects.equals(viejo, nuevo)) {
                    bw.setPropertyValue(d.propiedad(), nuevo);
                    celdas++;
                    cambio = true;
                }
            }
            if (cambio) modificados++;
        }

        // 3) contactos de este tipo de perfil
        for (ContactoPrivado c : em.createQuery("select c from ContactoPrivado c where c.tipoPerfil = :t", ContactoPrivado.class)
                .setParameter("t", enc.tipoPerfil).getResultList()) {
            int antes = celdas;
            celdas += ajustar(c.getNombreEmpresa(), v -> c.setNombreEmpresa(v), false);
            celdas += ajustar(c.getCorreo(), v -> c.setCorreo(v), true);
            celdas += ajustar(c.getLinkedinUrl(), v -> c.setLinkedinUrl(v), false);
            celdas += ajustar(c.getTelefonoWhatsapp(), v -> c.setTelefonoWhatsapp(v), false);
            if (celdas > antes) modificados++;
        }
        return new Resumen(todos.size(), modificados, celdas);
    }

    /** Solo las columnas de texto se limpian (numéricas, Likert SMALLINT y booleanas no). */
    private static boolean textual(VariableDef d) {
        return d.tipo() == TipoVariable.CATEGORICA || d.tipo() == TipoVariable.MULTIPLE || d.tipo() == TipoVariable.TEXTO;
    }

    private int ajustar(String viejo, java.util.function.Consumer<String> setter, boolean minusculas) {
        if (viejo == null) return 0;
        String n = TextCleaner.collapse(viejo);
        if (n != null && TextCleaner.esRelleno(n)) n = null;
        if (n != null && minusculas) n = n.toLowerCase(Locale.ROOT);
        if (Objects.equals(viejo, n)) return 0;
        setter.accept(n);
        return 1;
    }

    private String limpiarValor(VariableDef d, String v, Map<String, String> mapa) {
        if (v == null) return null;
        if (d.tipo() == TipoVariable.TEXTO) {
            String c = TextCleaner.collapse(v);
            return (c == null || TextCleaner.esRelleno(c)) ? null : TextCleaner.capitalizar(c);
        }
        List<String> its = items(d, v);
        if (its.isEmpty()) return null;
        List<String> out = new ArrayList<>();
        for (String it : its) out.add(mapa.getOrDefault(TextCleaner.normKey(it), it));
        // evita duplicados creados por la unificación
        out = new ArrayList<>(new LinkedHashSet<>(out));
        return d.tipo() == TipoVariable.MULTIPLE ? TextCleaner.unirMultiple(out) : out.get(0);
    }

    private List<String> items(VariableDef d, String v) {
        if (v == null) return List.of();
        if (d.tipo() == TipoVariable.MULTIPLE) return TextCleaner.dividirMultiple(v);
        String c = TextCleaner.collapse(v);
        return c == null ? List.of() : List.of(c);
    }

    /** Forma más frecuente; en empate prefiere la que no está toda en mayúsculas y la de orden alfabético. */
    private String elegirForma(Map<String, Integer> formas) {
        return formas.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(e -> -e.getValue())
                        .thenComparing(e -> e.getKey().equals(e.getKey().toUpperCase(Locale.ROOT)) ? 1 : 0)
                        .thenComparing(Map.Entry::getKey))
                .map(Map.Entry::getKey).findFirst().orElseThrow();
    }
}
