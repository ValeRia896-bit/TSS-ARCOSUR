package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.Catalogo;
import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.catalog.TipoVariable;
import bo.umss.encuestas.catalog.VariableDef;
import bo.umss.encuestas.model.ContactoPrivado;
import bo.umss.encuestas.model.RespuestaBase;
import bo.umss.encuestas.model.RespuestaEmpleador;
import bo.umss.encuestas.model.RespuestaTitulado;
import bo.umss.encuestas.service.ImportReport.Incidencia;
import bo.umss.encuestas.service.NumeroParser.Unidad;
import org.apache.poi.ss.usermodel.*;
import org.springframework.beans.BeanWrapper;
import org.springframework.beans.BeanWrapperImpl;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.regex.Pattern;

/**
 * Lee un .xlsx (Microsoft Forms / Google Forms), aplica las reglas de limpieza y devuelve filas listas para
 * guardar. NO toca la base de datos (eso lo hace CargaService), por lo que es fácil de probar.
 */
@Service
public class ExcelImportService {

    public static final String ORIGEN = "EXCEL_HISTORICO";
    private static final Pattern CORREO = Pattern.compile("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$");

    private enum Campo { CAT, OTRO, NUM_ANIOS, NUM_MESES, MULTI, CORREO, TELEFONO, LINKEDIN, EMPRESA, RED }

    /** destino: propiedad de la entidad o "@contacto". clave: prefijo (o texto exacto) del encabezado normalizado. */
    private record Regla(String clave, boolean exacta, String destino, Campo campo) {}

    private record Mapeo(int col, String encabezado, String destino, Campo campo) {}

    private static Regla p(String clave, String destino, Campo c) { return new Regla(clave, false, destino, c); }
    private static Regla x(String clave, String destino, Campo c) { return new Regla(clave, true, destino, c); }

    /** Reglas de la encuesta de Titulados (los encabezados reales son largos; se compara por prefijo). */
    private static final List<Regla> REGLAS_TITULADOS = List.of(
            p("edad que tiene", "edadRango", Campo.CAT),
            p("genero", "genero", Campo.CAT),
            p("posterior a sus estudios", "realizoPosgrado", Campo.CAT),
            p("cual es el programa de formacion complementaria", "nivelPosgrado", Campo.CAT),
            p("donde ha cursado", "institucionPosgradoCursado", Campo.CAT),
            p("cual fue la fuente de financiamiento", "financiamientoPosgrado", Campo.CAT),
            p("indique el nombre del programa", "nombreProgramaPosgrado", Campo.OTRO),
            p("estaria interesado", "interesPosgrado", Campo.CAT),
            p("en cual de las siguientes areas le interesaria", "areaInteresPosgrado", Campo.CAT),
            p("en caso de realizar un estudio", "institucionPosgradoInteres", Campo.CAT),
            p("cual es su opinion personal respecto al posgrado", "opinionPosgradoFcyt", Campo.CAT),
            p("cuantos son los anos de vida profesional", "aniosVidaProfesional", Campo.NUM_ANIOS),
            p("de la cantidad de tiempo respondida", "tiempoDesempleadoMeses", Campo.NUM_MESES),
            p("cual de las siguientes afirmaciones", "situacionLaboralActual", Campo.CAT),
            p("nombre de la empresa", "@empresa", Campo.EMPRESA),
            p("cual es el rubro", "rubroOrganizacion", Campo.CAT),
            p("otro rubro", "otroRubro", Campo.OTRO),
            p("el trabajo en el que se encuentra", "sectorLaboral", Campo.CAT),
            p("en que departamento", "departamentoTrabajo", Campo.CAT),
            p("cual es el area dentro", "areasDesempeno", Campo.MULTI),
            p("otr@ area", "otraArea", Campo.OTRO),
            p("cual es el cargo", "cargoActual", Campo.CAT),
            p("otr@ cargo", "otroCargo", Campo.OTRO),
            p("en su actual puesto de trabajo", "pertinenciaLabores", Campo.CAT),
            p("que antiguedad", "antiguedadTrabajoActual", Campo.CAT),
            p("a traves de que medio obtuvo", "medioObtencionTrabajo", Campo.CAT),
            p("senale la remuneracion", "remuneracionPromedioRango", Campo.CAT),
            p("cual es el origen del desarrollo", "origenEmprendimiento", Campo.CAT),
            p("que tipo de entregable", "tipoEntregableNegocio", Campo.CAT),
            p("ha requerido financiamiento", "financiamientoExternoNegocio", Campo.CAT),
            p("que tan satisfecho esta con el rendimiento", "satisfaccionRendimientoNegocio", Campo.CAT),
            p("que tan importante considera", "importanciaFormacionNegocio", Campo.CAT),
            p("el trabajo que ejerce actualmente es su primer", "esPrimerEmpleo", Campo.CAT),
            p("indique cual es la razon por la que actualmente no trabaja", "razonNoTrabajaArea", Campo.CAT),
            p("si bien actualmente no trabaja", "tuvoTrabajoAntes", Campo.CAT),
            p("luego de titularse", "tiempoPrimerEmpleo", Campo.CAT),
            p("desde que se titulo", "cantidadEmpleosTitulado", Campo.CAT),
            p("de manera global", "satisfaccionGlobalFormacion", Campo.CAT),
            p("considera que existe concordancia", "concordanciaFormacionRequerimientos", Campo.CAT),
            p("que aspectos de la carrera les resultaron", "aspectosUtiles", Campo.MULTI),
            p("que aspectos de la carrera considera", "aspectosMejorar", Campo.MULTI),
            p("indique 5 asignaturas cursadas en la carrera que considera", "asignaturasVentaja", Campo.MULTI),
            p("indique 5 asignaturas cursadas en la carrera que no", "asignaturasPocaUtilidad", Campo.MULTI),
            x("otra asignatura:", "otraAsignaturaVentaja", Campo.OTRO),
            x("otra asignatura:1", "otraAsignaturaPocaUtilidad", Campo.OTRO),
            p("le interesaria formar parte", "@red", Campo.RED),
            p("email de contacto", "@correo", Campo.CORREO),
            p("numero telefonico", "@telefono", Campo.TELEFONO),
            p("link de linkedin", "@linkedin", Campo.LINKEDIN));

