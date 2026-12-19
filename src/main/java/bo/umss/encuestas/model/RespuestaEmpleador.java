package bo.umss.encuestas.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/** Tabla `respuestas_empleadores` (generada desde el catálogo de variables). */
@Entity
@Table(name = "respuestas_empleadores")
@Getter @Setter
public class RespuestaEmpleador extends RespuestaBase {

    /** Tipo de organización */
    @Size(max = 30, message = "Máximo 30 caracteres")
    @Column(name = "tipo_organizacion", length = 30)
    private String tipoOrganizacion;

    /** Tamaño de la organización */
    @Size(max = 80, message = "Máximo 80 caracteres")
    @Column(name = "tamano_organizacion", length = 80)
    private String tamanoOrganizacion;

    /** Rubro o sector principal */
    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(name = "rubro_principal", length = 120)
    private String rubroPrincipal;

    /** Contrató Ings. de Sistemas en los últimos 5 años */
    @Column(name = "contrato_ultimos_5_anios")
    private Boolean contratoUltimos5Anios;

    /** Posibilidad de incorporar Ings. de Sistemas */
    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(name = "posibilidad_contratacion_futura", length = 120)
    private String posibilidadContratacionFutura;

    /** Nivel de formación demandado */
    @Size(max = 80, message = "Máximo 80 caracteres")
    @Column(name = "nivel_formacion_demandado", length = 80)
    private String nivelFormacionDemandado;

    /** Medio de convocatoria de profesionales */
    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(name = "medio_convocatoria", length = 120)
    private String medioConvocatoria;

    /** Tipos de cargos de los titulados */
    @Column(name = "tipos_cargos_titulados", columnDefinition = "text")
    private String tiposCargosTitulados;

    /** Áreas/tendencias emergentes importantes */
    @Column(name = "nuevas_areas_emergentes", columnDefinition = "text")
    private String nuevasAreasEmergentes;

    /** Herramientas tecnológicas que debería conocer */
    @Column(name = "nuevas_herramientas_tec", columnDefinition = "text")
    private String nuevasHerramientasTec;

    /** Habilidades y competencias fundamentales */
    @Column(name = "habilidades_fundamentales", columnDefinition = "text")
    private String habilidadesFundamentales;

    /** La carrera brinda confianza como formadora */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_01_confianza_formadora")
    private Integer likert01ConfianzaFormadora;

    /** Título consistente con el nivel de formación */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_02_titulo_consistente")
    private Integer likert02TituloConsistente;

    /** Autoridades consultan la opinión de empleadores */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_03_autoridades_consultan")
    private Integer likert03AutoridadesConsultan;

    /** Conoce el perfil profesional de egreso */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_04_conoce_perfil_profesional")
    private Integer likert04ConocePerfilProfesional;

    /** Perfil declarado coherente con el desempeño */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_05_perfil_coherente_desempeno")
    private Integer likert05PerfilCoherenteDesempeno;

    /** Formación permite un desempeño destacado */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_06_formacion_desempeno_integral")
    private Integer likert06FormacionDesempenoIntegral;

    /** La carrera incorpora la opinión del sector laboral */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_07_considera_opinion_practicas")
    private Integer likert07ConsideraOpinionPracticas;

    /** Titulados evidencian competencias laborales */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_08_evidencia_competencias_lab")
    private Integer likert08EvidenciaCompetenciasLab;

    /** Titulados demuestran valores y ética profesional */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_09_demuestran_valores_etica")
    private Integer likert09DemuestranValoresEtica;

    /** Participó en procesos de retroalimentación del desempeño */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_10_participo_evaluacion")
    private Integer likert10ParticipoEvaluacion;

    /** La carrera mantiene vínculos que generan oportunidades */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_11_vinculos_oportunidades_lab")
    private Integer likert11VinculosOportunidadesLab;

    /** Participó en actividades de vinculación con el entorno */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_12_participo_vinculacion_tec")
    private Integer likert12ParticipoVinculacionTec;

    /** Participó en difusión de oportunidades laborales */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_13_participo_difusion_pasantias")
    private Integer likert13ParticipoDifusionPasantias;

    /** Participó en vinculación profesionales-docentes-estudiantes */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_14_participo_vinculacion_docentes")
    private Integer likert14ParticipoVinculacionDocentes;

    /** Fue consultado sobre el desempeño de los titulados */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_15_consultado_retroalimentacion")
    private Integer likert15ConsultadoRetroalimentacion;

    /** La carrera consultó sobre la pertinencia de la formación */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_16_consultado_pertinencia")
    private Integer likert16ConsultadoPertinencia;

    /** Recurre a la UMSS al requerir profesionales de Sistemas */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_17_recurre_umss_talento")
    private Integer likert17RecurreUmssTalento;

    /** Fue consultado en la autoevaluación y mejora continua */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "likert_18_consultado_autoevaluacion")
    private Integer likert18ConsultadoAutoevaluacion;

}
