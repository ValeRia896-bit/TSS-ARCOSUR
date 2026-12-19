package bo.umss.encuestas.publico.service;

import bo.umss.encuestas.publico.survey.Survey;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSetMetaData;
import java.sql.Types;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class ExportService {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public record Table(String name, List<String> headers, List<List<Object>> rows, Set<Integer> numericCols) {}

    private final JdbcTemplate jdbc;

    public ExportService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    /** Respuestas anónimas listas para Pandas: id_participante, tipo_perfil, origen_dato, fecha_registro y luego las preguntas. */
    public Table anonima(Survey s) {
        String t = DbMap.table(s.code());
        return query(s.code(), "SELECT r.*, c.tipo_perfil FROM " + t + " r JOIN datos_contacto_privados c USING (id_participante) ORDER BY r.fecha_registro",
            List.of("id_participante", "tipo_perfil", "origen_dato", "fecha_registro"), Set.of("id_respuesta"));
    }

    public Table contacto() {
        return query("contacto_privado",
            "SELECT id_participante, tipo_perfil, origen_dato, acepta_red_contactos, correo, telefono_whatsapp, linkedin_url, nombre_empresa, "
          + "empresa_repetida, fecha_registro FROM datos_contacto_privados "
          + "WHERE correo IS NOT NULL OR telefono_whatsapp IS NOT NULL OR linkedin_url IS NOT NULL OR nombre_empresa IS NOT NULL ORDER BY fecha_registro",
            List.of(), Set.of());
    }

    public Map<String, Long> stats() {
        Map<String, Long> m = new LinkedHashMap<>();
        m.put("titulados", count("SELECT count(*) FROM respuestas_titulados"));
        m.put("empleadores", count("SELECT count(*) FROM respuestas_empleadores"));
        m.put("ambos", count("SELECT count(*) FROM datos_contacto_privados WHERE tipo_perfil = 'Ambos'"));
        m.put("contactos", count("SELECT count(*) FROM datos_contacto_privados WHERE correo IS NOT NULL OR telefono_whatsapp IS NOT NULL OR linkedin_url IS NOT NULL"));
        return m;
    }
    private long count(String sql) { Long n = jdbc.queryForObject(sql, Long.class); return n == null ? 0 : n; }

    private Table query(String name, String sql, List<String> lead, Set<String> skip) {
        return jdbc.query(sql, rs -> {
            ResultSetMetaData md = rs.getMetaData();
            List<String> labels = new ArrayList<>(); Map<String, Integer> idx = new HashMap<>(); Map<String, Integer> types = new HashMap<>();
            for (int i = 1; i <= md.getColumnCount(); i++) {
                String l = md.getColumnLabel(i); labels.add(l); idx.put(l, i); types.put(l, md.getColumnType(i));
            }
            List<String> headers = new ArrayList<>(lead.stream().filter(idx::containsKey).toList());
            labels.stream().filter(l -> !headers.contains(l) && !skip.contains(l)).forEach(headers::add);
            Set<Integer> numeric = new HashSet<>();
            for (int c = 0; c < headers.size(); c++) {
                int ty = types.get(headers.get(c));
                if (ty == Types.SMALLINT || ty == Types.INTEGER || ty == Types.BIGINT || ty == Types.NUMERIC || ty == Types.DECIMAL) numeric.add(c);
            }
            List<List<Object>> rows = new ArrayList<>();
            while (rs.next()) {
                List<Object> row = new ArrayList<>();
                for (String h : headers) {
                    int i = idx.get(h);
                    Object v = rs.getObject(i);
                    if (v == null) v = "";
                    else if (v instanceof java.sql.Timestamp ts) v = ts.toLocalDateTime().format(FMT);
                    else if (v instanceof BigDecimal bd) v = bd.stripTrailingZeros().scale() < 0 ? bd.setScale(0) : bd.stripTrailingZeros();
                    else if (v instanceof UUID u) v = u.toString();
                    row.add(v);
                }
                rows.add(row);
            }
            return new Table(name, headers, rows, numeric);
        });
    }

    // ---- CSV (UTF-8 con BOM para que Excel respete las tildes)
    public byte[] csv(Table t) {
        StringBuilder sb = new StringBuilder("\uFEFF");
        sb.append(String.join(",", t.headers())).append("\r\n");
        for (List<Object> row : t.rows()) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(csvCell(String.valueOf(row.get(i))));
            }
            sb.append("\r\n");
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String csvCell(String v) {
        if (v.contains(",") || v.contains("\"") || v.contains("\n") || v.contains("\r")) return "\"" + v.replace("\"", "\"\"") + "\"";
        return v;
    }

    // ---- XLSX: una hoja por tabla
    public byte[] xlsx(List<Table> tables) {
        try (Workbook wb = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            CellStyle head = wb.createCellStyle();
            Font bold = wb.createFont(); bold.setBold(true); head.setFont(bold);
            for (Table t : tables) {
                Sheet sh = wb.createSheet(t.name());
                Row hr = sh.createRow(0);
                for (int c = 0; c < t.headers().size(); c++) { Cell cell = hr.createCell(c); cell.setCellValue(t.headers().get(c)); cell.setCellStyle(head); }
                int r = 1;
                for (List<Object> row : t.rows()) {
                    Row xr = sh.createRow(r++);
                    for (int c = 0; c < row.size(); c++) {
                        Object v = row.get(c); Cell cell = xr.createCell(c);
                        if (v instanceof Number n && t.numericCols().contains(c)) cell.setCellValue(n.doubleValue());
                        else if (v instanceof Boolean b) cell.setCellValue(b);
                        else cell.setCellValue(String.valueOf(v));
                    }
                }
                sh.createFreezePane(0, 1);
                for (int c = 0; c < Math.min(t.headers().size(), 12); c++) sh.setColumnWidth(c, 5200);
            }
            wb.write(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("No se pudo generar el Excel", e);
        }
    }
}