    private static final List<Regla> REGLAS_EMPLEADORES = List.of(
            p("1)", "@empresa", Campo.EMPRESA),
            p("2)", "tipoOrganizacion", Campo.CAT),
            p("3)", "tamanoOrganizacion", Campo.CAT),
            p("4)", "rubroPrincipal", Campo.CAT),
            p("5)", "contratoUltimos5Anios", Campo.CAT),
            p("6)", "posibilidadContratacionFutura", Campo.CAT),
            p("7)", "nivelFormacionDemandado", Campo.CAT),
            p("8)", "medioConvocatoria", Campo.CAT),
            p("9)", "tiposCargosTitulados", Campo.MULTI),
            p("10)", "nuevasAreasEmergentes", Campo.OTRO),
            p("11)", "nuevasHerramientasTec", Campo.OTRO),
            p("12)", "habilidadesFundamentales", Campo.OTRO),
            p("direccion de correo", "@correo", Campo.CORREO));

    private final Catalogo catalogo;

    public ExcelImportService(Catalogo catalogo) {
        this.catalogo = catalogo;
    }

    /** Encabezado normalizado: sin tildes, minúsculas, sin signos iniciales (¿ . [ etc.) y espacios colapsados. */
    static String normEncabezado(String raw) {
        return TextCleaner.normKey(raw).replaceFirst("^[^a-z0-9@\\[]+", "");
    }

