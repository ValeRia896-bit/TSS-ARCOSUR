package bo.umss.encuestas.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/** Tabla `respuestas_titulados` (generada desde el catálogo de variables). */
@Entity
@Table(name = "respuestas_titulados")
@Getter @Setter
public class RespuestaTitulado extends RespuestaBase {

    /** Edad actual */
    @Size(max = 50, message = "Máximo 50 caracteres")
    @Column(name = "edad_rango", length = 50)
    private String edadRango;

    /** Género */
    @Size(max = 30, message = "Máximo 30 caracteres")
    @Column(name = "genero", length = 30)
    private String genero;

    /** ¿Realizó/realiza formación complementaria? */
    @Column(name = "realizo_posgrado")
    private Boolean realizoPosgrado;

    /** Programa de formación complementaria de mayor nivel */
    @Size(max = 80, message = "Máximo 80 caracteres")
    @Column(name = "nivel_posgrado", length = 80)
    private String nivelPosgrado;

    /** Dónde cursó el programa */
    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(name = "institucion_posgrado_cursado", length = 120)
    private String institucionPosgradoCursado;

    /** Fuente de financiamiento del programa */
    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(name = "financiamiento_posgrado", length = 120)
    private String financiamientoPosgrado;

    /** Nombre del programa */
    @Column(name = "nombre_programa_posgrado", columnDefinition = "text")
    private String nombreProgramaPosgrado;

    /** Interés en estudios de posgrado */
    @Column(name = "interes_posgrado")
    private Boolean interesPosgrado;

    /** Área de interés para el posgrado */
    @Size(max = 100, message = "Máximo 100 caracteres")
    @Column(name = "area_interes_posgrado", length = 100)
    private String areaInteresPosgrado;

    /** Organización preferida para el posgrado */
    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(name = "institucion_posgrado_interes", length = 120)
    private String institucionPosgradoInteres;

