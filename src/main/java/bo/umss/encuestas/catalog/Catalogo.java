package bo.umss.encuestas.catalog;

import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Registro (lista blanca) de variables por encuesta. Evita SQL dinámico con nombres arbitrarios. */
@Component
public class Catalogo {

    private final Map<Encuesta, List<VariableDef>> porEncuesta = new EnumMap<>(Encuesta.class);

    public Catalogo() {
        porEncuesta.put(Encuesta.TITULADOS, CatalogoDatos.titulados());
        porEncuesta.put(Encuesta.EMPLEADORES, CatalogoDatos.empleadores());
    }

    public List<VariableDef> todas(Encuesta e) {
        return porEncuesta.get(e);
    }

    public List<VariableDef> analizables(Encuesta e) {
        return porEncuesta.get(e).stream().filter(VariableDef::analizable).toList();
    }

    public Optional<VariableDef> porColumna(Encuesta e, String columna) {
        return porEncuesta.get(e).stream().filter(v -> v.columna().equals(columna)).findFirst();
    }

    public Optional<VariableDef> porPropiedad(Encuesta e, String propiedad) {
        return porEncuesta.get(e).stream().filter(v -> v.propiedad().equals(propiedad)).findFirst();
    }
}
