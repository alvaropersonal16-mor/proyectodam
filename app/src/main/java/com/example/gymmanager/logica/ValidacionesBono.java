package com.example.gymmanager.logica;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;

// Conversión de los campos del formulario. Las reglas del periodo siguen en GestorBonos.
public final class ValidacionesBono {
    private static final DateTimeFormatter FORMATO_FECHA = DateTimeFormatter
            .ofPattern("dd/MM/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private ValidacionesBono() { }

    public static long convertirEurosACentimos(String texto) {
        if (texto == null || !texto.trim().matches("[0-9]+([,.][0-9]{1,2})?")) {
            throw new IllegalArgumentException("Importe no válido");
        }
        try {
            return new BigDecimal(texto.trim().replace(',', '.')).movePointRight(2).longValueExact();
        } catch (ArithmeticException error) {
            throw new IllegalArgumentException("Importe demasiado grande", error);
        }
    }

    public static String formatearEuros(long centimos) {
        return BigDecimal.valueOf(centimos, 2).toPlainString().replace('.', ',');
    }

    public static LocalDate leerFecha(String texto) {
        if (texto == null) throw new IllegalArgumentException("Fecha obligatoria");
        LocalDate fecha = LocalDate.parse(texto.trim(), FORMATO_FECHA);
        if (fecha.getYear() < 1 || fecha.getYear() > 9999) {
            throw new IllegalArgumentException("Año no válido");
        }
        return fecha;
    }

    public static String formatearFecha(LocalDate fecha) {
        return fecha.format(FORMATO_FECHA);
    }
}
