package bo.umss.encuestas.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.UUID;

/** Tabla datos_contacto_privados: datos personales separados de las respuestas. */
@Entity
@Table(name = "datos_contacto_privados")
@Getter @Setter
public class ContactoPrivado {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id_participante")
    private UUID idParticipante;

    /** Titulado | Empleador | Ambos (CHECK de la BD, respeta mayúsculas) */
    @Column(name = "tipo_perfil", nullable = false)
    private String tipoPerfil;

    /** EXCEL_HISTORICO | FORMULARIO_WEB */
    @Column(name = "origen_dato")
    private String origenDato;

    @Column(name = "acepta_privacidad")
    private Boolean aceptaPrivacidad;

    @Column(name = "acepta_red_contactos")
    private Boolean aceptaRedContactos;

    private String correo;

    @Column(name = "telefono_whatsapp")
    private String telefonoWhatsapp;

    @Column(name = "linkedin_url")
    private String linkedinUrl;

    @Column(name = "nombre_empresa")
    private String nombreEmpresa;

    @Column(name = "fecha_registro")
    private LocalDateTime fechaRegistro;

    @PrePersist
    void antesDeInsertar() {
        if (fechaRegistro == null) fechaRegistro = LocalDateTime.now();
    }
}
