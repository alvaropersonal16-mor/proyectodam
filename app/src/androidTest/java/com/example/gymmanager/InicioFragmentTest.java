package com.example.gymmanager;

import android.content.Context;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.SesionPrueba;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.GestorReservas;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.Calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

// Comprueba la consulta del nuevo Inicio con Room en memoria. No abre gymmanager.db.
@RunWith(AndroidJUnit4.class)
public class InicioFragmentTest {

    private GymManagerDatabase baseDatos;
    private int idCliente;
    private long ahora;

    @Before
    public void preparar() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        baseDatos = Room.inMemoryDatabaseBuilder(contexto, GymManagerDatabase.class).build();
        idCliente = crearCliente("cliente@test.com");
        Calendar referencia = Calendar.getInstance();
        referencia.clear();
        referencia.set(2026, Calendar.OCTOBER, 20, 12, 0);
        ahora = referencia.getTimeInMillis();
    }

    @After
    public void cerrar() {
        baseDatos.close();
    }

    @Test
    public void sinReservasNoHayProximaClase() {
        crearClase("21/10/2026", "18:00");
        assertNull(InicioFragment.buscarProximaClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, ahora));
    }

    @Test
    public void historialInicioExactoYDatosInvalidosNoSonProximaClase() {
        reservar(idCliente, crearClase("19/10/2026", "18:00"));
        reservar(idCliente, crearClase("20/10/2026", "12:00"));
        reservar(idCliente, crearClase("31/02/2027", "18:00"));
        reservar(idCliente, crearClase("21/10/2026", "25:00"));
        assertNull(InicioFragment.buscarProximaClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, ahora));
        assertEquals(4, baseDatos.reservaDao().obtenerPorUsuario(idCliente).size());
    }

    @Test
    public void eligeLaPrimeraReservaPorFechaYHoraAunqueSeInserteDespues() {
        reservar(idCliente, crearClase("01/01/2027", "08:00"));
        reservar(idCliente, crearClase("01/11/2026", "08:00"));
        reservar(idCliente, crearClase("21/10/2026", "19:00"));
        int idProxima = crearClase("21/10/2026", "09:00");
        reservar(idCliente, idProxima);
        assertEquals(idProxima,
                InicioFragment.buscarProximaClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, ahora).getIdClase());
    }

    @Test
    public void soloMuestraReservasDelClienteActual() {
        int idOtro = crearCliente("otro@test.com");
        reservar(idOtro, crearClase("20/10/2026", "13:00"));
        int idPropia = crearClase("21/10/2026", "18:00");
        reservar(idCliente, idPropia);
        assertEquals(idPropia,
                InicioFragment.buscarProximaClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, ahora).getIdClase());
    }

    @Test
    public void alCancelarLaProximaClaseElResumenPasaALaSiguiente() {
        int idPrimera = crearClase("21/10/2026", "18:00");
        int idSegunda = crearClase("22/10/2026", "18:00");
        int idReserva = reservar(idCliente, idPrimera);
        reservar(idCliente, idSegunda);
        assertEquals(idPrimera,
                InicioFragment.buscarProximaClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, ahora).getIdClase());
        assertEquals(GestorReservas.MENSAJE_RESERVA_CANCELADA,
                GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idReserva, ahora));
        assertEquals(idSegunda,
                InicioFragment.buscarProximaClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, ahora).getIdClase());
    }

    @Test
    public void clienteNoActivoNoObtieneResumenPeroConservaSuReserva() {
        int clase = crearClase("21/10/2026", "18:00");
        reservar(idCliente, clase);
        for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                    "UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = ?",
                    new Object[]{estado, idCliente});
            assertNull(InicioFragment.buscarProximaClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, ahora));
            assertEquals(1, baseDatos.reservaDao().obtenerPorUsuario(idCliente).size());
        }
    }

    private int crearCliente(String email) {
        Usuario usuario = new Usuario();
        SesionPrueba.preparar(usuario);
        usuario.setNombre("Cliente de prueba");
        usuario.setEmail(email);
        usuario.setEsAdministrador(false);
        return (int) baseDatos.usuarioDao().insertar(usuario);
    }

    private int crearClase(String fecha, String hora) {
        Clase clase = new Clase();
        clase.setNombre("Clase de prueba");
        clase.setFecha(fecha);
        clase.setHora(hora);
        clase.setCapacidad(10);
        return (int) baseDatos.claseDao().insertar(clase);
    }

    private int reservar(int idUsuario, int idClase) {
        Reserva reserva = new Reserva();
        reserva.setIdUsuario(idUsuario);
        reserva.setIdClase(idClase);
        return (int) baseDatos.reservaDao().insertar(reserva);
    }
}
