package com.example.gymmanager.logica;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;

// Reglas de validación de los datos de una clase. No usa vistas ni Android,
// por lo que se puede probar con JUnit.
public final class ValidacionesClase {

    private ValidacionesClase() {
    }

    public static boolean nombreValido(String nombre) {
        return nombre != null && !nombre.trim().isEmpty();
    }

    // Fecha real con formato dd/MM/yyyy.
    public static boolean fechaValida(String fecha) {
        if (fecha == null || !fecha.matches("[0-9]{2}/[0-9]{2}/[0-9]{4}")) {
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
        return hora != null && hora.matches("([01][0-9]|2[0-3]):[0-5][0-9]");
    }

    public static boolean capacidadValida(int capacidad) {
        return capacidad > 0;
    }

    // Fecha y hora de inicio como milisegundos (hora local del dispositivo), o null si la fecha
    // o la hora no son válidas. Es la única función que interpreta una fecha y hora de clase:
    // exige el formato exacto dd/MM/yyyy y HH:mm y rechaza fechas imposibles (setLenient(false)).
    private static Long inicioEnMillis(String fecha, String hora) {
        if (!fechaValida(fecha) || !horaValida(hora)) {
            return null;
        }
        SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT);
        formato.setLenient(false);
        try {
            return formato.parse(fecha + " " + hora).getTime();
        } catch (ParseException error) {
            return null;
        }
    }

    public static boolean fechaHoraValidas(String fecha, String hora) {
        return inicioEnMillis(fecha, hora) != null;
    }

    // Regla única de "clase finalizada": su fecha y hora de inicio ya han llegado o pasado.
    // ahoraMillis se recibe como parámetro para poder probar la regla con una fecha de
    // referencia fija (System.currentTimeMillis() en la app). Una clase que empieza justo
    // ahora cuenta como finalizada: ya ha comenzado. Con una fecha u hora inválida devuelve
    // false (no se puede decir que haya terminado); para decidir si se puede reservar o
    // cancelar se usa admiteCambios, que sí bloquea los datos inválidos.
    public static boolean estaFinalizada(String fecha, String hora, long ahoraMillis) {
        Long inicio = inicioEnMillis(fecha, hora);
        return inicio != null && inicio <= ahoraMillis;
    }

    // Una clase admite reservar y cancelar solo si su fecha y hora son válidas y todavía no
    // ha comenzado. Un error de formato nunca se interpreta como una clase futura válida.
    public static boolean admiteCambios(String fecha, String hora, long ahoraMillis) {
        Long inicio = inicioEnMillis(fecha, hora);
        return inicio != null && inicio > ahoraMillis;
    }
}