    /** Posgrado FCyT: programas afines a Ing. en Sistemas */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "opinion_posgrado_fcyt")
    private Integer opinionPosgradoFcyt;

    /** Años de vida profesional */
    @DecimalMin(value = "0", message = "No puede ser negativo")
    @DecimalMax(value = "60", message = "Valor fuera de rango (máx. 60)")
    @Column(name = "anios_vida_profesional")
    private Double aniosVidaProfesional;

    /** Tiempo desempleado (meses) */
    @DecimalMin(value = "0", message = "No puede ser negativo")
    @DecimalMax(value = "720", message = "Valor fuera de rango (máx. 720)")
    @Column(name = "tiempo_desempleado_meses")
    private Double tiempoDesempleadoMeses;

    /** Situación laboral actual */
    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(name = "situacion_laboral_actual", length = 120)
    private String situacionLaboralActual;

    /** Rubro de la organización */
    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(name = "rubro_organizacion", length = 120)
    private String rubroOrganizacion;

    /** Otro rubro */
    @Column(name = "otro_rubro", columnDefinition = "text")
    private String otroRubro;

    /** Sector del trabajo (público/privado) */
    @Size(max = 30, message = "Máximo 30 caracteres")
    @Column(name = "sector_laboral", length = 30)
    private String sectorLaboral;

    /** Departamento donde trabaja */
    @Size(max = 50, message = "Máximo 50 caracteres")
    @Column(name = "departamento_trabajo", length = 50)
    private String departamentoTrabajo;

    /** Área dentro de la organización */
    @Column(name = "areas_desempeno", columnDefinition = "text")
    private String areasDesempeno;

    /** Otra área */
    @Column(name = "otra_area", columnDefinition = "text")
    private String otraArea;

    /** Cargo que desempeña */
    @Size(max = 100, message = "Máximo 100 caracteres")
    @Column(name = "cargo_actual", length = 100)
    private String cargoActual;

    /** Otro cargo */
    @Column(name = "otro_cargo", columnDefinition = "text")
    private String otroCargo;

    /** Labores pertinentes a su formación */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "pertinencia_labores")
    private Integer pertinenciaLabores;

    /** Antigüedad en el trabajo actual */
    @Size(max = 80, message = "Máximo 80 caracteres")
    @Column(name = "antiguedad_trabajo_actual", length = 80)
    private String antiguedadTrabajoActual;

    /** Medio de obtención del trabajo */
    @Size(max = 120, message = "Máximo 120 caracteres")
    @Column(name = "medio_obtencion_trabajo", length = 120)
    private String medioObtencionTrabajo;

    /** Remuneración promedio mensual */
    @Size(max = 80, message = "Máximo 80 caracteres")
    @Column(name = "remuneracion_promedio_rango", length = 80)
    private String remuneracionPromedioRango;

    /** Origen del emprendimiento */
    @Size(max = 100, message = "Máximo 100 caracteres")
    @Column(name = "origen_emprendimiento", length = 100)
    private String origenEmprendimiento;

    /** Tipo de entregable del negocio */
    @Size(max = 50, message = "Máximo 50 caracteres")
    @Column(name = "tipo_entregable_negocio", length = 50)
    private String tipoEntregableNegocio;

    /** Financiamiento externo del negocio */
    @Size(max = 100, message = "Máximo 100 caracteres")
    @Column(name = "financiamiento_externo_negocio", length = 100)
    private String financiamientoExternoNegocio;

    /** Satisfacción con el rendimiento del negocio */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "satisfaccion_rendimiento_negocio")
    private Integer satisfaccionRendimientoNegocio;

    /** Importancia de la formación para el negocio */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "importancia_formacion_negocio")
    private Integer importanciaFormacionNegocio;

    /** ¿Es su primer empleo? */
    @Column(name = "es_primer_empleo")
    private Boolean esPrimerEmpleo;

    /** Razón por la que no trabaja en el área */
    @Column(name = "razon_no_trabaja_area", columnDefinition = "text")
    private String razonNoTrabajaArea;

    /** ¿Ha tenido trabajo antes? */
    @Column(name = "tuvo_trabajo_antes")
    private Boolean tuvoTrabajoAntes;

    /** Tiempo para conseguir el primer trabajo */
    @Size(max = 80, message = "Máximo 80 caracteres")
    @Column(name = "tiempo_primer_empleo", length = 80)
    private String tiempoPrimerEmpleo;

    /** N.º de empleos desde la titulación */
    @Size(max = 50, message = "Máximo 50 caracteres")
    @Column(name = "cantidad_empleos_titulado", length = 50)
    private String cantidadEmpleosTitulado;

    /** Satisfacción global con la formación recibida */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "satisfaccion_global_formacion")
    private Integer satisfaccionGlobalFormacion;

    /** Concordancia formación - requerimientos */
    @Min(value = 0, message = "Código inválido")
    @Max(value = 5, message = "Código inválido")
    @Column(name = "concordancia_formacion_requerimientos")
    private Integer concordanciaFormacionRequerimientos;

    /** Aspectos de la carrera más útiles */
    @Column(name = "aspectos_utiles", columnDefinition = "text")
    private String aspectosUtiles;

    /** Aspectos de la carrera a mejorar */
    @Column(name = "aspectos_mejorar", columnDefinition = "text")
    private String aspectosMejorar;

    /** Asignaturas con ventaja competitiva */
    @Column(name = "asignaturas_ventaja", columnDefinition = "text")
    private String asignaturasVentaja;

    /** Otra asignatura (ventaja) */
    @Column(name = "otra_asignatura_ventaja", columnDefinition = "text")
    private String otraAsignaturaVentaja;

    /** Asignaturas poco útiles */
    @Column(name = "asignaturas_poca_utilidad", columnDefinition = "text")
    private String asignaturasPocaUtilidad;

    /** Otra asignatura (poco útil) */
    @Column(name = "otra_asignatura_poca_utilidad", columnDefinition = "text")
    private String otraAsignaturaPocaUtilidad;

}
