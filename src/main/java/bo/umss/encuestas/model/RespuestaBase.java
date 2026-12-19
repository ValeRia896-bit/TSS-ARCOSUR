package bo.umss.encuestas.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

/** Columnas comunes de respuestas_titulados y respuestas_empleadores. */
@MappedSuperclass
@Getter @Setter
public abstract class RespuestaBase {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id_respuesta")
    private UUID idRespuesta;

    /** FK hacia datos_contacto_privados.id_participante (los datos personales viven allí, separados). */
    @Column(name = "id_participante", nullable = false)
    private UUID idParticipante;

    /** Lo asigna la BD (DEFAULT NOW()); solo lectura. */
    @Column(name = "fecha_registro", insertable = false, updatable = false)
    private java.time.LocalDateTime fechaRegistro;

    @Pattern(regexp = "EXCEL_HISTORICO|FORMULARIO_WEB", message = "Origen inválido")
    @Column(name = "origen_dato")
    private String origenDato;
}
