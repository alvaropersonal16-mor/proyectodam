package com.example.gymmanager.logica;

import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.*;

public class ValidacionesBonoTest {
    @Test public void convierteEurosExactamenteConComaOPunto() {
        assertEquals(3050L, ValidacionesBono.convertirEurosACentimos("30,50"));
        assertEquals(3050L, ValidacionesBono.convertirEurosACentimos("30.50"));
        assertEquals(10L, ValidacionesBono.convertirEurosACentimos("0,1"));
        assertEquals(29L, ValidacionesBono.convertirEurosACentimos("0.29"));
        assertEquals(3000L, ValidacionesBono.convertirEurosACentimos(" 30 "));
        assertEquals(0L, ValidacionesBono.convertirEurosACentimos("0,00"));
    }

    @Test public void aceptaLimiteLongSinPerderCentimos() {
        assertEquals(Long.MAX_VALUE, ValidacionesBono.convertirEurosACentimos("92233720368547758,07"));
        assertEquals("92233720368547758,07", ValidacionesBono.formatearEuros(Long.MAX_VALUE));
        assertEquals("30,50", ValidacionesBono.formatearEuros(3050));
        assertEquals("0,00", ValidacionesBono.formatearEuros(0));
    }

    @Test public void rechazaNegativosRedondeosMilesNotacionYDesbordamiento() {
        for (String texto : new String[]{"", " ", "-1", "+1", "1.001", "1,001", "1.000,50",
                "1,000.50", "1e3", "NaN", "Infinity", "30€", ".50", "1,", "1 000", "92233720368547758.08"}) {
            assertThrows(texto, IllegalArgumentException.class, () -> ValidacionesBono.convertirEurosACentimos(texto));
        }
        assertThrows(IllegalArgumentException.class, () -> ValidacionesBono.convertirEurosACentimos(null));
    }

    @Test public void fechaEstrictaAdmiteBisiestosYPresentaFormatoLocal() {
        LocalDate fecha = LocalDate.of(2028, 2, 29);
        assertEquals(fecha, ValidacionesBono.leerFecha("29/02/2028"));
        assertEquals("29/02/2028", ValidacionesBono.formatearFecha(fecha));
    }

    @Test public void rechazaFechasInexistentesYFormatosIncorrectos() {
        for (String texto : new String[]{"", "31/04/2026", "29/02/2027", "01/01/0000", "1/1/2026", "2026-01-01", "01/13/2026"}) {
            assertThrows(texto, RuntimeException.class, () -> ValidacionesBono.leerFecha(texto));
        }
        assertThrows(IllegalArgumentException.class, () -> ValidacionesBono.leerFecha(null));
    }
}
