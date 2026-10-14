package com.example.gymmanager.logica;

import android.content.Context;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.R;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

// Prueba GestorClases con una base de datos en memoria: no toca gymmanager.db
// y se crea vacía antes de cada test.
@RunWith(AndroidJUnit4.class)
public class GestorClasesTest {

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
    public void administradorPuedeCrearClase() {
        int idAdministrador = crearUsuario("admin@test.com", true);

        int mensaje = GestorClases.guardarClase(baseDatos, idAdministrador, 0,
                "Pilates", "20/11/2026", "18:30", 12);

        assertEquals(R.string.clase_creada, mensaje);
        List<Clase> clases = baseDatos.claseDao().obtenerTodas();
        assertEquals(1, clases.size());
        assertEquals("Pilates", clases.get(0).getNombre());
        assertEquals("20/11/2026", clases.get(0).getFecha());
        assertEquals("18:30", clases.get(0).getHora());
        assertEquals(12, clases.get(0).getCapacidad());
    }

    @Test
    public void administradorPuedeEditarClaseConservandoReservas() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);
        crearReserva(idCliente, idClase);

        int mensaje = GestorClases.guardarClase(baseDatos, idAdministrador, idClase,
                "Yoga avanzado", "21/11/2026", "19:00", 8);

        assertEquals(R.string.clase_actualizada, mensaje);
        Clase clase = baseDatos.claseDao().buscarPorId(idClase);
        assertEquals("Yoga avanzado", clase.getNombre());
        assertEquals(8, clase.getCapacidad());
        assertEquals(1, baseDatos.claseDao().obtenerTodas().size());
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void noSePuedeReducirCapacidadPorDebajoDeInscritos() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idClase = crearClase(2);
        crearReserva(crearUsuario("cliente1@test.com", false), idClase);
        crearReserva(crearUsuario("cliente2@test.com", false), idClase);

        int mensaje = GestorClases.guardarClase(baseDatos, idAdministrador, idClase,
                "Clase de prueba", "20/11/2026", "10:00", 1);

        assertEquals(R.string.capacidad_inferior_inscritos, mensaje);
        assertEquals(2, baseDatos.claseDao().buscarPorId(idClase).getCapacidad());
    }

    @Test
    public void sePuedeEliminarClaseSinReservas() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idClase = crearClase(5);

        int mensaje = GestorClases.eliminarClase(baseDatos, idAdministrador, idClase);

        assertEquals(R.string.clase_eliminada, mensaje);
        assertNull(baseDatos.claseDao().buscarPorId(idClase));
    }

    @Test
    public void noSePuedeEliminarClaseConReservas() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);
        crearReserva(idCliente, idClase);

        int mensaje = GestorClases.eliminarClase(baseDatos, idAdministrador, idClase);

        assertEquals(R.string.clase_con_reservas_no_eliminable, mensaje);
        assertNotNull(baseDatos.claseDao().buscarPorId(idClase));
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void clienteNoPuedeCrearEditarNiEliminarClases() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);

        int mensajeCrear = GestorClases.guardarClase(baseDatos, idCliente, 0,
                "Nueva", "20/11/2026", "11:00", 10);
        int mensajeEditar = GestorClases.guardarClase(baseDatos, idCliente, idClase,
                "Cambiada", "20/11/2026", "11:00", 10);
        int mensajeEliminar = GestorClases.eliminarClase(baseDatos, idCliente, idClase);

        assertEquals(R.string.acceso_solo_administrador, mensajeCrear);
        assertEquals(R.string.acceso_solo_administrador, mensajeEditar);
        assertEquals(R.string.acceso_solo_administrador, mensajeEliminar);
        // Solo sigue existiendo la clase original, sin cambios.
        assertEquals(1, baseDatos.claseDao().obtenerTodas().size());
        Clase clase = baseDatos.claseDao().buscarPorId(idClase);
        assertEquals("Clase de prueba", clase.getNombre());
        assertEquals(5, clase.getCapacidad());
    }

    // Las reglas de clases no usan la contraseña, por eso no se calcula su hash.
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

    private void crearReserva(int idUsuario, int idClase) {
        Reserva reserva = new Reserva();
        reserva.setIdUsuario(idUsuario);
        reserva.setIdClase(idClase);
        baseDatos.reservaDao().insertar(reserva);
    }
}
