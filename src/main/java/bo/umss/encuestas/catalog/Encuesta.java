package bo.umss.encuestas.catalog;

import bo.umss.encuestas.model.RespuestaBase;
import bo.umss.encuestas.model.RespuestaEmpleador;
import bo.umss.encuestas.model.RespuestaTitulado;

public enum Encuesta {
    TITULADOS("titulados", "Titulados", "respuestas_titulados", "Titulado", RespuestaTitulado.class),
    EMPLEADORES("empleadores", "Empleadores", "respuestas_empleadores", "Empleador", RespuestaEmpleador.class);

    public final String slug;
    public final String nombre;
    public final String tabla;
    public final String tipoPerfil;
    public final Class<? extends RespuestaBase> entidad;

    Encuesta(String slug, String nombre, String tabla, String tipoPerfil, Class<? extends RespuestaBase> entidad) {
        this.slug = slug;
        this.nombre = nombre;
        this.tabla = tabla;
        this.tipoPerfil = tipoPerfil;
        this.entidad = entidad;
    }

    public String getSlug() { return slug; }
    public String getNombre() { return nombre; }

    public static Encuesta of(String s) {
        for (Encuesta e : values()) {
            if (e.slug.equalsIgnoreCase(s) || e.name().equalsIgnoreCase(s)) return e;
        }
        throw new IllegalArgumentException("Encuesta desconocida: " + s);
    }
}
