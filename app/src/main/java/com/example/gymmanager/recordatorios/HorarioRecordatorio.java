package com.example.gymmanager.recordatorios;

import com.example.gymmanager.logica.ValidacionesClase;

// Cálculo sin Android: usa la misma interpretación de fechas que las reservas.
public final class HorarioRecordatorio {

    public static final long DOS_HORAS = 2 * 60 * 60 * 1000L;

    private HorarioRecordatorio() {
    }

    public static Long momentoAviso(String fecha, String hora) {
        Long inicio = ValidacionesClase.inicioEnMillis(fecha, hora);
        return inicio == null ? null : inicio - DOS_HORAS;
    }

    // No se programa para ahora ni para el pasado, aunque la clase aún permita reservar.
    public static boolean sePuedeProgramar(String fecha, String hora, long ahora) {
        Long aviso = momentoAviso(fecha, hora);
        return aviso != null && aviso > ahora;
    }

    // Una alarma inexacta puede llegar tarde. Nunca se muestra antes del aviso ni desde el inicio.
    public static boolean sePuedeMostrar(String fecha, String hora, long inicioEsperado,
                                          long ahora) {
        Long inicio = ValidacionesClase.inicioEnMillis(fecha, hora);
        return inicio != null && inicio == inicioEsperado
                && ahora >= inicio - DOS_HORAS && ahora < inicio;
    }
}
