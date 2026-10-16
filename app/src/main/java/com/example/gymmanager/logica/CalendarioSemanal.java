package com.example.gymmanager.logica;

import com.example.gymmanager.modelo.Clase;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

// Cálculos del calendario semanal de la pestaña Clases. No usa vistas ni Android,
// por lo que se puede probar con JUnit. Usa Calendar porque java.time no está
// disponible en Android 7 (minSdk 24).
public final class CalendarioSemanal {

    public static final int DIAS_SEMANA = 7;
    private static final Locale ESPANOL = new Locale("es", "ES");

    private CalendarioSemanal() {
    }

    // Devuelve una copia de la fecha a las 00:00, para comparar solo el día.
    public static Calendar soloDia(Calendar fecha) {
        Calendar dia = Calendar.getInstance();
        dia.clear();
        dia.set(fecha.get(Calendar.YEAR), fecha.get(Calendar.MONTH),
                fecha.get(Calendar.DAY_OF_MONTH));
        return dia;
    }

    // Lunes de la semana a la que pertenece la fecha (la semana va de lunes a domingo).
    public static Calendar lunesDeLaSemana(Calendar fecha) {
        Calendar lunes = soloDia(fecha);
        int diasDesdeLunes = (lunes.get(Calendar.DAY_OF_WEEK) + 5) % 7; // lunes = 0, domingo = 6
        lunes.add(Calendar.DAY_OF_MONTH, -diasDesdeLunes);
        return lunes;
    }

    // Los siete días de la semana de la fecha, de lunes a domingo.
    public static List<Calendar> diasDeLaSemana(Calendar fecha) {
        List<Calendar> dias = new ArrayList<>();
        Calendar dia = lunesDeLaSemana(fecha);
        for (int numero = 0; numero < DIAS_SEMANA; numero++) {
            dias.add((Calendar) dia.clone());
            dia.add(Calendar.DAY_OF_MONTH, 1);
        }
        return dias;
    }

    // Suma (o resta, si es negativo) días y devuelve una fecha nueva.
    // Al cambiar de semana se suman 7 días, así se conserva el día de la semana elegido.
    public static Calendar sumarDias(Calendar fecha, int dias) {
        Calendar resultado = soloDia(fecha);
        resultado.add(Calendar.DAY_OF_MONTH, dias);
        return resultado;
    }

    public static boolean mismoDia(Calendar primera, Calendar segunda) {
        return primera.get(Calendar.YEAR) == segunda.get(Calendar.YEAR)
                && primera.get(Calendar.DAY_OF_YEAR) == segunda.get(Calendar.DAY_OF_YEAR);
    }

    // Fecha en el mismo formato que se guarda en Room: dd/MM/yyyy.
    public static String formatearFecha(Calendar fecha) {
        return new SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(fecha.getTime());
    }

    // Texto de la cabecera, por ejemplo "Octubre 2026".
    public static String mesYAnio(Calendar fecha) {
        String texto = new SimpleDateFormat("LLLL yyyy", ESPANOL).format(fecha.getTime());
        return texto.substring(0, 1).toUpperCase(ESPANOL) + texto.substring(1);
    }

    // Texto para lectores de pantalla, por ejemplo "lunes 12 de octubre".
    public static String descripcionDia(Calendar fecha) {
        return new SimpleDateFormat("EEEE d 'de' MMMM", ESPANOL).format(fecha.getTime());
    }

    // Clases cuya fecha coincide con la elegida, ordenadas por hora (HH:mm).
    // No se descartan las clases pasadas: un día anterior también se puede consultar.
    public static List<Clase> clasesDelDia(List<Clase> clases, Calendar dia) {
        String fecha = formatearFecha(dia);
        List<Clase> delDia = new ArrayList<>();
        for (Clase clase : clases) {
            if (fecha.equals(clase.getFecha())) {
                delDia.add(clase);
            }
        }
        Collections.sort(delDia, new Comparator<Clase>() {
            @Override
            public int compare(Clase primera, Clase segunda) {
                return primera.getHora().compareTo(segunda.getHora());
            }
        });
        return delDia;
    }
}
