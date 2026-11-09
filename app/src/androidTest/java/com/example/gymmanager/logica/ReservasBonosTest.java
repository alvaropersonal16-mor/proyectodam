package com.example.gymmanager.logica;

import android.content.Context;
import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.gymmanager.SesionPrueba;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.TipoBono;
import com.example.gymmanager.modelo.Usuario;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.time.LocalDate;
import static org.junit.Assert.*;

// Datos propios y Room en memoria. No cambia el reloj ni la base de la aplicación.
@RunWith(AndroidJUnit4.class)
public class ReservasBonosTest {
    private GymManagerDatabase db;
    private int cliente;
    private int clase;
    private String token;
    private static final long AHORA = ValidacionesClase.inicioEnMillis("15/10/2026", "12:00");
    private static final String CORRECTA = "Reserva realizada correctamente";
    private static final String SIN_BONO = "Necesitas un bono activo hoy para reservar. Contacta con administración.";
    private static final String CADUCADO = "Tu bono ha caducado. Contacta con administración para renovarlo.";
    private static final String NO_CUBRE = "Tu bono activo no cubre la fecha de esta clase.";

    @Before public void preparar() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        db = Room.inMemoryDatabaseBuilder(contexto, GymManagerDatabase.class).build();
        Usuario usuario = new Usuario();
        SesionPrueba.preparar(usuario);
        usuario.setNombre("Cliente bonos");
        usuario.setEmail("reservasbonos@test.com");
        cliente = (int) db.usuarioDao().insertar(usuario);
        token = SesionPrueba.token(db, cliente);
        clase = crearClase("20/10/2026");
    }

    @After public void cerrar() {
        if (db != null) db.close();
    }

    @Test public void bonoActivoPermiteReservar() {
        bono("2026-10-15");
        assertEquals(CORRECTA, reservar(AHORA));
        assertTrue(db.reservaDao().existeReserva(cliente, clase));
    }

    @Test public void sinBonoConsultaClasesPeroNoReserva() {
        assertNotNull(db.claseDao().buscarPorId(clase));
        assertBloqueada(SIN_BONO, AHORA);
    }

    @Test public void bonoCaducadoNoReserva() {
        bono("2026-10-01");
        assertNotNull(db.claseDao().buscarPorId(clase));
        assertBloqueada(CADUCADO, AHORA);
    }

    @Test public void primerBonoFuturoNoPermiteReservarAunqueCubraClase() {
        bono("2026-10-16");
        assertBloqueada(SIN_BONO, AHORA);
    }

    @Test public void bonoActivoNoCubreClaseEnFinExclusivo() {
        bono("2026-10-10"); // Fin 20/10: ese día ya no está cubierto.
        assertBloqueada(NO_CUBRE, AHORA);
    }

    @Test public void ultimoDiaValidoPermiteReservar() {
        bono("2026-10-11"); // Último día válido: 20/10.
        assertEquals(CORRECTA, reservar(AHORA));
    }

    @Test public void renovacionFuturaNoSustituyeBonoActivo() {
        bono("2026-10-11");
        bono("2026-10-21");
        assertEquals(CORRECTA, reservar(AHORA));
    }

    @Test public void renovacionFuturaNoAmpliaCoberturaDelBonoActivo() {
        bono("2026-10-10");
        bono("2026-10-20");
        assertBloqueada(NO_CUBRE, AHORA);
        long inicioRenovacion = ValidacionesClase.inicioEnMillis("20/10/2026", "09:00");
        assertEquals(CORRECTA, reservar(inicioRenovacion));
    }

    @Test public void huecoEntreBonosNoPermiteReservar() {
        bono("2026-10-01");
        bono("2026-10-16");
        assertBloqueada(CADUCADO, AHORA);
    }

    @Test public void bonoDeOtroClienteNoAutorizaReserva() {
        Usuario otro = new Usuario();
        SesionPrueba.preparar(otro);
        otro.setEmail("otrobono@test.com");
        int idOtro = (int) db.usuarioDao().insertar(otro);
        db.bonoDao().insertar(GestorBonos.crearBono(idOtro, TipoBono.MENSUAL,
                LocalDate.of(2026, 10, 1), 0));
        assertBloqueada(SIN_BONO, AHORA);
    }

    @Test public void confirmaConEstadoActualAunqueAntesTeniaBonoActivo() {
        bono("2026-10-05"); // Activo al consultar el día 14; caducado el día 15.
        assertEquals(com.example.gymmanager.modelo.EstadoBono.ACTIVO,
                GestorBonos.obtenerEstado(db, cliente, LocalDate.of(2026, 10, 14)));
        assertBloqueada(CADUCADO, AHORA);
    }

    @Test public void sinBonoPuedeCancelarReservaPreexistente() {
        cancelarPreexistente();
    }

    @Test public void conBonoCaducadoPuedeCancelarReservaPreexistente() {
        bono("2026-10-01");
        cancelarPreexistente();
    }

    @Test public void soloConRenovacionFuturaPuedeCancelarReservaPreexistente() {
        bono("2026-10-16");
        cancelarPreexistente();
    }

    private void cancelarPreexistente() {
        Reserva reserva = new Reserva();
        reserva.setIdUsuario(cliente);
        reserva.setIdClase(clase);
        int idReserva = (int) db.reservaDao().insertar(reserva);
        assertEquals(GestorReservas.MENSAJE_RESERVA_CANCELADA,
                GestorReservas.cancelar(db, token, cliente, idReserva, AHORA));
        assertFalse(db.reservaDao().existeReserva(cliente, clase));
        assertNotNull(db.claseDao().buscarPorId(clase));
    }

    private void assertBloqueada(String mensaje, long ahora) {
        assertEquals(mensaje, reservar(ahora));
        assertEquals(0, db.reservaDao().contarPorClase(clase));
        assertTrue(db.reservaDao().obtenerPorUsuario(cliente).isEmpty());
    }

    private String reservar(long ahora) {
        return GestorReservas.reservar(db, token, cliente, clase, ahora);
    }

    private void bono(String inicio) {
        db.bonoDao().insertar(GestorBonos.crearBono(cliente, TipoBono.DIEZ_DIAS,
                LocalDate.parse(inicio), 0));
    }

    private int crearClase(String fecha) {
        Clase nueva = new Clase();
        nueva.setNombre("Pilates");
        nueva.setFecha(fecha);
        nueva.setHora("18:00");
        nueva.setCapacidad(5);
        return (int) db.claseDao().insertar(nueva);
    }
}
