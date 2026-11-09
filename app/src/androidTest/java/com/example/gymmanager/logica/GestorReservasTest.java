package com.example.gymmanager.logica;

import android.content.Context;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.SesionPrueba;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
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

    // Hora de referencia fija (15/10/2026 12:00): las pruebas no dependen del reloj real.
    private static final long AHORA = momento(15, 10, 2026, 12, 0);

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

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);

        assertEquals("Reserva realizada correctamente", mensaje);
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void clienteNoPuedeReservarDosVecesLaMismaClase() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);

        assertEquals("Ya tienes una reserva", mensaje);
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void clienteNoPuedeReservarClaseCompleta() {
        int idPrimerCliente = crearUsuario("cliente1@test.com", false);
        int idSegundoCliente = crearUsuario("cliente2@test.com", false);
        int idClase = crearClase(1);
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idPrimerCliente), idPrimerCliente, idClase, AHORA);

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idSegundoCliente), idSegundoCliente, idClase, AHORA);

        assertEquals("Clase completa", mensaje);
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
        assertFalse(baseDatos.reservaDao().existeReserva(idSegundoCliente, idClase));
    }

    @Test
    public void administradorNoPuedeReservar() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idClase = crearClase(5);

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, idClase, AHORA);

        assertEquals("Solo clientes pueden reservar", mensaje);
        assertEquals(0, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void alReservarAumentanLosInscritos() {
        int idPrimerCliente = crearUsuario("cliente1@test.com", false);
        int idSegundoCliente = crearUsuario("cliente2@test.com", false);
        int idClase = crearClase(3);
        assertEquals(0, baseDatos.reservaDao().contarPorClase(idClase));

        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idPrimerCliente), idPrimerCliente, idClase, AHORA);
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));

        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idSegundoCliente), idSegundoCliente, idClase, AHORA);
        assertEquals(2, baseDatos.reservaDao().contarPorClase(idClase));
    }

    // ----- Clases finalizadas -----

    @Test
    public void noSePuedeReservarUnaClaseDeAyer() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5, "14/10/2026", "18:00");

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);

        assertEquals(GestorReservas.MENSAJE_CLASE_FINALIZADA, mensaje);
        assertFalse(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void noSePuedeReservarUnaClaseDeHoyConHoraAnterior() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5, "15/10/2026", "09:00");

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);

        assertEquals(GestorReservas.MENSAJE_CLASE_FINALIZADA, mensaje);
        assertEquals(0, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void sePuedeReservarUnaClaseDeHoyConHoraPosterior() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5, "15/10/2026", "18:30");

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);

        assertEquals("Reserva realizada correctamente", mensaje);
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void noSePuedeReservarUnaClaseQueEmpiezaExactamenteAhora() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5, "15/10/2026", "12:00");

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);

        assertEquals(GestorReservas.MENSAJE_CLASE_FINALIZADA, mensaje);
        assertFalse(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void unMinutoAntesDeEmpezarTodaviaSePuedeReservar() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5, "15/10/2026", "12:00");
        long unMinutoAntes = momento(15, 10, 2026, 11, 59);

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, unMinutoAntes);

        assertEquals("Reserva realizada correctamente", mensaje);
    }

    @Test
    public void claseFuturaCompletaSigueMostrandoClaseCompleta() {
        int idPrimero = crearUsuario("cliente1@test.com", false);
        int idSegundo = crearUsuario("cliente2@test.com", false);
        int idClase = crearClase(1, "20/10/2026", "10:00");
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idPrimero), idPrimero, idClase, AHORA);

        String mensaje = GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idSegundo), idSegundo, idClase, AHORA);

        assertEquals("Clase completa", mensaje);
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void reservaDeClasePasadaSeConservaComoHistorial() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idOtro = crearUsuario("otro@test.com", false);
        int idClase = crearClase(5, "10/10/2026", "18:00");
        // Reserva hecha cuando la clase todavía era futura (el 1 de octubre).
        long antesDeLaClase = momento(1, 10, 2026, 9, 0);
        assertEquals("Reserva realizada correctamente",
                GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, antesDeLaClase));

        // Ya pasada: no se admiten reservas nuevas ni se toca la existente.
        assertEquals(GestorReservas.MENSAJE_CLASE_FINALIZADA,
                GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idOtro), idOtro, idClase, AHORA));
        assertEquals(GestorReservas.MENSAJE_CLASE_FINALIZADA,
                GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA));

        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
        assertFalse(baseDatos.reservaDao().existeReserva(idOtro, idClase));
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
        assertEquals(1, baseDatos.reservaDao().obtenerPorUsuario(idCliente).size());
    }

    // ----- Cancelar reservas -----

    private int idDeLaReserva(int idCliente) {
        return baseDatos.reservaDao().obtenerPorUsuario(idCliente).get(0).getIdReserva();
    }

    @Test
    public void sePuedeCancelarUnaReservaDeUnaClaseFutura() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5, "20/10/2026", "10:00");
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);

        String mensaje = GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idDeLaReserva(idCliente), AHORA);

        assertEquals(GestorReservas.MENSAJE_RESERVA_CANCELADA, mensaje);
        assertFalse(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void noSePuedeCancelarLaReservaDeUnaClaseFinalizadaYSeConserva() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5, "10/10/2026", "18:00");
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, momento(1, 10, 2026, 9, 0));
        int idReserva = idDeLaReserva(idCliente);

        String mensaje = GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idReserva, AHORA);

        assertEquals(GestorReservas.MENSAJE_CANCELACION_FINALIZADA, mensaje);
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
        assertEquals(idReserva, idDeLaReserva(idCliente)); // sigue siendo la misma reserva
    }

    @Test
    public void noSePuedeCancelarUnaReservaCuandoLaClaseEmpiezaExactamenteAhora() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5, "15/10/2026", "12:00");
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, momento(15, 10, 2026, 11, 0));

        String mensaje = GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idDeLaReserva(idCliente), AHORA);

        assertEquals(GestorReservas.MENSAJE_CANCELACION_FINALIZADA, mensaje);
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void laCancelacionRevisaLaHoraAlConfirmarYNoCuandoSeReservo() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5, "15/10/2026", "18:00");
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);
        int idReserva = idDeLaReserva(idCliente);

        // A las 18:30 la clase ya ha empezado: no se puede cancelar.
        assertEquals(GestorReservas.MENSAJE_CANCELACION_FINALIZADA,
                GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idReserva, momento(15, 10, 2026, 18, 30)));
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void nadiePuedeCancelarLaReservaDeOtroUsuario() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idOtro = crearUsuario("otro@test.com", false);
        int idClase = crearClase(5, "20/10/2026", "10:00");
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);

        String mensaje = GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idOtro), idOtro, idDeLaReserva(idCliente), AHORA);

        assertEquals(GestorReservas.MENSAJE_RESERVA_NO_ENCONTRADA, mensaje);
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClase));
    }

    @Test
    public void cancelarUnaReservaInexistenteNoHaceNada() {
        int idCliente = crearUsuario("cliente@test.com", false);

        assertEquals(GestorReservas.MENSAJE_RESERVA_NO_ENCONTRADA,
                GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, 999, AHORA));
    }

    @Test
    public void unaClaseConFechaInvalidaNoSePuedeReservarNiCancelar() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClaseInvalida = crearClase(5, "31/02/2027", "10:00");
        int idClaseHoraInvalida = crearClase(5, "20/11/2027", "25:00");
        int idClaseFormatoInvalido = crearClase(5, "2027-11-20", "10:00");

        assertEquals(GestorReservas.MENSAJE_FECHA_INVALIDA,
                GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClaseInvalida, AHORA));
        assertEquals(GestorReservas.MENSAJE_FECHA_INVALIDA,
                GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClaseHoraInvalida, AHORA));
        assertEquals(GestorReservas.MENSAJE_FECHA_INVALIDA,
                GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClaseFormatoInvalido, AHORA));
        assertEquals(0, baseDatos.reservaDao().obtenerPorUsuario(idCliente).size());

        // Una reserva ya existente de una clase con fecha inválida tampoco se cancela.
        com.example.gymmanager.modelo.Reserva reserva = new com.example.gymmanager.modelo.Reserva();
        reserva.setIdUsuario(idCliente);
        reserva.setIdClase(idClaseInvalida);
        baseDatos.reservaDao().insertar(reserva);
        assertEquals(GestorReservas.MENSAJE_FECHA_INVALIDA,
                GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idDeLaReserva(idCliente), AHORA));
        assertTrue(baseDatos.reservaDao().existeReserva(idCliente, idClaseInvalida));
    }

    @Test
    public void usuarioInexistenteNoPuedeReservar() {
        int idClase = crearClase(5);
        for (int idUsuario : new int[]{-1, 0, 999}) {
            assertEquals("El usuario ya no existe",
                    GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idUsuario), idUsuario, idClase, AHORA));
        }
        assertEquals(0, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void noSePuedeReservarUnaClaseInexistente() {
        int idCliente = crearUsuario("cliente@test.com", false);
        assertEquals("La clase ya no está disponible",
                GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, 999, AHORA));
        assertTrue(baseDatos.reservaDao().obtenerPorUsuario(idCliente).isEmpty());
    }

    @Test
    public void usuarioInexistenteNoPuedeCancelarYSeConservaLaReserva() {
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);
        int idReserva = idDeLaReserva(idCliente);

        for (int idUsuario : new int[]{-1, 0, 999}) {
            assertEquals("El usuario ya no existe",
                    GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idUsuario), idUsuario, idReserva, AHORA));
        }
        assertEquals(idReserva, idDeLaReserva(idCliente));
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void administradorNoPuedeCancelarUnaReservaPropiaAunqueExista() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idClase = crearClase(5);
        // Simula una reserva anterior o insertada por DAO, sin pasar por el gestor.
        Reserva reserva = new Reserva();
        reserva.setIdUsuario(idAdministrador);
        reserva.setIdClase(idClase);
        int idReserva = (int) baseDatos.reservaDao().insertar(reserva);

        assertEquals("Solo clientes pueden cancelar reservas",
                GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, idReserva, AHORA));
        assertEquals(idReserva, idDeLaReserva(idAdministrador));
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void administradorNoPuedeCancelarUnaReservaDeUnCliente() {
        int idAdministrador = crearUsuario("admin@test.com", true);
        int idCliente = crearUsuario("cliente@test.com", false);
        int idClase = crearClase(5);
        GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, idCliente), idCliente, idClase, AHORA);
        int idReserva = idDeLaReserva(idCliente);

        assertEquals("Solo clientes pueden cancelar reservas",
                GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, idAdministrador), idAdministrador, idReserva, AHORA));
        assertEquals(idReserva, idDeLaReserva(idCliente));
        assertEquals(1, baseDatos.reservaDao().contarPorClase(idClase));
    }

    @Test
    public void cuentaNoActivaNoReservaNiCancelaAunqueSuReservaExista() {
        for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            int cliente = crearUsuario(estado + "@test.com", false);
            int clase = crearClase(5);
            assertEquals("Reserva realizada correctamente",
                    GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, cliente), cliente, clase, AHORA));
            int reserva = idDeLaReserva(cliente);
            baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                    "UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = ?",
                    new Object[]{estado, cliente});
            int otraClase = crearClase(5);
            assertEquals(GestorReservas.MENSAJE_SESION_NO_VALIDA,
                    GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, cliente), cliente, otraClase, AHORA));
            assertEquals(GestorReservas.MENSAJE_SESION_NO_VALIDA,
                    GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, cliente), cliente, reserva, AHORA));
            assertFalse(baseDatos.reservaDao().existeReserva(cliente, otraClase));
            assertEquals(reserva, idDeLaReserva(cliente));
        }
    }

    // Fecha y hora local como milisegundos, con el mes de 1 a 12.
    private static long momento(int dia, int mes, int anio, int hora, int minuto) {
        java.util.Calendar calendario = java.util.Calendar.getInstance();
        calendario.clear();
        calendario.set(anio, mes - 1, dia, hora, minuto);
        return calendario.getTimeInMillis();
    }

    private int crearUsuario(String email, boolean esAdministrador) {
        Usuario usuario = new Usuario();
        SesionPrueba.preparar(usuario);
        usuario.setNombre("Usuario de prueba");
        usuario.setEmail(email);
        usuario.setTelefono("");
        usuario.setEsAdministrador(esAdministrador);
        int id = (int) baseDatos.usuarioDao().insertar(usuario);
        if (!esAdministrador) {
            baseDatos.bonoDao().insertar(GestorBonos.crearBono(id,
                    com.example.gymmanager.modelo.TipoBono.ANUAL,
                    java.time.LocalDate.of(2026, 10, 1), 0));
        }
        return id;
    }

    private int crearClase(int capacidad) {
        Clase clase = new Clase();
        clase.setNombre("Clase de prueba");
        clase.setFecha("20/11/2026");
        clase.setHora("10:00");
        clase.setCapacidad(capacidad);
        return (int) baseDatos.claseDao().insertar(clase);
    }

    private int crearClase(int capacidad, String fecha, String hora) {
        Clase clase = new Clase();
        clase.setNombre("Clase de prueba");
        clase.setFecha(fecha);
        clase.setHora(hora);
        clase.setCapacidad(capacidad);
        return (int) baseDatos.claseDao().insertar(clase);
    }
}
