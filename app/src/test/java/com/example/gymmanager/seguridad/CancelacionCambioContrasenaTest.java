package com.example.gymmanager.seguridad;

import com.example.gymmanager.modelo.Usuario;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

// Pruebas JVM: la función de actualización representa el UPDATE de Room.
// No se abre ninguna base de datos ni se necesita un emulador.
public class CancelacionCambioContrasenaTest {
    private static final String CLAVE = "Temporal de prueba 34!";
    private static final String SAL = SeguridadContrasenas.generarSal();
    private static final String HASH = SeguridadContrasenas.generarHash(CLAVE, SAL);
    private static final int ID = 42;
    private static final int VERSION = 3;
    private String token;
    private final AtomicInteger actualizaciones = new AtomicInteger();

    @Before
    public void preparar() {
        SesionActual.cerrar();
        Usuario usuario = new Usuario();
        usuario.setIdUsuario(ID);
        usuario.setSalContrasena(SAL);
        usuario.setContrasenaHash(HASH);
        usuario.setDebeCambiarContrasena(true);
        usuario.setContrasenaTemporalHasta(Long.MAX_VALUE);
        usuario.setVersionCredenciales(VERSION);
        assertEquals(SesionActual.Acceso.CAMBIO_OBLIGATORIO,
                SesionActual.autenticar(usuario, CLAVE));
        token = SesionActual.getTokenCambio();
    }

    @After
    public void cerrar() {
        SesionActual.cerrar();
    }

    @Test
    public void cancelarAntesDeConfirmarNoActualiza() {
        // Tanto Cancelar como Atrás cierran este mismo permiso.
        SesionActual.cerrar();
        assertEquals(0, confirmar());
        assertEquals(0, actualizaciones.get());
    }

    @Test
    public void cancelarDuranteElCalculoImpideLaActualizacionPosterior() throws Exception {
        ExecutorService ejecutor = Executors.newSingleThreadExecutor();
        CountDownLatch calculando = new CountDownLatch(1);
        CountDownLatch continuar = new CountDownLatch(1);
        try {
            Future<Integer> resultado = ejecutor.submit(() -> {
                // El gestor lee la versión antes del cálculo lento.
                int versionLeida = SesionActual.versionCambio(ID, token);
                calculando.countDown();
                // Pausa controlada que representa PBKDF2, sin depender de su duración.
                if (!continuar.await(5, TimeUnit.SECONDS)) {
                    throw new AssertionError("No se permitió terminar el cálculo");
                }
                return SesionActual.completarCambioSiVigente(ID, token, versionLeida,
                        () -> actualizaciones.incrementAndGet());
            });
            assertTrue(calculando.await(5, TimeUnit.SECONDS));
            SesionActual.cerrar();
            continuar.countDown();
            assertEquals(0, resultado.get(5, TimeUnit.SECONDS).intValue());
            assertEquals(0, actualizaciones.get());
            assertNull(SesionActual.getTokenCambio());
        } finally {
            continuar.countDown();
            ejecutor.shutdownNow();
            assertTrue(ejecutor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    public void finalizacionCorrectaActualizaUnaVezYCierraElPermiso() {
        assertEquals(1, confirmar());
        assertEquals(1, actualizaciones.get());
        assertNull(SesionActual.getTokenCambio());
        assertNull(SesionActual.getToken());
        assertEquals(0, confirmar());
        assertEquals(1, actualizaciones.get());
    }

    @Test
    public void identificadorTokenOVersionIncorrectosNoActualizan() {
        assertEquals(0, SesionActual.completarCambioSiVigente(ID + 1, token, VERSION,
                () -> actualizaciones.incrementAndGet()));
        assertEquals(0, SesionActual.completarCambioSiVigente(ID, "inventado", VERSION,
                () -> actualizaciones.incrementAndGet()));
        assertEquals(0, SesionActual.completarCambioSiVigente(ID, token, VERSION + 1,
                () -> actualizaciones.incrementAndGet()));
        assertEquals(0, SesionActual.completarCambioSiVigente(ID, token, -1,
                () -> actualizaciones.incrementAndGet()));
        assertEquals(0, actualizaciones.get());
        // Un intento ajeno no consume el permiso correcto.
        assertEquals(VERSION, SesionActual.versionCambio(ID, token));
    }

    @Test
    public void updateSinFilasAfectadasTambienCierraElPermiso() {
        assertEquals(0, SesionActual.completarCambioSiVigente(ID, token, VERSION, () -> 0));
        assertNull(SesionActual.getTokenCambio());
        assertEquals(0, confirmar());
        assertEquals(0, actualizaciones.get());
    }

    private int confirmar() {
        return SesionActual.completarCambioSiVigente(ID, token, VERSION,
                () -> actualizaciones.incrementAndGet());
    }
}
