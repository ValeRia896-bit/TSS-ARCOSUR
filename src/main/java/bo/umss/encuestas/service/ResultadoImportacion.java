package bo.umss.encuestas.service;

import bo.umss.encuestas.model.ContactoPrivado;
import bo.umss.encuestas.model.RespuestaBase;

import java.util.List;

/** Filas ya limpias (contactos.get(i) corresponde a respuestas.get(i)) más el reporte de auditoría. */
public record ResultadoImportacion(List<ContactoPrivado> contactos, List<RespuestaBase> respuestas, ImportReport reporte) {}