    public ResultadoImportacion procesar(Encuesta enc, InputStream in, String archivo,
                                         Set<String> huellasExistentes, Set<String> empresasExistentes)
            throws IOException {
        ImportReport rep = new ImportReport(enc.nombre, archivo);
        List<ContactoPrivado> contactos = new ArrayList<>();
        List<RespuestaBase> respuestas = new ArrayList<>();
        Map<String, Integer> filaEmpresa = new HashMap<>();
        Map<String, Integer> huellasVistas = new HashMap<>();
        DataFormatter fmt = new DataFormatter(Locale.ROOT);

        try (Workbook wb = WorkbookFactory.create(in)) {
            Sheet sh = wb.getSheetAt(0);
            Row head = sh.getRow(sh.getFirstRowNum());
            if (head == null) throw new IllegalArgumentException("El archivo no tiene encabezados.");
            List<Mapeo> mapeos = resolverColumnas(enc, head, fmt, rep);
            rep.columnasMapeadas(mapeos.size());
            if (mapeos.isEmpty()) {
                throw new IllegalArgumentException("No se reconoció ninguna columna de la encuesta de " + enc.nombre
                        + ". ¿Subió el archivo en la pestaña correcta?");
            }

            // Para detectar atípicos numéricos después: propiedad -> lista de (fila, valor)
            Map<String, List<double[]>> numericos = new LinkedHashMap<>();

            for (int i = sh.getFirstRowNum() + 1; i <= sh.getLastRowNum(); i++) {
                Row row = sh.getRow(i);
                int filaExcel = i + 1;
                if (row == null || filaVacia(row, fmt)) continue;
                rep.filaLeida();

                ContactoPrivado contacto = new ContactoPrivado();
                contacto.setTipoPerfil(enc.tipoPerfil);
                contacto.setOrigenDato(ORIGEN);
                contacto.setAceptaPrivacidad(Boolean.TRUE);   // NOT NULL DEFAULT TRUE en la BD
                contacto.setAceptaRedContactos(Boolean.FALSE); // DEFAULT FALSE; se pisa si el Excel responde SI
                RespuestaBase resp = enc == Encuesta.TITULADOS ? new RespuestaTitulado() : new RespuestaEmpleador();
                resp.setOrigenDato(ORIGEN);
                BeanWrapper bw = new BeanWrapperImpl(resp);

                List<Incidencia> logFila = new ArrayList<>();
                int corregidas = 0, vacias = 0, descartados = 0;
                boolean hayDatos = false;
                Map<String, Double> numFila = new HashMap<>();

                for (Mapeo m : mapeos) {
                    String raw = fmt.formatCellValue(row.getCell(m.col));
                    boolean vacio = raw == null || raw.isBlank();
                    if (vacio) { vacias++; continue; }

                    Object valor = null;
                    String nota = null;
                    switch (m.campo) {
                        case CAT -> {
                            VariableDef d = catalogo.porPropiedad(enc, m.destino).orElse(null);
                            String k = TextCleaner.normKey(raw);
                            if (d != null && d.tipo() == TipoVariable.BOOLEANA) {
                                if (k.equals("si")) valor = Boolean.TRUE;
                                else if (k.equals("no")) valor = Boolean.FALSE;
                                else nota = "valor Sí/No no reconocido";
                            } else if (d != null && d.tipo() == TipoVariable.LIKERT) {
                                int pos = -1;
                                for (int j = 0; j < d.orden().size(); j++) if (TextCleaner.normKey(d.orden().get(j)).equals(k)) pos = j;
                                if (pos >= 0) valor = d.codigos().get(pos);
                                else nota = "valor fuera de la escala Likert";
                            } else {
                                valor = limpiarCategoria(enc, m.destino, raw);
                                if (valor != null && d != null && d.maxLen() > 0 && ((String) valor).length() > d.maxLen()) {
                                    valor = ((String) valor).substring(0, d.maxLen());
                                    corregidas++;
                                    logFila.add(new Incidencia(filaExcel, m.encabezado, raw.trim(), "CORREGIDO",
                                            "Truncado a " + d.maxLen() + " caracteres (límite de la columna)"));
                                }
                            }
                        }
                        case OTRO -> {
                            String v = TextCleaner.collapse(raw);
                            if (v == null || TextCleaner.esRelleno(v)) nota = "texto de relleno";
                            else valor = TextCleaner.capitalizar(v);
                        }
                        case MULTI -> valor = TextCleaner.unirMultiple(TextCleaner.dividirMultiple(raw));
                        case NUM_ANIOS, NUM_MESES -> {
                            var r = NumeroParser.parsear(raw, m.campo == Campo.NUM_ANIOS ? Unidad.ANIOS : Unidad.MESES);
                            valor = r.valor();
                            nota = r.nota();
                            if (r.valor() != null) {
                                numFila.put(m.destino, r.valor());
                                if (nota != null) {
                                    corregidas++;
                                    logFila.add(new Incidencia(filaExcel, m.encabezado, raw.trim(), "CORREGIDO",
                                            "→ " + r.valor() + " (" + (m.campo == Campo.NUM_ANIOS ? "años" : "meses") + ")"));
                                    nota = null;
                                }
                            }
                        }
                        case CORREO -> {
                            String v = TextCleaner.collapse(raw);
                            if (v != null && v.length() <= 150 && CORREO.matcher(v).matches()) valor = v.toLowerCase(Locale.ROOT);
                            else nota = TextCleaner.esRelleno(raw) ? "sin dato" : "correo no válido";
                        }
                        case TELEFONO -> {
                            String digitos = raw.replaceAll("[^0-9]", "");
                            if (TextCleaner.esRelleno(raw) || digitos.length() < 7 || digitos.length() > 15)
                                nota = TextCleaner.esRelleno(raw) ? "sin dato" : "teléfono no válido";
                            else valor = (raw.trim().startsWith("+") ? "+" : "") + digitos; // máx. 16 < 40 (varchar(40))
                        }
                        case LINKEDIN, EMPRESA -> {
                            String v = TextCleaner.collapse(raw);
                            if (v == null || TextCleaner.esRelleno(v)) nota = "sin dato";
                            else if (m.campo == Campo.EMPRESA && v.length() > 200) valor = v.substring(0, 200);
                            else valor = v;
                        }
                        case RED -> {
                            String k = TextCleaner.normKey(raw);
                            if (k.equals("si")) valor = Boolean.TRUE;
                            else if (k.equals("no")) valor = Boolean.FALSE;
                            else nota = "valor no reconocido";
                        }
                    }

                    if (valor == null) {
                        descartados++;
                        String tipoMotivo = nota != null ? nota : "valor vacío tras limpieza";
                        logFila.add(new Incidencia(filaExcel, m.encabezado, raw.trim(), "DESCARTADO", tipoMotivo + " → nulo"));
                        continue;
                    }
                    if (!(valor instanceof Number) && !(valor instanceof Boolean) && !valor.toString().equals(raw)) {
                        corregidas++;
                    }
                    if (m.destino.startsWith("@")) aplicarContacto(m.destino, valor, contacto);
                    else { bw.setPropertyValue(m.destino, valor); hayDatos = true; }
                }

                if (!hayDatos) {
                    rep.filaOmitida();
                    rep.incidencia(new Incidencia(filaExcel, "(fila)", "", "OMITIDA", "Fila sin ninguna respuesta válida"));
                    continue;
                }

                // Duplicados: se omite SOLO si la respuesta es idéntica en todo (empresa + todas las respuestas).
                String huella = huella(enc, resp, contacto.getNombreEmpresa());
                if (huellasExistentes.contains(huella)) {
                    rep.filaOmitida();
                    rep.incidencia(new Incidencia(filaExcel, "(fila completa)", etiquetaFila(contacto), "OMITIDA",
                            "Respuesta idéntica en todo: ya existe en la base de datos"));
                    continue;
                }
                Integer igual = huellasVistas.putIfAbsent(huella, filaExcel);
                if (igual != null) {
                    rep.filaOmitida();
                    rep.incidencia(new Incidencia(filaExcel, "(fila completa)", etiquetaFila(contacto), "OMITIDA",
                            "Respuesta idéntica en todo a la fila " + igual + " de este archivo"));
                    continue;
                }
                // Misma empresa pero respuestas distintas: se importa y se avisa para que decida el administrador.
                String claveEmp = TextCleaner.claveEmpresa(contacto.getNombreEmpresa());
                if (claveEmp != null) {
                    boolean enBd = empresasExistentes.contains(claveEmp);
                    Integer enArchivo = filaEmpresa.putIfAbsent(claveEmp, filaExcel);
                    if (enBd || enArchivo != null) {
                        logFila.add(new Incidencia(filaExcel, "Empresa", contacto.getNombreEmpresa(), "ADVERTENCIA",
                                "Empresa repetida (" + (enBd ? "ya está en la base de datos" : "fila " + enArchivo)
                                        + ") pero con respuestas distintas: se importó; revise en Gestión de datos"));
                    }
                }

                // La fila se acepta: se consolidan contadores e incidencias
                rep.corregidas(corregidas);
                rep.vacias(vacias);
                rep.descartados(descartados);
                logFila.forEach(rep::incidencia);
                rep.filaImportada();
                contactos.add(contacto);
                respuestas.add(resp);
                numFila.forEach((prop, v) ->
                        numericos.computeIfAbsent(prop, k -> new ArrayList<>()).add(new double[]{filaExcel, v}));
                avisarInconsistencias(numFila, filaExcel, rep);
            }
            detectarAtipicos(numericos, rep);
        }
        return new ResultadoImportacion(contactos, respuestas, rep);
    }

