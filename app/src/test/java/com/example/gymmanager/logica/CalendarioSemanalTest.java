package com.example.gymmanager.logica;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.example.gymmanager.modelo.Clase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

public class CalendarioSemanalTest {

    // Crea una fecha con el mes de 1 a 12 para que los tests se lean mejor.
    private Calendar fecha(int dia, int mes, int anio) {
        Calendar fecha = Calendar.getInstance();
        fecha.clear();
        fecha.set(anio, mes - 1, dia);
        return fecha;
    }

    private Clase clase(String nombre, String fecha, String hora) {
        Clase clase = new Clase();
        clase.setNombre(nombre);
        clase.setFecha(fecha);
        clase.setHora(hora);
        return clase;
    }

    @Test
    public void semanaEmpiezaEnLunesYTerminaEnDomingo() {
        // El 16/10/2026 es viernes.
        List<Calendar> dias = CalendarioSemanal.diasDeLaSemana(fecha(16, 10, 2026));

        assertEquals(7, dias.size());
        assertEquals("12/10/2026", CalendarioSemanal.formatearFecha(dias.get(0)));
        assertEquals("18/10/2026", CalendarioSemanal.formatearFecha(dias.get(6)));
    }

    @Test
    public void domingoPerteneceALaSemanaQueEmpezoElLunesAnterior() {
        Calendar lunes = CalendarioSemanal.lunesDeLaSemana(fecha(18, 10, 2026));

        assertEquals("12/10/2026", CalendarioSemanal.formatearFecha(lunes));
    }

    @Test
    public void lunesEsElPrimerDiaDeSuPropiaSemana() {
        Calendar lunes = CalendarioSemanal.lunesDeLaSemana(fecha(12, 10, 2026));

        assertEquals("12/10/2026", CalendarioSemanal.formatearFecha(lunes));
    }

    @Test
    public void semanaPuedeCruzarDeMes() {
        List<Calendar> dias = CalendarioSemanal.diasDeLaSemana(fecha(29, 10, 2026));

        assertEquals("26/10/2026", CalendarioSemanal.formatearFecha(dias.get(0)));
        assertEquals("01/11/2026", CalendarioSemanal.formatearFecha(dias.get(6)));
    }

    @Test
    public void sumarSieteDiasConservaElDiaDeLaSemanaYCambiaDeAnio() {
        Calendar siguiente = CalendarioSemanal.sumarDias(fecha(30, 12, 2026), 7);

        assertEquals("06/01/2027", CalendarioSemanal.formatearFecha(siguiente));
        assertEquals(fecha(30, 12, 2026).get(Calendar.DAY_OF_WEEK),
                siguiente.get(Calendar.DAY_OF_WEEK));
    }

    @Test
    public void restarSieteDiasVuelveALaSemanaAnterior() {
        Calendar anterior = CalendarioSemanal.sumarDias(fecha(2, 3, 2026), -7);

        assertEquals("23/02/2026", CalendarioSemanal.formatearFecha(anterior));
    }

    @Test
    public void mesYAnioSeEscribenEnEspanol() {
        assertEquals("Octubre 2026", CalendarioSemanal.mesYAnio(fecha(16, 10, 2026)));
        assertEquals("Enero 2027", CalendarioSemanal.mesYAnio(fecha(6, 1, 2027)));
    }

    @Test
    public void mismoDiaIgnoraLaHora() {
        Calendar manana = fecha(16, 10, 2026);
        manana.set(Calendar.HOUR_OF_DAY, 9);
        Calendar tarde = fecha(16, 10, 2026);
        tarde.set(Calendar.HOUR_OF_DAY, 22);

        assertTrue(CalendarioSemanal.mismoDia(manana, tarde));
        assertFalse(CalendarioSemanal.mismoDia(manana, fecha(17, 10, 2026)));
    }

    @Test
    public void clasesDelDiaFiltraPorFechaYOrdenaPorHora() {
        List<Clase> clases = new ArrayList<>();
        clases.add(clase("Tarde", "12/10/2026", "18:00"));
        clases.add(clase("Otro dia", "13/10/2026", "07:00"));
        clases.add(clase("Mañana", "12/10/2026", "09:30"));

        List<Clase> delDia = CalendarioSemanal.clasesDelDia(clases, fecha(12, 10, 2026));

        assertEquals(2, delDia.size());
        assertEquals("Mañana", delDia.get(0).getNombre());
        assertEquals("Tarde", delDia.get(1).getNombre());
    }

    @Test
    public void clasesDelDiaSinClasesDevuelveListaVacia() {
        List<Clase> clases = new ArrayList<>();
        clases.add(clase("Yoga", "12/10/2026", "18:00"));

        assertTrue(CalendarioSemanal.clasesDelDia(clases, fecha(20, 10, 2026)).isEmpty());
    }

    @Test
    public void clasesPasadasSiguenApareciendoAlConsultarSuDia() {
        List<Clase> clases = new ArrayList<>();
        clases.add(clase("Antigua", "01/01/2020", "10:00"));

        assertEquals(1, CalendarioSemanal.clasesDelDia(clases, fecha(1, 1, 2020)).size());
    }
}
