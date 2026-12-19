package bo.umss.encuestas;

import bo.umss.encuestas.service.*;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LogicaTest {

    @Test
    void parseaAniosYMeses() {
        assertEquals(1.0, NumeroParser.parsear("1 año", NumeroParser.Unidad.ANIOS).valor());
        assertEquals(0.5, NumeroParser.parsear("6 meses", NumeroParser.Unidad.ANIOS).valor());
        assertEquals(12.0, NumeroParser.parsear("1 año", NumeroParser.Unidad.MESES).valor());
        assertNull(NumeroParser.parsear("Vjbk", NumeroParser.Unidad.ANIOS).valor());
    }

    @Test
    void detectaRelleno() {
        for (String s : List.of(".", "-", "X", "N/a")) assertTrue(TextCleaner.esRelleno(s), s);
        assertFalse(TextCleaner.esRelleno("Ingeniería de software"));
    }

    @Test
    void estadisticaBasica() {
        var s = Estadistica.numerico(List.of(2.0, 4.0, 4.0, 4.0, 5.0, 5.0, 7.0, 9.0), 1);
        assertEquals(5.0, s.media());
        assertEquals(4.5, s.mediana());
        assertEquals(Math.sqrt(32.0 / 7), s.desviacion(), 1e-3);
        assertEquals(1, s.nulos());
    }

    @Test
    void multipleRespetaParentesis() {
        assertEquals(2, TextCleaner.dividirMultiple("Técnico (a, b, c), Analista (x, y)").size());
    }
}