    /**
     * "Huella" de una respuesta: empresa normalizada + todas las respuestas del catálogo normalizadas.
     * Dos filas con la misma huella son idénticas en todo.
     */
    public String huella(Encuesta enc, RespuestaBase resp, String empresa) {
        BeanWrapper bw = new BeanWrapperImpl(resp);
        StringBuilder sb = new StringBuilder(Objects.toString(TextCleaner.claveEmpresa(empresa), ""));
        for (VariableDef d : catalogo.todas(enc)) {
            Object v = bw.getPropertyValue(d.propiedad());
            sb.append('|').append(v == null ? "" : TextCleaner.normKey(v.toString()));
        }
        return sb.toString();
    }

    private static String etiquetaFila(ContactoPrivado c) {
        return c.getNombreEmpresa() != null ? c.getNombreEmpresa() : "(sin empresa)";
    }

    // ---------------------------------------------------------------- columnas

    private List<Mapeo> resolverColumnas(Encuesta enc, Row head, DataFormatter fmt, ImportReport rep) {
        List<Regla> reglas = enc == Encuesta.TITULADOS ? REGLAS_TITULADOS : REGLAS_EMPLEADORES;
        List<VariableDef> likerts = catalogo.todas(enc).stream().filter(v -> v.tipo() == TipoVariable.LIKERT).toList();
        List<Mapeo> out = new ArrayList<>();
        int likertIdx = 0;
        for (int c = 0; c < head.getLastCellNum(); c++) {
            String raw = fmt.formatCellValue(head.getCell(c));
            String k = normEncabezado(raw);
            String corto = raw == null ? "" : raw.replaceAll("\\s+", " ").trim();
            if (k.isEmpty() || k.startsWith("puntos:") || k.startsWith("comentarios")) {
                rep.columnaBasura();
                continue;
            }
            // Empleadores: los 18 ítems Likert vienen como " [enunciado]" en orden
            if (enc == Encuesta.EMPLEADORES && raw.trim().startsWith("[")) {
                if (likertIdx < likerts.size()) {
                    out.add(new Mapeo(c, corto, likerts.get(likertIdx++).propiedad(), Campo.CAT));
                }
                continue;
            }
            Regla hallada = null;
            for (Regla r : reglas) {
                if (r.exacta ? k.equals(r.clave) : k.startsWith(r.clave)) { hallada = r; break; }
            }
            if (hallada == null) {
                rep.columnaIgnorada(corto);
                continue;
            }
            out.add(new Mapeo(c, corto, hallada.destino, hallada.campo));
        }
        return out;
    }

