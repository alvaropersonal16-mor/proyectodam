package com.example.gymmanager.logica;

import android.content.Context;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.R;
import com.example.gymmanager.SesionPrueba;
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

        int mensaje = GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, 0,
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

        int mensaje = GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, idClase,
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

        int mensaje = GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, idClase,
                "Clase de prueba", "20/11/2026", "10:00", 1);

        assertEquals(R.string.capacidad_inferior_inscritos, mensaje);
        assertEquals(2, baseDatos.claseDao().buscarPorId(idClase).getCapacidad());
    }

    @Test
    public void sePuedeEliminarClaseSinReservas() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idClase = crearClase(5);

        int mensaje = GestorClases.eliminarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, idClase);

        assertEquals(R.string.clase_eliminada, mensaje);
        assertNull(baseDatos.claseDao().buscarPorId(idClase));
    }

    @Test
    public void noSePuedeEliminarClaseConReservas() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);
        crearReserva(idCliente, idClase);

        int mensaje = GestorClases.eliminarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, idClase);

        assertEquals(R.string.clase_con_reservas_no_eliminable, mensaje);
        assertNotNull(baseDatos.claseDao().buscarPorId(idClase));
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void clienteNoPuedeCrearEditarNiEliminarClases() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);

        int mensajeCrear = GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, 0,
                "Nueva", "20/11/2026", "11:00", 10);
        int mensajeEditar = GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase,
                "Cambiada", "20/11/2026", "11:00", 10);
        int mensajeEliminar = GestorClases.eliminarClase(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase);

        assertEquals(R.string.acceso_solo_administrador, mensajeCrear);
        assertEquals(R.string.acceso_solo_administrador, mensajeEditar);
        assertEquals(R.string.acceso_solo_administrador, mensajeEliminar);
        // Solo sigue existiendo la clase original, sin cambios.
        assertEquals(1, baseDatos.claseDao().obtenerTodas().size());
        Clase clase = baseDatos.claseDao().buscarPorId(idClase);
        assertEquals("Clase de prueba", clase.getNombre());
        assertEquals(5, clase.getCapacidad());
    }

    @Test
    public void rechazaNombresInvalidosAlCrearYEditarSinPasarPorFormulario() {
        for (String nombre : new String[]{null, "", "   ", "\t\n"}) {
            comprobarDatosInvalidos(nombre, "20/11/2026", "10:00", 5,
                    R.string.nombre_clase_obligatorio);
        }
    }

    @Test
    public void rechazaFechasInvalidasAlCrearYEditarSinPasarPorFormulario() {
        for (String fecha : new String[]{null, "", "31/02/2026", "29/02/2027",
                "2026-11-20", "1/1/2026"}) {
            comprobarDatosInvalidos("Yoga", fecha, "10:00", 5, R.string.fecha_clase_invalida);
        }
    }

    @Test
    public void rechazaHorasInvalidasAlCrearYEditarSinPasarPorFormulario() {
        for (String hora : new String[]{null, "", "24:00", "12:60", "9:00", "10:00:00"}) {
            comprobarDatosInvalidos("Yoga", "20/11/2026", hora, 5, R.string.hora_clase_invalida);
        }
    }

    @Test
    public void rechazaCapacidadesInvalidasAlCrearYEditarSinPasarPorFormulario() {
        for (int capacidad : new int[]{0, -1, Integer.MIN_VALUE}) {
            comprobarDatosInvalidos("Yoga", "20/11/2026", "10:00", capacidad,
                    R.string.capacidad_clase_invalida);
        }
    }

    // Comprueba tanto el resultado como que no se inserta ni cambia la clase o su reserva.
    private void comprobarDatosInvalidos(String nombre, String fecha, String hora,
                                         int capacidad, int mensajeEsperado) {
        int numeroClases = baseDatos.claseDao().obtenerTodas().size();
        int idAdministrador = crearUsuario("admin" + numeroClases + "@test.com", true);
        int idCliente = crearUsuario("cliente" + numeroClases + "@test.com", false);
        int idClase = crearClase(5);
        crearReserva(idCliente, idClase);
        int idReserva = baseDatos.reservaDao().obtenerPorUsuario(idCliente).get(0).getIdReserva();

        assertEquals(mensajeEsperado, GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, 0,
                nombre, fecha, hora, capacidad));
        assertEquals(mensajeEsperado, GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, idClase,
                nombre, fecha, hora, capacidad));

        assertEquals(numeroClases + 1, baseDatos.claseDao().obtenerTodas().size());
        Clase clase = baseDatos.claseDao().buscarPorId(idClase);
        assertEquals("Clase de prueba", clase.getNombre());
        assertEquals("20/11/2026", clase.getFecha());
        assertEquals("10:00", clase.getHora());
        assertEquals(5, clase.getCapacidad());
        assertEquals(idReserva,
                baseDatos.reservaDao().obtenerPorUsuario(idCliente).get(0).getIdReserva());
    }

    @Test
    public void usuarioInexistenteNoPuedeCrearEditarNiEliminarClases() {
        int idClase = crearClase(5);
        for (int idUsuario : new int[]{-1, 0, 999}) {
            assertEquals(R.string.acceso_solo_administrador,
                    GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idUsuario), idUsuario, 0,
                            "Nueva", "20/11/2026", "11:00", 10));
            assertEquals(R.string.acceso_solo_administrador,
                    GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idUsuario), idUsuario, idClase,
                            "Cambiada", "20/11/2026", "11:00", 10));
            assertEquals(R.string.acceso_solo_administrador,
                    GestorClases.eliminarClase(baseDatos, SesionPrueba.token(baseDatos, idUsuario), idUsuario, idClase));
        }
        assertEquals(1, baseDatos.claseDao().obtenerTodas().size());
        assertEquals("Clase de prueba", baseDatos.claseDao().buscarPorId(idClase).getNombre());
        assertEquals(5, baseDatos.claseDao().buscarPorId(idClase).getCapacidad());
    }

    @Test
    public void noSePuedeEditarNiEliminarUnaClaseInexistente() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        assertEquals(R.string.clase_no_disponible,
                GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, 999,
                        "Yoga", "20/11/2026", "10:00", 5));
        assertEquals(R.string.clase_no_disponible,
                GestorClases.eliminarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, 999));
        assertTrue(baseDatos.claseDao().obtenerTodas().isEmpty());
    }

    @Test
    public void seConservaLaCreacionYEdicionDeClasesPasadas() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        assertEquals(R.string.clase_creada,
                GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, 0,
                        "  Yoga  ", "01/01/2020", "00:00", 1));
        Clase clase = baseDatos.claseDao().obtenerTodas().get(0);
        assertEquals("Yoga", clase.getNombre());
        int idCliente = crearUsuario("cliente@test.com", false);
        crearReserva(idCliente, clase.getIdClase());

        assertEquals(R.string.clase_actualizada,
                GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, clase.getIdClase(),
                        "Pilates", "29/02/2020", "23:59", 1));
        Clase editada = baseDatos.claseDao().buscarPorId(clase.getIdClase());
        assertEquals("29/02/2020", editada.getFecha());
        assertEquals("23:59", editada.getHora());
        assertEquals(1, editada.getCapacidad()); // Capacidad igual a los inscritos: válida.
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, clase.getIdClase()));
    }

    @Test
    public void administradorNoActivoNoCreaEditaNiEliminaClases() {
        int clase = crearClase(5);
        for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            int admin = crearUsuario(estado + "@test.com", true);
            baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                    "UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = ?",
                    new Object[]{estado, admin});
            assertEquals(R.string.acceso_solo_administrador,
                    GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, admin), admin, 0,
                            "Nueva", "20/11/2026", "10:00", 5));
            assertEquals(R.string.acceso_solo_administrador,
                    GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, admin), admin, clase,
                            "Editada", "20/11/2026", "10:00", 5));
            assertEquals(R.string.acceso_solo_administrador,
                    GestorClases.eliminarClase(baseDatos, SesionPrueba.token(baseDatos, admin), admin, clase));
            assertEquals(1, baseDatos.claseDao().obtenerTodas().size());
            assertEquals("Clase de prueba", baseDatos.claseDao().buscarPorId(clase).getNombre());
        }
    }

    private int crearUsuario(String email, boolean esAdministrador) {
        Usuario usuario = new Usuario();
        SesionPrueba.preparar(usuario);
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
