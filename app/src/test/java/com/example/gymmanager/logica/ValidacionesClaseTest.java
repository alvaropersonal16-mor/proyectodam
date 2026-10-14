package com.example.gymmanager.logica;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ValidacionesClaseTest {

    @Test
    public void rechazaFechaQueNoExiste() {
        assertFalse(ValidacionesClase.fechaValida("31/02/2026"));
    }

    @Test
    public void aceptaVeintinueveDeFebreroEnAnioBisiesto() {
        assertTrue(ValidacionesClase.fechaValida("29/02/2028"));
    }

    @Test
    public void rechazaFechaSinDosDigitos() {
        assertFalse(ValidacionesClase.fechaValida("1/1/2026"));
    }

    @Test
    public void rechazaHoraVeinticuatro() {
        assertFalse(ValidacionesClase.horaValida("24:00"));
    }

    @Test
    public void aceptaUltimaHoraDelDia() {
        assertTrue(ValidacionesClase.horaValida("23:59"));
    }

    @Test
    public void rechazaCapacidadCeroONegativa() {
        assertFalse(ValidacionesClase.capacidadValida(0));
        assertFalse(ValidacionesClase.capacidadValida(-1));
    }

    @Test
    public void aceptaCapacidadPositiva() {
        assertTrue(ValidacionesClase.capacidadValida(1));
    }
}
