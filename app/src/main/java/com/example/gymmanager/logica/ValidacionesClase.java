package com.example.gymmanager.logica;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;

// Reglas de validación de los datos de una clase. No usa vistas ni Android,
// por lo que se puede probar con JUnit.
public final class ValidacionesClase {

    private ValidacionesClase() {
    }

    // Fecha real con formato dd/MM/yyyy.
    public static boolean fechaValida(String fecha) {
        if (!fecha.matches("[0-9]{2}/[0-9]{2}/[0-9]{4}")) {
            return false;
        }
        SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yyyy", Locale.ROOT);
        formato.setLenient(false); // Rechaza fechas como 31/02/2026.
        try {
            formato.parse(fecha);
            return true;
        } catch (ParseException error) {
            return false;
        }
    }

    // Hora con formato HH:mm, entre 00:00 y 23:59.
    public static boolean horaValida(String hora) {
        return hora.matches("([01][0-9]|2[0-3]):[0-5][0-9]");
    }

    public static boolean capacidadValida(int capacidad) {
        return capacidad > 0;
    }
}
