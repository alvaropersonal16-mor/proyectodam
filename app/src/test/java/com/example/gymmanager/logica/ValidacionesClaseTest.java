package com.example.gymmanager.logica;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ValidacionesClaseTest {

    @Test
    public void rechazaNombreNuloVacioOSoloEspacios() {
        assertFalse(ValidacionesClase.nombreValido(null));
        assertFalse(ValidacionesClase.nombreValido(""));
        assertFalse(ValidacionesClase.nombreValido("   "));
        assertFalse(ValidacionesClase.nombreValido("\t\n"));
    }

    @Test
    public void aceptaNombreConContenido() {
        assertTrue(ValidacionesClase.nombreValido("Yoga"));
        assertTrue(ValidacionesClase.nombreValido("  Pilates  "));
    }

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

    // ----- Clase finalizada (hora de referencia fija: 15/10/2026 12:00) -----

    private static long momento(int dia, int mes, int anio, int hora, int minuto) {
        java.util.Calendar calendario = java.util.Calendar.getInstance();
        calendario.clear();
        calendario.set(anio, mes - 1, dia, hora, minuto);
        return calendario.getTimeInMillis();
    }

    private static final long AHORA = momento(15, 10, 2026, 12, 0);

    @Test
    public void claseDeAyerEstaFinalizada() {
        assertTrue(ValidacionesClase.estaFinalizada("14/10/2026", "18:00", AHORA));
    }

    @Test
    public void claseDeHoyConHoraAnteriorEstaFinalizada() {
        assertTrue(ValidacionesClase.estaFinalizada("15/10/2026", "09:00", AHORA));
    }

    @Test
    public void claseDeHoyConHoraPosteriorNoEstaFinalizada() {
        assertFalse(ValidacionesClase.estaFinalizada("15/10/2026", "18:30", AHORA));
    }

    @Test
    public void claseQueEmpiezaExactamenteAhoraYaHaComenzado() {
        assertTrue(ValidacionesClase.estaFinalizada("15/10/2026", "12:00", AHORA));
    }

    @Test
    public void claseUnMinutoDespuesNoEstaFinalizada() {
        assertFalse(ValidacionesClase.estaFinalizada("15/10/2026", "12:01", AHORA));
    }

    @Test
    public void claseDeManianaNoEstaFinalizada() {
        assertFalse(ValidacionesClase.estaFinalizada("16/10/2026", "08:00", AHORA));
    }

    @Test
    public void claseDeHaceUnAnioEstaFinalizada() {
        assertTrue(ValidacionesClase.estaFinalizada("15/10/2025", "12:00", AHORA));
    }

    @Test
    public void datosInvalidosNoBloqueanNada() {
        assertFalse(ValidacionesClase.estaFinalizada("31/02/2026", "10:00", AHORA));
        assertFalse(ValidacionesClase.estaFinalizada("15/10/2026", "25:00", AHORA));
    }

    // ----- Fechas y horas inválidas (nunca se interpretan como una clase futura) -----

    @Test
    public void rechazaFechasImposibles() {
        assertFalse(ValidacionesClase.fechaHoraValidas("31/02/2027", "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("29/02/2027", "10:00")); // 2027 no es bisiesto
        assertFalse(ValidacionesClase.fechaHoraValidas("00/10/2027", "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("15/13/2027", "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("32/01/2027", "10:00"));
    }

    @Test
    public void rechazaHorasInvalidas() {
        assertFalse(ValidacionesClase.fechaHoraValidas("15/10/2027", "24:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("15/10/2027", "12:60"));
        assertFalse(ValidacionesClase.fechaHoraValidas("15/10/2027", "9:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("15/10/2027", "10:00:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("15/10/2027", "mañana"));
    }

    @Test
    public void rechazaFormatosIncorrectos() {
        assertFalse(ValidacionesClase.fechaHoraValidas("2027-10-15", "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("15-10-2027", "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("15/10/27", "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("5/1/2027", "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("15/10/2027x", "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas(" 15/10/2027", "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("", ""));
        assertFalse(ValidacionesClase.fechaHoraValidas(null, "10:00"));
        assertFalse(ValidacionesClase.fechaHoraValidas("15/10/2027", null));
    }

    @Test
    public void aceptaFechaYHoraCorrectas() {
        assertTrue(ValidacionesClase.fechaHoraValidas("29/02/2028", "23:59"));
        assertTrue(ValidacionesClase.fechaHoraValidas("01/01/2027", "00:00"));
    }

    @Test
    public void unaFechaOHoraInvalidaNuncaAdmiteCambios() {
        assertFalse(ValidacionesClase.admiteCambios("31/02/2027", "10:00", AHORA));
        assertFalse(ValidacionesClase.admiteCambios("20/11/2027", "25:00", AHORA));
        assertFalse(ValidacionesClase.admiteCambios("2027-11-20", "10:00", AHORA));
        assertFalse(ValidacionesClase.admiteCambios(null, null, AHORA));
    }

    @Test
    public void soloUnaClaseFuturaValidaAdmiteCambios() {
        assertTrue(ValidacionesClase.admiteCambios("15/10/2026", "18:30", AHORA));
        assertTrue(ValidacionesClase.admiteCambios("16/10/2026", "08:00", AHORA));
        assertFalse(ValidacionesClase.admiteCambios("15/10/2026", "12:00", AHORA)); // justo ahora
        assertFalse(ValidacionesClase.admiteCambios("14/10/2026", "18:00", AHORA));
    }

    @Test
    public void unaFechaInvalidaNoSeMarcaComoFinalizada() {
        // No es una clase terminada sino un dato incorrecto (y tampoco permite reservar ni cancelar).
        assertFalse(ValidacionesClase.estaFinalizada("31/02/2026", "10:00", AHORA));
        assertFalse(ValidacionesClase.estaFinalizada(null, "10:00", AHORA));
    }
}
