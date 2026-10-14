package com.example.gymmanager.logica;

import android.content.Context;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Usuario;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

// Prueba GestorReservas con una base de datos en memoria: no toca gymmanager.db
// y se crea vacía antes de cada test.
@RunWith(AndroidJUnit4.class)
public class GestorReservasTest {

    private GymManagerDatabase baseDatos;

    @Before
    public void crearBaseDatos() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        baseDatos = Room.inMemoryDatabaseBuilder(contexto, GymManagerDatabase.class).build();
    }

    @After
    public void cerrarBaseDatos() {
        baseDatos.close();
    }

    @Test
    public void clientePuedeReservarClaseConPlazas() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);

        String mensaje = GestorReservas.reservar(baseDatos, idCliente, idClase);

        assertEquals("Reserva realizada correctamente", mensaje);
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void clienteNoPuedeReservarDosVecesLaMismaClase() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);
        GestorReservas.reservar(baseDatos, idCliente, idClase);

        String mensaje = GestorReservas.reservar(baseDatos, idCliente, idClase);

        assertEquals("Ya tienes una reserva", mensaje);
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void clienteNoPuedeReservarClaseCompleta() {
        int idPrimerCliente = crearUsuario("cliente1@test.com", false);
        int idSegundoCliente = crearUsuario("cliente2@test.com", false);
        int idClase = crearClase(1);
        GestorReservas.reservar(baseDatos, idPrimerCliente, idClase);

        String mensaje = GestorReservas.reservar(baseDatos, idSegundoCliente, idClase);

        assertEquals("Clase completa", mensaje);
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
        assertFalse(baseDatos.reservaDao().existeReserva(idSegundoCliente, idClase));
    }

    @Test
    public void administradorNoPuedeReservar() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idClase = crearClase(5);

        String mensaje = GestorReservas.reservar(baseDatos, idAdministrador, idClase);

        assertEquals("Solo clientes pueden reservar", mensaje);
        assertEquals(0, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void alReservarAumentanLosInscritos() {
        int idPrimerCliente = crearUsuario("cliente1@test.com", false);
        int idSegundoCliente = crearUsuario("cliente2@test.com", false);
        int idClase = crearClase(3);
        assertEquals(0, baseDatos.reservaDao().contarPorClase(idClase));

        GestorReservas.reservar(baseDatos, idPrimerCliente, idClase);
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));

        GestorReservas.reservar(baseDatos, idSegundoCliente, idClase);
        assertEquals(2, baseDatos.reservaDao().contarPorClase(idClase));
    }

    // Las reglas de reserva no usan la contraseña, por eso no se calcula su hash.
    private int crearUsuario(String email, boolean esAdministrador) {
        Usuario usuario = new Usuario();
        usuario.setNombre("Usuario de prueba");
        usuario.setEmail(email);
        usuario.setTelefono("");
        usuario.setEsAdministrador(esAdministrador);
        return (int) baseDatos.usuarioDao().insertar(usuario);
    }

    private int crearClase(int capacidad) {
        Clase clase = new Clase();
        clase.setNombre("Clase de prueba");
        clase.setFecha("20/11/2026");
        clase.setHora("10:00");
        clase.setCapacidad(capacidad);
        return (int) baseDatos.claseDao().insertar(clase);
    }
}
