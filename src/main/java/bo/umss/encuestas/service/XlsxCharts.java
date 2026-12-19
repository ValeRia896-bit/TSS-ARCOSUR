package bo.umss.encuestas.service;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.CellReference;
import org.apache.poi.xddf.usermodel.XDDFLineProperties;
import org.apache.poi.xddf.usermodel.XDDFNoFillProperties;
import org.apache.poi.xddf.usermodel.chart.*;
import org.apache.poi.xssf.usermodel.XSSFChart;
import org.apache.poi.xssf.usermodel.XSSFClientAnchor;
import org.apache.poi.xssf.usermodel.XSSFDrawing;
import org.apache.poi.xssf.usermodel.XSSFSheet;

import java.util.List;

/** Gráficos NATIVOS de Excel (Apache POI XDDF) a partir de rangos de celdas ya escritos en la hoja. */
final class XlsxCharts {

    private XlsxCharts() {}

    /** Una serie = columna de valores con su título en la celda (filaTitulo, col). */
    record Serie(int col, int filaTitulo, String titulo) {}

    private static XSSFChart crear(XSSFSheet sh, String titulo, int c1, int r1, int c2, int r2) {
        XSSFDrawing d = sh.createDrawingPatriarch();
        XSSFClientAnchor a = d.createAnchor(0, 0, 0, 0, c1, r1, c2, r2);
        XSSFChart ch = d.createChart(a);
        ch.setTitleText(titulo);
        ch.setTitleOverlay(false);
        return ch;
    }

    private static CellReference ref(Sheet sh, int fila, int col) {
        return new CellReference(sh.getSheetName(), fila, col, true, true);
    }

    /**
     * Barras (columnas agrupadas). Categorías en (colCat, f1..f2) como TEXTO; cada serie en su columna con datos en f1..f2.
     */
    static void barras(XSSFSheet sh, String titulo, int colCat, int f1, int f2, List<Serie> series, int c1, int r1, int c2, int r2, boolean leyenda) {
        XSSFChart ch = crear(sh, titulo, c1, r1, c2, r2);
        if (leyenda) ch.getOrAddLegend().setPosition(LegendPosition.BOTTOM);
        XDDFCategoryAxis x = ch.createCategoryAxis(AxisPosition.BOTTOM);
        XDDFValueAxis y = ch.createValueAxis(AxisPosition.LEFT);
        y.setCrosses(AxisCrosses.AUTO_ZERO);
        XDDFDataSource<String> cats = XDDFDataSourcesFactory.fromStringCellRange(sh, new CellRangeAddress(f1, f2, colCat, colCat));
        XDDFBarChartData data = (XDDFBarChartData) ch.createData(ChartTypes.BAR, x, y);
        data.setBarDirection(BarDirection.COL);
        for (Serie s : series) {
            XDDFNumericalDataSource<Double> v = XDDFDataSourcesFactory.fromNumericCellRange(sh, new CellRangeAddress(f1, f2, s.col(), s.col()));
            XDDFChartData.Series se = data.addSeries(cats, v);
            se.setTitle(s.titulo(), ref(sh, s.filaTitulo(), s.col()));
        }
        ch.plot(data);
    }

    /** Líneas con marcadores (una serie por escenario). */
    static void lineas(XSSFSheet sh, String titulo, int colCat, int f1, int f2, List<Serie> series, int c1, int r1, int c2, int r2) {
        XSSFChart ch = crear(sh, titulo, c1, r1, c2, r2);
        ch.getOrAddLegend().setPosition(LegendPosition.BOTTOM);
        XDDFCategoryAxis x = ch.createCategoryAxis(AxisPosition.BOTTOM);
        XDDFValueAxis y = ch.createValueAxis(AxisPosition.LEFT);
        y.setCrosses(AxisCrosses.AUTO_ZERO);
        XDDFDataSource<String> cats = XDDFDataSourcesFactory.fromStringCellRange(sh, new CellRangeAddress(f1, f2, colCat, colCat));
        XDDFLineChartData data = (XDDFLineChartData) ch.createData(ChartTypes.LINE, x, y);
        for (Serie s : series) {
            XDDFNumericalDataSource<Double> v = XDDFDataSourcesFactory.fromNumericCellRange(sh, new CellRangeAddress(f1, f2, s.col(), s.col()));
            XDDFLineChartData.Series se = (XDDFLineChartData.Series) data.addSeries(cats, v);
            se.setTitle(s.titulo(), ref(sh, s.filaTitulo(), s.col()));
            se.setSmooth(false);
            se.setMarkerStyle(MarkerStyle.CIRCLE);
        }
        ch.plot(data);
    }

    /** Dispersión (el encabezado de cada serie debe estar en la fila anterior a sus datos): puntos (colX, colY en f1..f2) y, si fRecta1 >= 0, una recta de tendencia (2 puntos en fRecta1..fRecta2). */
    static void dispersion(XSSFSheet sh, String titulo, String ejeX, String ejeY, int colX, int colY, int f1, int f2,
                           int colRX, int colRY, int fRecta1, int fRecta2, int c1, int r1, int c2, int r2) {
        XSSFChart ch = crear(sh, titulo, c1, r1, c2, r2);
        ch.getOrAddLegend().setPosition(LegendPosition.BOTTOM);
        XDDFValueAxis x = ch.createValueAxis(AxisPosition.BOTTOM);
        x.setTitle(ejeX);
        XDDFValueAxis y = ch.createValueAxis(AxisPosition.LEFT);
        y.setTitle(ejeY);
        y.setCrosses(AxisCrosses.AUTO_ZERO);
        XDDFScatterChartData data = (XDDFScatterChartData) ch.createData(ChartTypes.SCATTER, x, y);
        XDDFNumericalDataSource<Double> xs = XDDFDataSourcesFactory.fromNumericCellRange(sh, new CellRangeAddress(f1, f2, colX, colX));
        XDDFNumericalDataSource<Double> ys = XDDFDataSourcesFactory.fromNumericCellRange(sh, new CellRangeAddress(f1, f2, colY, colY));
        XDDFScatterChartData.Series pts = (XDDFScatterChartData.Series) data.addSeries(xs, ys);
        pts.setTitle("Respuestas", ref(sh, f1 - 1, colY)); // la celda de encabezado (f1-1, colY) debe contener «Respuestas»
        pts.setMarkerStyle(MarkerStyle.CIRCLE);
        pts.setMarkerSize((short) 6);
        pts.setSmooth(false);
        XDDFLineProperties sinLinea = new XDDFLineProperties();
        sinLinea.setFillProperties(new XDDFNoFillProperties());
        pts.setLineProperties(sinLinea);
        if (fRecta1 >= 0) {
            XDDFNumericalDataSource<Double> rx = XDDFDataSourcesFactory.fromNumericCellRange(sh, new CellRangeAddress(fRecta1, fRecta2, colRX, colRX));
            XDDFNumericalDataSource<Double> ry = XDDFDataSourcesFactory.fromNumericCellRange(sh, new CellRangeAddress(fRecta1, fRecta2, colRY, colRY));
            XDDFScatterChartData.Series rec = (XDDFScatterChartData.Series) data.addSeries(rx, ry);
            rec.setTitle("Tendencia", ref(sh, fRecta1 - 1, colRY)); // encabezado (fRecta1-1, colRY) = «Tendencia»
            rec.setSmooth(false);
            rec.setMarkerStyle(MarkerStyle.NONE);
        }
        ch.plot(data);
    }
}