    private boolean filaVacia(Row row, DataFormatter fmt) {
        for (Cell cell : row) {
            if (!fmt.formatCellValue(cell).isBlank()) return false;
        }
        return true;
    }

    // ---------------------------------------------------------------- valores

    private void aplicarContacto(String destino, Object valor, ContactoPrivado c) {
        switch (destino) {
            case "@correo" -> c.setCorreo((String) valor);
            case "@telefono" -> c.setTelefonoWhatsapp((String) valor);
            case "@linkedin" -> c.setLinkedinUrl((String) valor);
            case "@empresa" -> c.setNombreEmpresa((String) valor);
            case "@red" -> c.setAceptaRedContactos((Boolean) valor);
            default -> throw new IllegalStateException("Destino desconocido " + destino);
        }
    }

    /** Categorías: espacios, SI/NO en mayúscula y, para Likert, la etiqueta canónica de la escala. */
    private String limpiarCategoria(Encuesta enc, String propiedad, String raw) {
        String v = TextCleaner.collapse(raw);
        if (v == null) return null;
        String k = TextCleaner.normKey(v);
        if (k.equals("si") || k.equals("no")) return k.toUpperCase(Locale.ROOT);
        Optional<VariableDef> def = catalogo.porPropiedad(enc, propiedad);
        if (def.isPresent() && def.get().tipo() == TipoVariable.LIKERT && def.get().orden() != null) {
            for (String canon : def.get().orden()) {
                if (TextCleaner.normKey(canon).equals(k)) return canon;
            }
        }
        return v;
    }

    private void avisarInconsistencias(Map<String, Double> num, int fila, ImportReport rep) {
        Double anios = num.get("aniosVidaProfesional"), desempleo = num.get("tiempoDesempleadoMeses");
        if (anios != null && desempleo != null && desempleo > anios * 12 + 0.01) {
            rep.incidencia(new Incidencia(fila, "tiempo_desempleado_meses", desempleo + " meses", "ADVERTENCIA",
                    "El desempleo (" + desempleo + " meses) supera la vida profesional (" + anios + " años)"));
        }
    }

    /** Atípicos por regla de Tukey sobre las variables numéricas (se reportan, no se eliminan). */
    private void detectarAtipicos(Map<String, List<double[]>> numericos, ImportReport rep) {
        for (var e : numericos.entrySet()) {
            List<double[]> datos = e.getValue();
            if (datos.size() < 4) continue;
            double[] ord = datos.stream().mapToDouble(d -> d[1]).sorted().toArray();
            double q1 = Estadistica.percentil(ord, 0.25), q3 = Estadistica.percentil(ord, 0.75), iqr = q3 - q1;
            double li = q1 - 1.5 * iqr, ls = q3 + 1.5 * iqr;
            for (double[] d : datos) {
                if (d[1] < li || d[1] > ls) {
                    rep.atipico();
                    rep.incidencia(new Incidencia((int) d[0], e.getKey(), String.valueOf(d[1]), "ATIPICO",
                            String.format(Locale.US, "Fuera de los límites de Tukey [%.2f ; %.2f]", li, ls)));
                }
            }
        }
    }
}
