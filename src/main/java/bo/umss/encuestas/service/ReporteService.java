package bo.umss.encuestas.service;

import bo.umss.encuestas.catalog.Catalogo;
import bo.umss.encuestas.catalog.Encuesta;
import bo.umss.encuestas.catalog.TipoVariable;
import bo.umss.encuestas.catalog.VariableDef;
import bo.umss.encuestas.publico.service.ExportService;
import bo.umss.encuestas.publico.service.Sanitizer;
import bo.umss.encuestas.service.MotorCruces.Segmento;
import bo.umss.encuestas.service.ModeloSimulacion.Params;
import bo.umss.encuestas.service.XlsxCharts.Serie;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.ResultSetMetaData;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Genera el informe .xlsx con gráficos nativos y los CSV de datos limpios (sin datos personales). */
@Service
public class ReporteService {

    public record Seleccion(boolean limpieza, boolean univariado, boolean cruces, boolean proyeccion, boolean datos,
                            boolean validacion, List<Integer> cruceIds, Params params) {}

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ReporteService.class);
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final Set<String> COLUMNAS_OCULTAS = Set.of("id_participante", "id_respuesta");
    private static final int ALTO_GRAFICO = 17;

    private final JdbcTemplate jdbc;
    private final Catalogo catalogo;
    private final AnalisisService analisis;
    private final CrucesService cruces;
    private final SimulacionService simulacion;
    private final ExportService export;
    private final ValidacionService validacion;

    public ReporteService(JdbcTemplate jdbc, Catalogo catalogo, AnalisisService analisis, CrucesService cruces,
                          SimulacionService simulacion, ExportService export, ValidacionService validacion) {
        this.jdbc = jdbc;
        this.catalogo = catalogo;
        this.analisis = analisis;
        this.cruces = cruces;
        this.simulacion = simulacion;
        this.export = export;
        this.validacion = validacion;
    }

    // ------------------------------------------------------------------ estilos y utilidades

    private static final class Est {
        final CellStyle titulo, cab, normal, nota;

        Est(XSSFWorkbook wb) {
            Font fb = wb.createFont();
            fb.setBold(true);
            fb.setFontHeightInPoints((short) 14);
            titulo = wb.createCellStyle();
            titulo.setFont(fb);
            Font fc = wb.createFont();
            fc.setBold(true);
            cab = wb.createCellStyle();
            cab.setFont(fc);
            cab.setFillForegroundColor(IndexedColors.PALE_BLUE.getIndex());
            cab.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            cab.setBorderBottom(BorderStyle.THIN);
            normal = wb.createCellStyle();
            Font fi = wb.createFont();
            fi.setItalic(true);
            nota = wb.createCellStyle();
            nota.setFont(fi);
        }
    }

    private static Row fila(Sheet sh, int i) {
        Row r = sh.getRow(i);
        return r != null ? r : sh.createRow(i);
    }

    private static void put(Sheet sh, int r, int c, Object v, CellStyle st) {
        Cell cell = fila(sh, r).createCell(c);
        if (v == null) { if (st != null) cell.setCellStyle(st); return; }
        if (v instanceof Boolean b) cell.setCellValue(b ? "Sí" : "No");
        else if (v instanceof Number n) cell.setCellValue(n.doubleValue());
        else cell.setCellValue(String.valueOf(v));
        if (st != null) cell.setCellStyle(st);
    }

    /** Escribe una cabecera y devuelve la siguiente fila. */
    private static int cabecera(Sheet sh, int r, int c0, Est e, String... titulos) {
        for (int i = 0; i < titulos.length; i++) put(sh, r, c0 + i, titulos[i], e.cab);
        return r + 1;
    }

    private static String texto(Object o) { return o == null ? "" : o.toString(); }

    private static String corto(String s, int max) { return s.length() <= max ? s : s.substring(0, max - 1) + "…"; }

    private static void anchos(Sheet sh, int n) {
        sh.setColumnWidth(0, 14000);
        for (int i = 1; i < n; i++) sh.setColumnWidth(i, 4200);
    }

    // ------------------------------------------------------------------ XLSX

    public byte[] xlsx(Seleccion s) {
        try (XSSFWorkbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Est e = new Est(wb);
            Params p = (s.params() == null ? Params.porDefecto() : s.params()).acotar();
            if (s.limpieza()) seccion(wb, e, "Resumen_Limpieza_ARCUSUR", () -> hojaLimpieza(wb, e, p));
            if (s.univariado()) seccion(wb, e, "Analisis_Univariado", () -> hojaUnivariado(wb, e));
            if (s.cruces()) seccion(wb, e, "Cruces_Seleccionados", () -> hojaCruces(wb, e, s.cruceIds() == null ? List.of() : s.cruceIds()));
            if (s.proyeccion()) seccion(wb, e, "Proyeccion_Futuro", () -> hojaProyeccion(wb, e, p));
            if (s.validacion()) seccion(wb, e, "Validacion_ARCUSUR", () -> hojaValidacion(wb));
            if (s.datos()) {
                seccion(wb, e, "Datos_Titulados_Limpios", () -> hojaDatos(wb, e, "Datos_Titulados_Limpios", datosLimpios(Encuesta.TITULADOS)));
                seccion(wb, e, "Datos_Empleadores_Limpios", () -> hojaDatos(wb, e, "Datos_Empleadores_Limpios", datosLimpios(Encuesta.EMPLEADORES)));
            }
            if (wb.getNumberOfSheets() == 0) {
                Sheet sh = wb.createSheet("Sin_contenido");
                put(sh, 0, 0, "No se seleccionó ninguna sección del reporte.", e.nota);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("No se pudo generar el Excel: " + ex.getMessage(), ex);
        }
    }

    /** Si una sección falla, se descarta su hoja a medias y se deja una hoja «Error_…» con la causa; las demás secciones se conservan. */
    private void seccion(XSSFWorkbook wb, Est e, String nombre, Runnable trabajo) {
        int antes = wb.getNumberOfSheets();
        try {
            trabajo.run();
        } catch (Throwable ex) {
            log.error("Falló la sección {} del reporte", nombre, ex);
            while (wb.getNumberOfSheets() > antes) wb.removeSheetAt(wb.getNumberOfSheets() - 1);
            Sheet sh = wb.createSheet(("Error_" + nombre).substring(0, Math.min(31, ("Error_" + nombre).length())));
            sh.setColumnWidth(0, 20000);
            int r = 0;
            put(sh, r++, 0, "No se pudo generar la sección «" + nombre + "».", e.titulo);
            Throwable t = ex;
            while (t != null && r < 12) {
                put(sh, r++, 0, t.getClass().getName() + ": " + texto(t.getMessage()), null);
                t = t.getCause() == t ? null : t.getCause();
            }
            StackTraceElement[] st = ex.getStackTrace();
            for (int i = 0; i < Math.min(6, st.length); i++) put(sh, r++, 0, "   en " + st[i], e.nota);
        }
    }

    // ------------------------------------------------------------------ Hoja: Validacion_ARCUSUR (escala de grises)

    private void hojaValidacion(XSSFWorkbook wb) {
        XSSFSheet sh = wb.createSheet("Validacion_ARCUSUR");
        Font fb = wb.createFont(); fb.setBold(true); fb.setFontHeightInPoints((short) 13);
        Font fh = wb.createFont(); fh.setBold(true);
        Font fi = wb.createFont(); fi.setItalic(true);
        CellStyle tit = wb.createCellStyle(); tit.setFont(fb);
        CellStyle sec = wb.createCellStyle(); sec.setFont(fh); sec.setBorderBottom(BorderStyle.MEDIUM);
        CellStyle cab = wb.createCellStyle(); cab.setFont(fh); cab.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        cab.setFillPattern(FillPatternType.SOLID_FOREGROUND); cab.setBorderBottom(BorderStyle.THIN); cab.setWrapText(true);
        CellStyle nota = wb.createCellStyle(); nota.setFont(fi);
        CellStyle num = wb.createCellStyle(); num.setDataFormat(wb.createDataFormat().getFormat("0.0000"));
        CellStyle num2 = wb.createCellStyle(); num2.setDataFormat(wb.createDataFormat().getFormat("0.00"));
        sh.setColumnWidth(0, 12000);
        for (int i = 1; i < 14; i++) sh.setColumnWidth(i, 4600);
        ValidacionService.Confiabilidad inc = validacion.confiabilidad(false, "TODOS"), exc = validacion.confiabilidad(true, "TODOS");
        int r = 0;
        put(sh, r++, 0, "Auditoría y validación estadística — Informe 3 de Acreditación ARCUSUR", tit);
        ValidacionService.Certificacion cert = validacion.certificacion();
        put(sh, r++, 0, "Generado: " + cert.generado() + " · Huella SHA-256 global: " + cert.huellaGlobal(), nota);
        r++;
        // 1. Alfa lado a lado
        put(sh, r++, 0, "1. Confiabilidad (alfa de Cronbach) — «No sabe» incluido (0) vs. excluido", sec);
        r = cabeceraSt(sh, r, 0, cab, "Escala / subdimensión", "k", "n válido (incluye 0)", "Σ s²ᵢ (incl.)", "s² total (incl.)", "α (incluye «No sabe»)", "Interpretación",
                "n válido (excluye 0)", "Σ s²ᵢ (excl.)", "s² total (excl.)", "α (excluye «No sabe»)", "Interpretación");
        List<ValidacionService.AlfaFila> a = new ArrayList<>(), b = new ArrayList<>();
        a.add(inc.global()); a.addAll(inc.subdimensiones()); b.add(exc.global()); b.addAll(exc.subdimensiones());
        for (int i = 0; i < a.size(); i++) {
            var x = a.get(i); var y = b.get(i);
            put(sh, r, 0, x.nombre() + " (ítems " + x.items() + ")", null); put(sh, r, 1, x.k(), null);
            put(sh, r, 2, x.n(), null); put(sh, r, 3, x.sumaVarianzas(), num); put(sh, r, 4, x.varianzaTotal(), num); put(sh, r, 5, x.alfa(), num); put(sh, r, 6, x.interpretacion(), null);
            put(sh, r, 7, y.n(), null); put(sh, r, 8, y.sumaVarianzas(), num); put(sh, r, 9, y.varianzaTotal(), num); put(sh, r, 10, y.alfa(), num); put(sh, r, 11, y.interpretacion(), null);
            r++;
        }
        put(sh, r++, 0, inc.alertaCalidad(), nota);
        for (String n : exc.notas()) put(sh, r++, 0, n, nota);
        r++;
        // 2. 18 ítems (excluyendo No sabe)
        put(sh, r++, 0, "2. Matriz de 18 ítems (análisis con «No sabe» excluido)", sec);
        r = cabeceraSt(sh, r, 0, cab, "Ítem", "Subdim.", "n válido", "n «No sabe»", "% «No sabe»", "Media", "Desv. est.", "Varianza sᵢ²", "r ítem-total corr.", "α sin el ítem", "Δα", "Diagnóstico");
        for (var it : exc.items()) {
            put(sh, r, 0, it.num() + ". " + it.indicador(), null); put(sh, r, 1, it.subdimension(), null); put(sh, r, 2, it.nValido(), null);
            put(sh, r, 3, it.nNoSabe(), null); put(sh, r, 4, it.pctNoSabe(), num2); put(sh, r, 5, it.media(), num); put(sh, r, 6, it.desviacion(), num);
            put(sh, r, 7, it.varianza(), num); put(sh, r, 8, it.ritCorregida(), num); put(sh, r, 9, it.alfaSinItem(), num); put(sh, r, 10, it.deltaAlfa(), num);
            put(sh, r, 11, it.diagnostico(), null); r++;
        }
        r++;
        // 3. Saltos lógicos
        ValidacionService.Integridad ig = validacion.integridad();
        put(sh, r++, 0, "3. Auditoría de integridad y saltos lógicos (Titulados, N = " + ig.nTitulados() + ")", sec);
        r = cabeceraSt(sh, r, 0, cab, "Bloque / variable", "Subgrupo esperado", "n esperado", "n_ef", "Excluidos (N − n_ef)", "% cobertura del total", "% cobertura subgrupo", "Estado");
        for (var f : ig.filas()) {
            put(sh, r, 0, f.bloque() + " · " + f.variable(), null); put(sh, r, 1, f.subgrupo(), null); put(sh, r, 2, f.esperado(), null); put(sh, r, 3, f.nEfectivo(), null);
            put(sh, r, 4, f.excluidos(), null); put(sh, r, 5, f.coberturaTotal(), num2); put(sh, r, 6, f.coberturaSubgrupo(), num2); put(sh, r, 7, f.estado(), null); r++;
        }
        var em = ig.empresas();
        put(sh, r++, 0, "Empresas: registros con nombre = " + em.registrosConNombre() + "; únicas normalizadas = " + em.empresasUnicas() + "; coincidencias legítimas = " + em.coincidenciasLegitimas()
                + ". " + em.mensaje(), nota);
        r++;
        // 4. Normalidad
        put(sh, r++, 0, "4. Normalidad, asimetría y valores atípicos", sec);
        r = cabeceraSt(sh, r, 0, cab, "Variable", "n", "Mín.", "Máx.", "Media", "Mediana", "Desv. est.", "CV %", "Q1", "Q3", "RIC", "Atípicos (n)", "% atípicos", "Asimetría", "Curtosis exceso", "Recomendación");
        for (var n : validacion.normalidad()) {
            put(sh, r, 0, n.variable(), null); put(sh, r, 1, n.n(), null); put(sh, r, 2, n.minimo(), num2); put(sh, r, 3, n.maximo(), num2); put(sh, r, 4, n.media(), num2);
            put(sh, r, 5, n.mediana(), num2); put(sh, r, 6, n.desviacion(), num2); put(sh, r, 7, n.cv(), num2); put(sh, r, 8, n.q1(), num2); put(sh, r, 9, n.q3(), num2);
            put(sh, r, 10, n.iqr(), num2); put(sh, r, 11, n.nOutliers(), null); put(sh, r, 12, n.pctOutliers(), num2); put(sh, r, 13, n.asimetria(), num); put(sh, r, 14, n.curtosisExceso(), num);
            put(sh, r, 15, n.recomendacion(), null); r++;
        }
        r++;
        // 5. Cruces
        ValidacionService.AuditoriaCruces ac = validacion.auditoriaCruces();
        put(sh, r++, 0, "5. Elegibilidad de los " + ac.total() + " cruces (supuestos de χ²) — cumplen: " + ac.cumplen() + " · advertencia: " + ac.advertencia()
                + " · no calculables: " + ac.noCalculables() + " · no aplica χ² (variable numérica): " + ac.noAplica(), sec);
        r = cabeceraSt(sh, r, 0, cab, "Cruce", "Tabla r×c", "gl", "n efectivo", "% celdas esp. < 5", "χ²", "p", "V de Cramér", "Dictamen");
        for (var f : ac.filas()) {
            put(sh, r, 0, f.num() + ". " + f.titulo(), null); put(sh, r, 1, f.tabla(), null); put(sh, r, 2, f.gl(), null); put(sh, r, 3, f.nEfectivo(), null);
            put(sh, r, 4, f.pctCeldasBajas(), num2); put(sh, r, 5, f.chi2(), num); put(sh, r, 6, f.p(), num); put(sh, r, 7, f.cramerV(), num); put(sh, r, 8, f.dictamen(), null); r++;
        }
        r++;
        // 6. Simulación
        ValidacionService.AuditoriaSimulacion si = validacion.auditoriaSimulacion();
        put(sh, r++, 0, "6. Sensibilidad de la simulación (Conservador ≤ Base ≤ Optimista) — " + si.coherenciaGlobal(), sec);
        r = cabeceraSt(sh, r, 0, cab, "Parámetro", "Métrica", "Variación %", "Valor del parámetro", "Conservador", "Base", "Optimista", "Δ% Base", "Coherencia");
        for (var s : si.sensibilidad()) {
            put(sh, r, 0, s.parametro(), null); put(sh, r, 1, s.metrica(), null); put(sh, r, 2, s.variacionPct(), null); put(sh, r, 3, s.valorParametro(), num);
            put(sh, r, 4, s.conservador(), num2); put(sh, r, 5, s.base(), num2); put(sh, r, 6, s.optimista(), num2); put(sh, r, 7, s.deltaBasePct(), num2);
            put(sh, r, 8, s.conservador() <= s.base() + 1e-9 && s.base() <= s.optimista() + 1e-9 ? "OK" : "REVISAR", null); r++;
        }
        sh.createFreezePane(1, 3);
    }

    private static int cabeceraSt(Sheet sh, int r, int c0, CellStyle st, String... titulos) {
        for (int i = 0; i < titulos.length; i++) put(sh, r, c0 + i, titulos[i], st);
        return r + 1;
    }

    // ------------------------------------------------------------------ Hoja 1: limpieza + ARCUSUR

    private void hojaLimpieza(XSSFWorkbook wb, Est e, Params p) {
        XSSFSheet sh = wb.createSheet("Resumen_Limpieza_ARCUSUR");
        anchos(sh, 8);
        int r = 0;
        put(sh, r++, 0, "Resumen de limpieza e integridad de datos · Ing. en Sistemas UMSS (ARCUSUR)", e.titulo);
        put(sh, r++, 0, "Generado el " + LocalDate.now() + ". Solo conteos agregados: no se incluyen datos personales.", e.nota);
        r++;
        put(sh, r++, 0, "1. Registros por origen_dato", e.titulo);
        r = cabecera(sh, r, 0, e, "Encuesta", "EXCEL_HISTORICO", "FORMULARIO_WEB", "Otros", "Total");
        for (Encuesta enc : Encuesta.values()) {
            Map<String, Integer> m = new HashMap<>();
            jdbc.query("SELECT origen_dato, count(*) AS n FROM " + enc.tabla + " GROUP BY origen_dato",
                    rs -> { m.put(rs.getString(1), rs.getInt(2)); });
            int h = m.getOrDefault("EXCEL_HISTORICO", 0), w = m.getOrDefault("FORMULARIO_WEB", 0);
            int tot = m.values().stream().mapToInt(Integer::intValue).sum();
            put(sh, r, 0, enc.nombre, null);
            put(sh, r, 1, h, null); put(sh, r, 2, w, null); put(sh, r, 3, tot - h - w, null); put(sh, r, 4, tot, null);
            r++;
        }
        r++;
        put(sh, r++, 0, "2. Participantes y empresas (tabla protegida: solo conteos)", e.titulo);
        r = cabecera(sh, r, 0, e, "Indicador", "Valor");
        Map<String, Integer> perfil = new TreeMap<>();
        jdbc.query("SELECT tipo_perfil, count(*) FROM datos_contacto_privados GROUP BY tipo_perfil", rs -> { perfil.put(rs.getString(1), rs.getInt(2)); });
        for (var en : perfil.entrySet()) { put(sh, r, 0, "Participantes con perfil " + en.getKey(), null); put(sh, r++, 1, en.getValue(), null); }
        List<String> empresas = jdbc.queryForList("SELECT nombre_empresa FROM datos_contacto_privados WHERE nombre_empresa IS NOT NULL", String.class);
        Set<String> unicas = new HashSet<>();
        for (String emp : empresas) { String k = Sanitizer.companyKey(emp); if (k != null && !k.isBlank()) unicas.add(k); }
        put(sh, r, 0, "Registros con nombre de empresa", null); put(sh, r++, 1, empresas.size(), null);
        put(sh, r, 0, "Empresas únicas (nombre normalizado)", null); put(sh, r++, 1, unicas.size(), null);
        put(sh, r, 0, "Registros que repiten una empresa (válido: varias personas por empresa)", null); put(sh, r++, 1, Math.max(0, empresas.size() - unicas.size()), null);
        r++;

        put(sh, r++, 0, "3. Valores nulos por variable", e.titulo);
        r = cabecera(sh, r, 0, e, "Variable", "Encuesta", "Registros", "Nulos", "% nulos");
        for (Encuesta enc : Encuesta.values()) {
            List<VariableDef> defs = catalogo.todas(enc);
            StringBuilder sql = new StringBuilder("SELECT count(*) AS total");
            for (int i = 0; i < defs.size(); i++) sql.append(", count(\"").append(defs.get(i).columna()).append("\") AS c").append(i);
            Map<String, Object> m = jdbc.queryForMap(sql + " FROM " + enc.tabla);
            int total = ((Number) m.get("total")).intValue();
            for (int i = 0; i < defs.size(); i++) {
                int nulos = total - ((Number) m.get("c" + i)).intValue();
                put(sh, r, 0, defs.get(i).etiqueta(), null); put(sh, r, 1, enc.nombre, null);
                put(sh, r, 2, total, null); put(sh, r, 3, nulos, null); put(sh, r, 4, total == 0 ? 0 : nulos * 100.0 / total, null);
                r++;
            }
        }
        put(sh, r++, 0, "Nota: muchas preguntas son condicionales (solo las ve quien cumple una condición), por eso hay nulos esperados.", e.nota);
        r++;

        put(sh, r++, 0, "4. Valores atípicos detectados (criterio de Tukey 1.5×IQR)", e.titulo);
        r = cabecera(sh, r, 0, e, "Variable", "Encuesta", "n", "Límite inferior", "Límite superior", "Atípicos");
        for (Encuesta enc : Encuesta.values()) {
            for (VariableDef d : catalogo.analizables(enc)) {
                if (d.tipo() != TipoVariable.NUMERICA) continue;
                try {
                    var num = analisis.analizar(enc, d.columna(), "TODOS").numerico();
                    if (num == null) continue;
                    put(sh, r, 0, d.etiqueta(), null); put(sh, r, 1, enc.nombre, null); put(sh, r, 2, num.n(), null);
                    put(sh, r, 3, num.limiteInferior(), null); put(sh, r, 4, num.limiteSuperior(), null);
                    put(sh, r, 5, num.atipicos() == null || num.atipicos().isEmpty() ? "ninguno" : num.atipicos().toString(), null);
                    r++;
                } catch (RuntimeException ex) {
                    put(sh, r, 0, d.etiqueta() + " (no se pudo calcular: " + ex.getMessage() + ")", e.nota); r++;
                }
            }
        }
        r++;

        put(sh, r++, 0, "5. Matriz de articulación ARCUSUR (indicadores reales → ejes)", e.titulo);
        r = cabecera(sh, r, 0, e, "Indicador", "Valor", "Unidad", "n", "Autoevaluación", "Plan de Desarrollo Estratégico", "Red de Egresados");
        for (var f : simulacion.simular(p).arcusur()) {
            put(sh, r, 0, f.indicador(), null); put(sh, r, 1, f.valor(), null); put(sh, r, 2, f.unidad(), null); put(sh, r, 3, f.n(), null);
            put(sh, r, 4, f.autoevaluacion(), null); put(sh, r, 5, f.plan(), null); put(sh, r, 6, f.red(), null);
            r++;
        }
        for (int c = 4; c <= 6; c++) sh.setColumnWidth(c, 9000);
    }

    // ------------------------------------------------------------------ Hoja 2: univariado

    private void hojaUnivariado(XSSFWorkbook wb, Est e) {
        XSSFSheet sh = wb.createSheet("Analisis_Univariado");
        anchos(sh, 16);
        int r = 0;
        put(sh, r++, 0, "Análisis univariado completo", e.titulo);
        put(sh, r++, 0, "Todos los orígenes de datos. Variables de texto libre excluidas.", e.nota);
        r++;
        for (Encuesta enc : Encuesta.values()) {
            put(sh, r++, 0, "ENCUESTA DE " + enc.nombre.toUpperCase(Locale.ROOT), e.titulo);
            for (VariableDef d : catalogo.analizables(enc)) {
                AnalisisService.Resultado res;
                try {
                    res = analisis.analizar(enc, d.columna(), "TODOS");
                } catch (RuntimeException ex) {
                    put(sh, r++, 0, d.etiqueta() + ": no se pudo calcular (" + ex.getMessage() + ")", e.nota);
                    continue;
                }
                put(sh, r, 0, d.etiqueta(), e.titulo);
                put(sh, r++, 1, d.tipo().name(), e.nota);
                int ini = r;
                if (res.numerico() != null) r = numerico(sh, e, r, d, res.numerico());
                else if (res.categorico() != null) r = categorico(sh, e, r, d, res.categorico());
                r = Math.max(r + 1, ini + ALTO_GRAFICO + 1);
            }
            r++;
        }
    }

    private int numerico(XSSFSheet sh, Est e, int r, VariableDef d, Estadistica.Numerico n) {
        final int ini0 = r;
        r = cabecera(sh, r, 0, e, "Estadístico", "Valor");
        Object[][] f = {{"n válido", n.n()}, {"Nulos", n.nulos()}, {"Media", n.media()}, {"Mediana", n.mediana()},
                {"Moda", n.moda() == null || n.moda().isEmpty() ? "—" : n.moda().toString()}, {"Desviación estándar", n.desviacion()},
                {"Varianza", n.varianza()}, {"Mínimo", n.minimo()}, {"Máximo", n.maximo()}, {"Rango", n.rango()}, {"CV (%)", n.cv()},
                {"Q1", n.q1()}, {"Q3", n.q3()}, {"IQR", n.iqr()}, {"Asimetría", n.asimetria()},
                {"Atípicos", n.atipicos() == null || n.atipicos().isEmpty() ? "ninguno" : n.atipicos().toString()}};
        for (Object[] x : f) { put(sh, r, 0, x[0], null); put(sh, r++, 1, x[1], null); }
        r++;
        if (n.intervalos() != null && !n.intervalos().isEmpty()) {
            int cab = r;
            r = cabecera(sh, r, 0, e, "Intervalo", "Frecuencia (fi)", "%");
            int f1 = r;
            for (var iv : n.intervalos()) { put(sh, r, 0, iv.etiqueta(), null); put(sh, r, 1, iv.fi(), null); put(sh, r++, 2, iv.hi(), null); }
            XlsxCharts.barras(sh, "Histograma: " + corto(d.etiqueta(), 50), 0, f1, r - 1, List.of(new Serie(1, cab, "Frecuencia (fi)")), 5, ini0, 14, ini0 + ALTO_GRAFICO, false);
        }
        return r;
    }

    private int categorico(XSSFSheet sh, Est e, int r, VariableDef d, AnalisisService.Categorico c) {
        put(sh, r, 0, "Respuestas válidas: " + c.validos() + " · nulos: " + c.nulos() + (c.multiple() ? " · selección múltiple (% sobre selecciones)" : ""), e.nota);
        r++;
        int cab = r;
        r = cabecera(sh, r, 0, e, "Categoría", "fi", "%", "% acumulado");
        int f1 = r;
        for (var f : c.tabla()) {
            put(sh, r, 0, f.categoria(), null); put(sh, r, 1, f.fi(), null); put(sh, r, 2, f.hi(), null); put(sh, r++, 3, f.hiAcumulada(), null);
        }
        if (r > f1) {
            int f2 = Math.min(r - 1, f1 + 14);
            XlsxCharts.barras(sh, corto(d.etiqueta(), 60), 0, f1, f2, List.of(new Serie(1, cab, "fi")), 6, cab, 15, cab + ALTO_GRAFICO, false);
        }
        return r;
    }

    // ------------------------------------------------------------------ Hoja 3: cruces

    private void hojaCruces(XSSFWorkbook wb, Est e, List<Integer> ids) {
        XSSFSheet sh = wb.createSheet("Cruces_Seleccionados");
        anchos(sh, 20);
        int r = 0;
        put(sh, r++, 0, "Cruces bivariados y multivariados seleccionados", e.titulo);
        put(sh, r++, 0, "Se muestran la tabla cruzada, la prueba de hipótesis y un gráfico del cruce general («Todos»); los segmentos Z/W van sin gráfico.", e.nota);
        r++;
        if (ids.isEmpty()) { put(sh, r, 0, "No se marcó ningún cruce.", e.nota); return; }
        for (CrucesSugeridos.Atajo a : CrucesSugeridos.todos()) {
            if (!ids.contains(a.num())) continue;
            put(sh, r++, 0, "#" + a.num() + " · " + a.titulo() + " (" + a.encuesta() + ")", e.titulo);
            CrucesService.Resultado res;
            try {
                res = cruces.cruzar(new CrucesService.Peticion(a.encuesta(), "TODOS", a.x(), a.y(), a.z(), a.w(), null));
            } catch (RuntimeException ex) {
                put(sh, r++, 0, "No se pudo calcular: " + ex.getMessage(), e.nota);
                r++;
                continue;
            }
            if (a.nota() != null) put(sh, r++, 0, "Nota: " + a.nota(), e.nota);
            for (String adv : res.advertencias()) put(sh, r++, 0, "⚠ " + adv, e.nota);
            boolean primero = true;
            for (Segmento seg : res.segmentos()) {
                put(sh, r, 0, "Segmento: " + seg.nombre() + " — n efectivo = " + seg.nEfectivo() + ", excluidos = " + seg.excluidos(), e.cab);
                r++;
                for (String adv : seg.advertencias()) put(sh, r++, 0, "⚠ " + adv, e.nota);
                r = segmento(sh, e, r, seg, res, primero);
                primero = false;
                r++;
            }
            r++;
        }
    }

    private int segmento(XSSFSheet sh, Est e, int r, Segmento seg, CrucesService.Resultado res, boolean grafico) {
        int inicio = r;
        if (seg.contingencia() != null) {
            var c = seg.contingencia();
            int cab = r;
            put(sh, r, 0, res.x() + " \\ " + res.y(), e.cab);
            for (int j = 0; j < c.columnas().size(); j++) put(sh, r, 1 + j, c.columnas().get(j), e.cab);
            put(sh, r++, 1 + c.columnas().size(), "Total", e.cab);
            int f1 = r;
            for (int i = 0; i < c.filas().size(); i++) {
                put(sh, r, 0, c.filas().get(i), null);
                for (int j = 0; j < c.columnas().size(); j++) put(sh, r, 1 + j, c.obs()[i][j], null);
                put(sh, r++, 1 + c.columnas().size(), c.totFila()[i], null);
            }
            put(sh, r, 0, "Total", e.cab);
            for (int j = 0; j < c.columnas().size(); j++) put(sh, r, 1 + j, c.totCol()[j], null);
            put(sh, r++, 1 + c.columnas().size(), c.total(), null);
            var k = c.chi2();
            if (k != null && k.calculable()) {
                put(sh, r++, 0, String.format(Locale.US, "χ² = %.3f · gl = %d · p = %s · V de Cramér = %.3f (%s) · celdas con esperado < 5: %.1f %%",
                        k.chi2(), k.gl(), k.p() < 0.001 ? "< 0.001" : String.format(Locale.US, "%.4f", k.p()), k.cramerV(), k.fuerza(), k.pctEsperadoBajo()), null);
            } else put(sh, r++, 0, "χ² no calculable en este segmento.", e.nota);
            if (grafico && f1 < r - 1) {
                List<Serie> series = new ArrayList<>();
                for (int j = 0; j < c.columnas().size(); j++) series.add(new Serie(1 + j, cab, c.columnas().get(j)));
                int c1 = c.columnas().size() + 3;
                XlsxCharts.barras(sh, corto(res.x() + " × " + res.y(), 70), 0, f1, r - 3, series, c1, inicio, c1 + 9, inicio + ALTO_GRAFICO, true);
            }
        } else if (seg.grupos() != null) {
            var g = seg.grupos();
            int cab = r;
            r = cabecera(sh, r, 0, e, "Grupo", "n", "Media", "Mediana", "D.E.", "Mín", "Q1", "Q3", "Máx");
            int f1 = r;
            for (var x : g.grupos()) {
                put(sh, r, 0, x.nombre(), null); put(sh, r, 1, x.n(), null); put(sh, r, 2, x.media(), null); put(sh, r, 3, x.mediana(), null);
                put(sh, r, 4, x.desviacion(), null); put(sh, r, 5, x.minimo(), null); put(sh, r, 6, x.q1(), null); put(sh, r, 7, x.q3(), null); put(sh, r++, 8, x.maximo(), null);
            }
            for (var t : java.util.Arrays.asList(g.parametrica(), g.noParametrica())) {
                if (t == null) continue;
                put(sh, r++, 0, String.format(Locale.US, "%s: %s = %.3f, p = %s", t.nombre(), t.estadistico(), t.valor(),
                        t.p() == null ? "—" : (t.p() < 0.001 ? "< 0.001" : String.format(Locale.US, "%.4f", t.p()))), null);
            }
            if (grafico && !g.grupos().isEmpty()) {
                XlsxCharts.barras(sh, corto(g.numEtiqueta() + " por " + g.catEtiqueta(), 70), 0, f1, f1 + g.grupos().size() - 1,
                        List.of(new Serie(2, cab, "Media"), new Serie(3, cab, "Mediana")), 10, inicio, 19, inicio + ALTO_GRAFICO, true);
            }
        } else if (seg.dispersion() != null) {
            var d = seg.dispersion();
            var c = d.correlacion();
            if (c != null && c.pearson() != null) {
                put(sh, r++, 0, String.format(Locale.US, "Pearson r = %.3f (p = %s) · Spearman ρ = %s · R² = %.3f · n = %d", c.pearson(),
                        c.pPearson() == null ? "—" : (c.pPearson() < 0.001 ? "< 0.001" : String.format(Locale.US, "%.4f", c.pPearson())),
                        c.spearman() == null ? "—" : String.format(Locale.US, "%.3f", c.spearman()), c.r2(), c.n()), null);
            }
            int colX = 12, colY = 13, colRX = 15, colRY = 16;
            put(sh, inicio, colX, d.xEtiqueta(), e.cab); put(sh, inicio, colY, "Respuestas", e.cab);
            int f1 = inicio + 1;
            for (int i = 0; i < d.puntos().size(); i++) { put(sh, f1 + i, colX, d.puntos().get(i)[0], null); put(sh, f1 + i, colY, d.puntos().get(i)[1], null); }
            int f2 = f1 + d.puntos().size() - 1;
            int fr1 = -1, fr2 = -1;
            if (d.recta() != null) {
                put(sh, inicio, colRX, d.xEtiqueta(), e.cab); put(sh, inicio, colRY, "Tendencia", e.cab);
                fr1 = inicio + 1; fr2 = inicio + 2;
                put(sh, fr1, colRX, d.recta()[0], null); put(sh, fr1, colRY, d.recta()[1], null);
                put(sh, fr2, colRX, d.recta()[2], null); put(sh, fr2, colRY, d.recta()[3], null);
            }
            if (grafico && f2 >= f1) {
                XlsxCharts.dispersion(sh, corto(d.xEtiqueta() + " vs " + d.yEtiqueta(), 70), d.xEtiqueta(), d.yEtiqueta(), colX, colY, f1, f2,
                        colRX, colRY, fr1, fr2, 0, r + 1, 9, r + 1 + ALTO_GRAFICO);
            }
            r = Math.max(r + 2 + ALTO_GRAFICO, f2 + 2);
        }
        int fin = grafico ? Math.max(r, inicio + ALTO_GRAFICO + 1) : r;
        for (String t : seg.interpretacion()) { put(sh, fin++, 0, t, e.nota); }
        return fin;
    }

    // ------------------------------------------------------------------ Hoja 4: proyección

    private void hojaProyeccion(XSSFWorkbook wb, Est e, Params p) {
        XSSFSheet sh = wb.createSheet("Proyeccion_Futuro");
        anchos(sh, 12);
        var res = simulacion.simular(p);
        int r = 0;
        put(sh, r++, 0, "Proyección a futuro y escenarios (Conservador · Base · Optimista)", e.titulo);
        for (String n : res.notas()) put(sh, r++, 0, n, e.nota);
        r++;
        put(sh, r++, 0, "Supuestos usados", e.titulo);
        Params q = res.params();
        Object[][] sup = {{"Organizaciones empleadoras del entorno", q.universoOrg()}, {"Ingenieros por organización que contrata (al año)", q.ingPorOrg()},
                {"Crecimiento anual de la demanda (%)", q.crecimientoPct()}, {"Probabilidad «alta probabilidad»", q.pAlta()}, {"Probabilidad «según crecimiento/proyectos»", q.pMedia()},
                {"Probabilidad «no prevista»", q.pBaja()}, {"Variación de escenarios (± %)", q.variacionEscenarioPct()}, {"Diferencia de crecimiento entre escenarios (pp)", q.deltaCrecimientoPp()},
                {"Titulados/egresados alcanzables", q.egresadosActivos()}, {"Conversión de interesados a matriculados", q.conversionPosgrado()}, {"Nuevos titulados por año", q.nuevosTituladosAnio()}};
        for (Object[] s : sup) { put(sh, r, 0, s[0], null); put(sh, r++, 1, s[1], null); }
        r++;

        // 1) Demanda
        put(sh, r++, 0, "1. Ingenieros de Sistemas requeridos por los empleadores (n real = " + res.demanda().nEmpleadores() + ")", e.titulo);
        r = serie(sh, e, r, res.demanda().anios(), res.demanda().series(), "Año ", "Ingenieros requeridos por año");
        r += 2;

        // 2) Posgrado
        var pg = res.posgrado();
        put(sh, r++, 0, String.format(Locale.US, "2. Demanda potencial de posgrado FCyT · interés real: %.1f %% de %d titulados con respuesta", pg.pctInteres(), pg.nConRespuesta()), e.titulo);
        int cab = r;
        r = cabecera(sh, r, 0, e, "Área", "n", "% de interesados", "% prefiere UMSS/FCyT", "Conservador", "Base", "Optimista", "FCyT (Base)");
        int f1 = r;
        for (var a : pg.areas()) {
            put(sh, r, 0, a.area(), null); put(sh, r, 1, a.n(), null); put(sh, r, 2, a.pctDeInteresados(), null); put(sh, r, 3, a.pctUmss(), null);
            put(sh, r, 4, a.cohorte().get("Conservador"), null); put(sh, r, 5, a.cohorte().get("Base"), null); put(sh, r, 6, a.cohorte().get("Optimista"), null);
            put(sh, r++, 7, a.cohorteFcyt().get("Base"), null);
        }
        if (r > f1) {
            XlsxCharts.barras(sh, "Cohorte potencial de posgrado por área", 0, f1, r - 1,
                    List.of(new Serie(4, cab, "Conservador"), new Serie(5, cab, "Base"), new Serie(6, cab, "Optimista")), 9, cab, 18, cab + ALTO_GRAFICO, true);
        }
        r = Math.max(r + 1, cab + ALTO_GRAFICO + 1);

        // 3) Red
        var rd = res.red();
        put(sh, r++, 0, String.format(Locale.US, "3. Crecimiento de la red de egresados · aceptación real: %.1f %% (%d de %d) — sin datos personales", rd.pctAcepta(), rd.nAcepta(), rd.nParticipantes()), e.titulo);
        r = serie(sh, e, r, rd.anios(), rd.series(), "Año ", "Miembros proyectados de la red");
    }

    /** Tabla [Año | escenarios…] + gráfico de líneas nativo. Devuelve la fila siguiente (debajo del gráfico). */
    private int serie(XSSFSheet sh, Est e, int r, List<Integer> anios, List<SimulacionService.Serie> series, String pref, String titulo) {
        int cab = r;
        put(sh, r, 0, "Año", e.cab);
        for (int j = 0; j < series.size(); j++) put(sh, r, 1 + j, series.get(j).escenario(), e.cab);
        r++;
        int f1 = r;
        for (int i = 0; i < anios.size(); i++) {
            put(sh, r, 0, pref + anios.get(i), null);
            for (int j = 0; j < series.size(); j++) put(sh, r, 1 + j, series.get(j).valores().get(i), null);
            r++;
        }
        List<Serie> ss = new ArrayList<>();
        for (int j = 0; j < series.size(); j++) ss.add(new Serie(1 + j, cab, series.get(j).escenario()));
        XlsxCharts.lineas(sh, titulo, 0, f1, r - 1, ss, 5, cab, 13, cab + ALTO_GRAFICO);
        return Math.max(r, cab + ALTO_GRAFICO + 1);
    }

    // ------------------------------------------------------------------ Hojas 5 y 6 / CSV: datos limpios

    /** Datos de respuestas sin identificadores que permitan enlazar con la tabla de contacto. Booleanos como Sí/No; Likert como código numérico. */
    public ExportService.Table datosLimpios(Encuesta enc) {
        return jdbc.query("SELECT * FROM " + enc.tabla + " ORDER BY fecha_registro", rs -> {
            ResultSetMetaData md = rs.getMetaData();
            List<String> headers = new ArrayList<>();
            List<Integer> idx = new ArrayList<>();
            for (String lead : List.of("origen_dato", "fecha_registro")) {
                for (int i = 1; i <= md.getColumnCount(); i++) if (md.getColumnLabel(i).equals(lead)) { headers.add(lead); idx.add(i); }
            }
            for (int i = 1; i <= md.getColumnCount(); i++) {
                String l = md.getColumnLabel(i);
                if (!headers.contains(l) && !COLUMNAS_OCULTAS.contains(l)) { headers.add(l); idx.add(i); }
            }
            List<List<Object>> rows = new ArrayList<>();
            while (rs.next()) {
                List<Object> row = new ArrayList<>();
                for (int i : idx) {
                    Object v = rs.getObject(i);
                    if (v == null) v = "";
                    else if (v instanceof Boolean b) v = b ? "Sí" : "No";
                    else if (v instanceof java.sql.Timestamp ts) v = ts.toLocalDateTime().format(FMT);
                    else if (v instanceof BigDecimal bd) v = bd.stripTrailingZeros().scale() < 0 ? bd.setScale(0) : bd.stripTrailingZeros();
                    else if (v instanceof UUID u) v = u.toString();
                    row.add(v);
                }
                rows.add(row);
            }
            return new ExportService.Table("datos_" + enc.slug + "_limpios", headers, rows, Set.of());
        });
    }

    private void hojaDatos(XSSFWorkbook wb, Est e, String nombre, ExportService.Table t) {
        Sheet sh = wb.createSheet(nombre);
        for (int c = 0; c < t.headers().size(); c++) put(sh, 0, c, t.headers().get(c), e.cab);
        int r = 1;
        for (List<Object> row : t.rows()) {
            for (int c = 0; c < row.size(); c++) {
                Object v = row.get(c);
                put(sh, r, c, v instanceof String s && s.isEmpty() ? null : v, null);
            }
            r++;
        }
        sh.createFreezePane(0, 1);
    }

    public byte[] csv(Encuesta enc) {
        return export.csv(datosLimpios(enc));
    }
}
