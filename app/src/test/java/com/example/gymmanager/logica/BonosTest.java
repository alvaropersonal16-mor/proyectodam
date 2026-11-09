package com.example.gymmanager.logica;

import com.example.gymmanager.modelo.Bono;
import com.example.gymmanager.modelo.TipoBono;
import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.*;

public class BonosTest {
    @Test public void ultimoDiaValidoRestaUnDiaSinCambiarElFinGuardado() {
        Bono bono = GestorBonos.crearBono(1, TipoBono.DIEZ_DIAS, LocalDate.of(2026, 10, 1), 1000);
        assertEquals(LocalDate.of(2026, 10, 10), GestorBonos.calcularUltimoDiaValido(bono));
        assertEquals("2026-10-11", bono.getFechaFin());
    }

    @Test public void ultimoDiaValidoRespetaBisiestosYCambioDeAnio() {
        Bono bisiesto = GestorBonos.crearBono(1, TipoBono.MENSUAL, LocalDate.of(2028, 2, 1), 1000);
        assertEquals(LocalDate.of(2028, 2, 29), GestorBonos.calcularUltimoDiaValido(bisiesto));
        Bono finAnio = GestorBonos.crearBono(1, TipoBono.ANUAL, LocalDate.of(2026, 1, 1), 1000);
        assertEquals(LocalDate.of(2026, 12, 31), GestorBonos.calcularUltimoDiaValido(finAnio));
    }
    @Test public void diezDiasCruzanMesYAnio() {
        assertEquals(LocalDate.of(2027, 1, 5), TipoBono.DIEZ_DIAS.calcularFin(LocalDate.of(2026, 12, 26)));
    }

    @Test public void mensualAjustaFinalDeMesYAnioBisiesto() {
        assertEquals(LocalDate.of(2027, 2, 28), TipoBono.MENSUAL.calcularFin(LocalDate.of(2027, 1, 31)));
        assertEquals(LocalDate.of(2028, 2, 29), TipoBono.MENSUAL.calcularFin(LocalDate.of(2028, 1, 31)));
    }

    @Test public void trimestralSumaMesesYAnualAjusta29DeFebrero() {
        assertEquals(LocalDate.of(2027, 2, 28), TipoBono.TRIMESTRAL.calcularFin(LocalDate.of(2026, 11, 30)));
        assertEquals(LocalDate.of(2029, 2, 28), TipoBono.ANUAL.calcularFin(LocalDate.of(2028, 2, 29)));
    }

    @Test public void renovacionAnticipadaContinuaEnFinExclusivo() {
        Bono anterior = GestorBonos.crearBono(1, TipoBono.MENSUAL, LocalDate.of(2026, 1, 31), 1000);
        assertEquals(LocalDate.of(2026, 2, 28), GestorBonos.calcularInicioRenovacion(anterior, LocalDate.of(2026, 2, 10)));
        assertEquals(LocalDate.of(2026, 2, 28), GestorBonos.calcularInicioRenovacion(anterior, LocalDate.of(2026, 2, 28)));
    }

    @Test public void renovacionCaducadaEmpiezaEnFechaIndicada() {
        Bono anterior = GestorBonos.crearBono(1, TipoBono.DIEZ_DIAS, LocalDate.of(2026, 1, 1), 0);
        assertEquals(LocalDate.of(2026, 2, 1), GestorBonos.calcularInicioRenovacion(anterior, LocalDate.of(2026, 2, 1)));
    }

    @Test public void conservaCentimosLongSinRedondear() {
        long importe = (long) Integer.MAX_VALUE + 123;
        Bono bono = GestorBonos.crearBono(42, TipoBono.ANUAL, LocalDate.of(2026, 10, 28), importe);
        assertEquals(importe, bono.getImportePagadoCentimos());
        assertEquals("2027-10-28", bono.getFechaFin());
    }

    @Test public void rechazaDatosInvalidos() {
        LocalDate fecha = LocalDate.of(2026, 10, 28);
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.crearBono(0, TipoBono.MENSUAL, fecha, 1));
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.crearBono(1, null, fecha, 1));
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.crearBono(1, TipoBono.MENSUAL, null, 1));
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.crearBono(1, TipoBono.MENSUAL, fecha, -1));
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.crearBono(1, TipoBono.ANUAL, LocalDate.of(9999, 1, 1), 1));
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.crearBono(1, TipoBono.MENSUAL, LocalDate.of(0, 1, 1), 1));
    }
}
