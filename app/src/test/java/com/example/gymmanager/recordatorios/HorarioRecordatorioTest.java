package com.example.gymmanager.recordatorios;

import com.example.gymmanager.logica.ValidacionesClase;

import org.junit.Test;

import java.util.TimeZone;

import static org.junit.Assert.*;

public class HorarioRecordatorioTest {

    private long instante(String fecha, String hora) {
        return ValidacionesClase.inicioEnMillis(fecha, hora);
    }

    @Test
    public void pilatesALas19SeRecuerdaALas17() {
        assertEquals(Long.valueOf(instante("21/10/2026", "17:00")),
                HorarioRecordatorio.momentoAviso("21/10/2026", "19:00"));
    }

    @Test
    public void puedeProgramarseConMasDeDosHoras() {
        assertTrue(HorarioRecordatorio.sePuedeProgramar("21/10/2026", "19:00",
                instante("21/10/2026", "16:59")));
    }

    @Test
    public void noProgramaEnElLimiteNiConMenosDeDosHorasNiPasadas() {
        long aviso = instante("21/10/2026", "17:00");
        assertFalse(HorarioRecordatorio.sePuedeProgramar("21/10/2026", "19:00", aviso));
        assertFalse(HorarioRecordatorio.sePuedeProgramar("21/10/2026", "19:00", aviso + 1));
        assertFalse(HorarioRecordatorio.sePuedeProgramar("21/10/2026", "19:00", aviso + 3 * 3600000L));
    }

    @Test
    public void noAceptaDatosInvalidos() {
        assertNull(HorarioRecordatorio.momentoAviso("31/02/2026", "19:00"));
        assertNull(HorarioRecordatorio.momentoAviso("21/10/2026", "25:00"));
        assertNull(HorarioRecordatorio.momentoAviso(null, null));
        assertFalse(HorarioRecordatorio.sePuedeMostrar("31/02/2026", "19:00", 0, 0));
    }

    @Test
    public void admiteRetrasoAntesDelInicioPeroNoAvisoPrematuroNiClaseComenzada() {
        long inicio = instante("21/10/2026", "19:00");
        long aviso = inicio - HorarioRecordatorio.DOS_HORAS;
        assertFalse(HorarioRecordatorio.sePuedeMostrar("21/10/2026", "19:00", inicio, aviso - 1));
        assertTrue(HorarioRecordatorio.sePuedeMostrar("21/10/2026", "19:00", inicio, aviso));
        assertTrue(HorarioRecordatorio.sePuedeMostrar("21/10/2026", "19:00", inicio, aviso + 600000));
        assertFalse(HorarioRecordatorio.sePuedeMostrar("21/10/2026", "19:00", inicio, inicio));
        assertFalse(HorarioRecordatorio.sePuedeMostrar("21/10/2026", "19:00", inicio, inicio + 1));
    }

    @Test
    public void unaAlarmaDelHorarioAnteriorNoSirveParaElNuevo() {
        long anterior = instante("21/10/2026", "19:00");
        assertFalse(HorarioRecordatorio.sePuedeMostrar("22/10/2026", "19:00", anterior,
                instante("22/10/2026", "17:00")));
    }

    @Test
    public void elAvisoPuedeSerElDiaAnterior() {
        assertEquals(Long.valueOf(instante("20/10/2026", "23:00")),
                HorarioRecordatorio.momentoAviso("21/10/2026", "01:00"));
    }

    @Test
    public void cambioDeZonaReinterpretaLaHoraLocalSinCambiarElRelojDelDispositivo() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            long utc = HorarioRecordatorio.momentoAviso("21/10/2026", "19:00");
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Madrid"));
            long madrid = HorarioRecordatorio.momentoAviso("21/10/2026", "19:00");
            assertEquals(2 * 3600000L, utc - madrid);
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    public void respetaElCambioDeHorarioDeVerano() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Madrid"));
            long inicio = instante("25/10/2026", "03:30");
            assertEquals(Long.valueOf(inicio - HorarioRecordatorio.DOS_HORAS),
                    HorarioRecordatorio.momentoAviso("25/10/2026", "03:30"));
            assertNull(HorarioRecordatorio.momentoAviso("29/03/2026", "02:30"));
        } finally {
            TimeZone.setDefault(original);
        }
    }
}
