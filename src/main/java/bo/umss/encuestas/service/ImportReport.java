package bo.umss.encuestas.service;

import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/** Registro de auditoría de una carga de Excel. */
@Getter
public class ImportReport {

    public static final int MAX_INCIDENCIAS = 600;

    /** tipo: CORREGIDO | DESCARTADO | ATIPICO | OMITIDA | ADVERTENCIA */
    public record Incidencia(int fila, String columna, String original, String tipo, String detalle) {}

    private final String encuesta;
    private final String archivo;
    private int filasLeidas;
    private int filasImportadas;
    private int filasOmitidas;
    private int celdasCorregidas;
    private int celdasVacias;
    private int valoresDescartados;
    private int valoresAtipicos;
    private int columnasMapeadas;
    private int columnasBasura;
    private final List<String> columnasIgnoradas = new ArrayList<>();
    private final List<Incidencia> incidencias = new ArrayList<>();
    private int incidenciasNoMostradas;

    public ImportReport(String encuesta, String archivo) {
        this.encuesta = encuesta;
        this.archivo = archivo;
    }

    void filaLeida() { filasLeidas++; }
    void filaImportada() { filasImportadas++; }
    void filaOmitida() { filasOmitidas++; }
    void corregidas(int n) { celdasCorregidas += n; }
    void vacias(int n) { celdasVacias += n; }
    void descartados(int n) { valoresDescartados += n; }
    void atipico() { valoresAtipicos++; }
    void columnasMapeadas(int n) { columnasMapeadas = n; }
    void columnaBasura() { columnasBasura++; }
    void columnaIgnorada(String nombre) { columnasIgnoradas.add(nombre); }

    void incidencia(Incidencia i) {
        if (incidencias.size() < MAX_INCIDENCIAS) incidencias.add(i);
        else incidenciasNoMostradas++;
    }

}
