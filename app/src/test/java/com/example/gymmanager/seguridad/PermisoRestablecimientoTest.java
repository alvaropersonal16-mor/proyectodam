package com.example.gymmanager.seguridad;

import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.Assert.*;

// JVM: la función representa una transacción completa, hasta su commit.
// No abre Room ni guarda ninguna contraseña.
public class PermisoRestablecimientoTest {
    @Test
    public void cancelarAntesDeConfirmarNoEjecutaLaTransaccion() {
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        AtomicInteger escrituras = new AtomicInteger();
        permiso.cancelar();
        assertEquals(PermisoRestablecimiento.CANCELADA,
                permiso.confirmar(escrituras::incrementAndGet));
        assertEquals(0, escrituras.get());
    }

    @Test
    public void pausaDuranteElHashCancelaAntesDeActualizar() throws Exception {
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        AtomicInteger escrituras = new AtomicInteger();
        CountDownLatch calculando = new CountDownLatch(1);
        CountDownLatch terminarCalculo = new CountDownLatch(1);
        ExecutorService ejecutor = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> resultado = ejecutor.submit(() -> {
                calculando.countDown();
                esperar(terminarCalculo); // Simula PBKDF2 sin depender de su duración.
                return permiso.confirmar(escrituras::incrementAndGet);
            });
            esperar(calculando);
            permiso.cancelar();
            terminarCalculo.countDown();
            assertEquals(PermisoRestablecimiento.CANCELADA,
                    resultado.get(5, TimeUnit.SECONDS).intValue());
            assertEquals(0, escrituras.get());
        } finally {
            terminarCalculo.countDown();
            ejecutor.shutdownNow();
            assertTrue(ejecutor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    public void confirmacionCorrectaSeEjecutaSoloUnaVez() {
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        AtomicInteger escrituras = new AtomicInteger();
        assertEquals(1, permiso.confirmar(() -> {
            assertTrue(permiso.estaVigente()); // Comprobación justo antes del UPDATE.
            return escrituras.incrementAndGet();
        }));
        assertFalse(permiso.estaVigente());
        assertEquals(PermisoRestablecimiento.CANCELADA,
                permiso.confirmar(escrituras::incrementAndGet));
        assertEquals(1, escrituras.get());
    }

    @Test
    public void cancelacionNoSeIntercalaEntreUpdateYCommit() throws Exception {
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        CountDownLatch dentroDeTransaccion = new CountDownLatch(1);
        CountDownLatch permitirCommit = new CountDownLatch(1);
        CountDownLatch cancelacionSolicitada = new CountDownLatch(1);
        CountDownLatch cancelacionTerminada = new CountDownLatch(1);
        AtomicBoolean commit = new AtomicBoolean();
        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> confirmacion = ejecutor.submit(() -> permiso.confirmar(() -> {
                assertTrue(Thread.holdsLock(permiso));
                assertTrue(permiso.estaVigente());
                dentroDeTransaccion.countDown();
                esperar(permitirCommit);
                commit.set(true);
                return 1;
            }));
            esperar(dentroDeTransaccion);
            Future<?> cancelacion = ejecutor.submit(() -> {
                cancelacionSolicitada.countDown();
                permiso.cancelar();
                assertTrue(commit.get());
                cancelacionTerminada.countDown();
            });
            esperar(cancelacionSolicitada);
            assertFalse(cancelacionTerminada.await(100, TimeUnit.MILLISECONDS));
            permitirCommit.countDown();
            assertEquals(1, confirmacion.get(5, TimeUnit.SECONDS).intValue());
            cancelacion.get(5, TimeUnit.SECONDS);
            assertTrue(commit.get()); // Cancelar después no revierte la transacción.
        } finally {
            permitirCommit.countDown();
            ejecutor.shutdownNow();
            assertTrue(ejecutor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    @Test
    public void falloDeTransaccionNoSeReintentaConElMismoPermiso() {
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        AtomicInteger intentos = new AtomicInteger();
        try {
            permiso.confirmar(() -> {
                intentos.incrementAndGet();
                throw new IllegalStateException("Fallo simulado de transacción");
            });
            fail("Debe propagar el fallo de la transacción");
        } catch (IllegalStateException esperado) {
            assertFalse(permiso.estaVigente());
        }
        assertEquals(PermisoRestablecimiento.CANCELADA,
                permiso.confirmar(intentos::incrementAndGet));
        assertEquals(1, intentos.get());
    }

    @Test
    public void updateSinFilasNoSeRepiteAutomaticamente() {
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        assertEquals(0, permiso.confirmar(() -> 0));
        assertFalse(permiso.estaVigente());
        assertEquals(PermisoRestablecimiento.CANCELADA, permiso.confirmar(() -> 1));
    }

    @Test
    public void pausaTrasConfirmarOcultaResultadoYExigeNuevaOperacionExplicita() {
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        ControlResultadoTemporal control = new ControlResultadoTemporal();
        AtomicInteger versionCredenciales = new AtomicInteger();
        control.reanudar();
        int operacion = control.iniciarOperacion();
        assertEquals(1, permiso.confirmar(() -> {
            versionCredenciales.incrementAndGet();
            return 1;
        }));
        permiso.cancelar();
        control.pausar();
        control.reanudar();
        assertFalse(control.puedeMostrar(operacion, true));
        assertEquals(1, versionCredenciales.get()); // Reanudar no vuelve a escribir.
        // Solo una petición nueva puede emitir otra temporal e invalidar la anterior.
        PermisoRestablecimiento nuevaPeticion = new PermisoRestablecimiento();
        assertEquals(1, nuevaPeticion.confirmar(() -> {
            versionCredenciales.incrementAndGet();
            return 1;
        }));
        assertEquals(2, versionCredenciales.get());
    }

    private static void esperar(CountDownLatch paso) {
        try {
            assertTrue("No se alcanzó el paso esperado", paso.await(5, TimeUnit.SECONDS));
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new AssertionError(error);
        }
    }
}
