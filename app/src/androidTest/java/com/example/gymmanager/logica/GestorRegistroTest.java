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
import com.example.gymmanager.seguridad.SeguridadContrasenas;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

// Room en memoria; no abre ni modifica gymmanager.db.
@RunWith(AndroidJUnit4.class)
public class GestorRegistroTest {

    private static final String CLAVE = "Una clave larga 34!";
    private GymManagerDatabase baseDatos;

    @Before
    public void preparar() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        baseDatos = Room.inMemoryDatabaseBuilder(contexto, GymManagerDatabase.class).build();
    }

    @After
    public void cerrar() {
        baseDatos.close();
    }

    @Test
    public void registroGuardaClientePendienteConCorreoNormalizadoYCredencialesSeguras() {
        assertEquals(R.string.registro_correcto, GestorRegistro.registrar(baseDatos,
                "  Nuevo Cliente  ", " NUEVO@Example.COM ", " +34 600 123 456 ", CLAVE, CLAVE));
        Usuario nuevo = baseDatos.usuarioDao().buscarPorEmail("nuevo@example.com");
        assertNotNull(nuevo);
        assertTrue(nuevo.getIdUsuario() > 0);
        assertEquals("Nuevo Cliente", nuevo.getNombre());
        assertEquals("+34 600 123 456", nuevo.getTelefono());
        assertFalse(nuevo.getEsAdministrador());
        assertEquals(Usuario.PENDIENTE, nuevo.getEstadoCuenta());
        assertFalse(nuevo.estaActiva());
        assertNotEquals(CLAVE, nuevo.getContrasenaHash());
        assertTrue(SeguridadContrasenas.comprobarContrasena(CLAVE,
                nuevo.getContrasenaHash(), nuevo.getSalContrasena()));
        assertFalse(SeguridadContrasenas.comprobarContrasena(CLAVE + "x",
                nuevo.getContrasenaHash(), nuevo.getSalContrasena()));
        assertTrue(CodigoQr.esCodigoValido(nuevo.getCodigoQr()));
        assertTrue(baseDatos.reservaDao().obtenerPorUsuario(nuevo.getIdUsuario()).isEmpty());
    }

    @Test
    public void mismaClaveProduceSalesHashesYQrDistintosYSusEspaciosSeConservan() {
        String clave = "  clave con espacios  ";
        for (String email : new String[]{"uno@example.com", "dos@example.com"}) {
            assertEquals(R.string.registro_correcto, GestorRegistro.registrar(
                    baseDatos, "Cliente", email, "600123456", clave, clave));
        }
        Usuario uno = baseDatos.usuarioDao().buscarPorEmail("uno@example.com");
        Usuario dos = baseDatos.usuarioDao().buscarPorEmail("dos@example.com");
        assertNotEquals(uno.getSalContrasena(), dos.getSalContrasena());
        assertNotEquals(uno.getContrasenaHash(), dos.getContrasenaHash());
        assertNotEquals(uno.getCodigoQr(), dos.getCodigoQr());
        assertTrue(SeguridadContrasenas.comprobarContrasena(clave, uno.getContrasenaHash(), uno.getSalContrasena()));
        assertFalse(SeguridadContrasenas.comprobarContrasena(clave.trim(), uno.getContrasenaHash(), uno.getSalContrasena()));
    }

    @Test
    public void rechazaDuplicadosNormalizadosAunqueLaCuentaEstePendienteORechazada() {
        for (String estado : new String[]{Usuario.ACTIVA, Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            Usuario anterior = new Usuario();
            anterior.setEmail(estado + "@Example.COM");
            anterior.setEstadoCuenta(estado);
            baseDatos.usuarioDao().insertar(anterior);
            assertEquals(R.string.registro_email_existente, registrar(" " + estado.toLowerCase(java.util.Locale.ROOT) + "@example.com "));
        }
        assertEquals(3, baseDatos.usuarioDao().obtenerEmails().size());
    }

    @Test
    public void duplicadoNoModificaCuentaAnteriorNiSuReserva() {
        Usuario anterior = new Usuario();
        anterior.setIdUsuario(42);
        anterior.setNombre("Administrador anterior");
        anterior.setEmail("  ADMIN@Example.COM  ");
        anterior.setTelefono("600000042");
        anterior.setEsAdministrador(true);
        anterior.setContrasenaHash("hash-anterior");
        anterior.setSalContrasena("sal-anterior");
        anterior.setCodigoQr(CodigoQr.generarCodigo());
        baseDatos.usuarioDao().insertar(anterior);
        Clase clase = new Clase();
        clase.setNombre("Clase anterior");
        clase.setCapacidad(5);
        int idClase = (int) baseDatos.claseDao().insertar(clase);
        Reserva reserva = new Reserva();
        reserva.setIdUsuario(42);
        reserva.setIdClase(idClase);
        int idReserva = (int) baseDatos.reservaDao().insertar(reserva);
        assertEquals(R.string.registro_email_existente, registrar("admin@example.com"));
        Usuario guardado = baseDatos.usuarioDao().buscarPorId(42);
        assertEquals(anterior.getEmail(), guardado.getEmail());
        assertEquals(anterior.getNombre(), guardado.getNombre());
        assertEquals(anterior.getTelefono(), guardado.getTelefono());
        assertEquals(anterior.getCodigoQr(), guardado.getCodigoQr());
        assertEquals(anterior.getContrasenaHash(), guardado.getContrasenaHash());
        assertEquals(anterior.getSalContrasena(), guardado.getSalContrasena());
        assertTrue(guardado.getEsAdministrador());
        assertTrue(guardado.estaActiva());
        assertEquals(idReserva, baseDatos.reservaDao().obtenerPorUsuario(42).get(0).getIdReserva());
        assertEquals(1, baseDatos.usuarioDao().obtenerEmails().size());
    }

    @Test
    public void datosInvalidosNoInsertanNadaAunqueSeLlameSinFormulario() {
        comprobarInvalido(R.string.registro_nombre_invalido, "  ", "nuevo@example.com", "600123456", CLAVE, CLAVE);
        StringBuilder nombreLargo = new StringBuilder();
        for (int i = 0; i < 101; i++) {
            nombreLargo.append('x');
        }
        comprobarInvalido(R.string.registro_nombre_invalido, nombreLargo.toString(), "nuevo@example.com", "600123456", CLAVE, CLAVE);
        for (String email : new String[]{null, "", "sin-arroba", "a@", "a b@example.com"}) {
            comprobarInvalido(R.string.registro_email_invalido, "Nombre", email, "600123456", CLAVE, CLAVE);
        }
        comprobarInvalido(R.string.registro_telefono_invalido, "Nombre", "nuevo@example.com", "", CLAVE, CLAVE);
        comprobarInvalido(R.string.registro_contrasena_invalida, "Nombre", "nuevo@example.com", "600123456", "corta", "corta");
        comprobarInvalido(R.string.registro_confirmacion_invalida, "Nombre", "nuevo@example.com", "600123456", CLAVE, CLAVE + "x");
        comprobarInvalido(R.string.registro_confirmacion_invalida, "Nombre", "nuevo@example.com", "600123456", CLAVE, null);
    }

    @Test
    public void dosIntentosSimultaneosDelMismoCorreoSoloCreanUnaCuenta() throws Exception {
        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        try {
            Future<Integer> uno = ejecutor.submit(() -> { inicio.await(); return registrar("NUEVO@example.com"); });
            Future<Integer> dos = ejecutor.submit(() -> { inicio.await(); return registrar("nuevo@EXAMPLE.COM"); });
            inicio.countDown();
            int resultadoUno = uno.get(15, TimeUnit.SECONDS);
            int resultadoDos = dos.get(15, TimeUnit.SECONDS);
            assertTrue((resultadoUno == R.string.registro_correcto && resultadoDos == R.string.registro_email_existente)
                    || (resultadoDos == R.string.registro_correcto && resultadoUno == R.string.registro_email_existente));
            assertEquals(1, baseDatos.usuarioDao().obtenerEmails().size());
        } finally {
            ejecutor.shutdownNow();
            assertTrue(ejecutor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    private int registrar(String email) {
        return GestorRegistro.registrar(baseDatos, "Cliente", email, "600123456", CLAVE, CLAVE);
    }

    private void comprobarInvalido(int mensaje, String nombre, String email,
                                   String telefono, String clave, String confirmacion) {
        assertEquals(mensaje, GestorRegistro.registrar(baseDatos, nombre, email, telefono, clave, confirmacion));
        assertTrue(baseDatos.usuarioDao().obtenerEmails().isEmpty());
    }
}
