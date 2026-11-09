package com.example.gymmanager.logica;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.gymmanager.SesionPrueba;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Bono;
import com.example.gymmanager.modelo.EstadoBono;
import com.example.gymmanager.modelo.TipoBono;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GestorBonosTest {
    private GymManagerDatabase bd;
    private int admin;
    private int cliente;
    private String token;
    private static final String CLAVE = "Clave prueba bonos 35!";
    private static final LocalDate INICIO = LocalDate.of(2026, 1, 31);

    @Before public void preparar() {
        bd = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().getTargetContext(),
                GymManagerDatabase.class).build();
        admin = crearUsuario("admin", true);
        cliente = crearUsuario("cliente", false);
        token = SesionPrueba.token(bd, admin, CLAVE);
    }

    @After public void cerrar() { bd.close(); }

    @Test public void estadosRespetanInicioInclusivoYFinExclusivo() {
        assertEquals(EstadoBono.SIN_BONO, GestorBonos.obtenerEstado(bd, cliente, INICIO));
        assertNull(GestorBonos.obtenerUltimo(bd, cliente));
        GestorBonos.asignar(bd, token, admin, cliente, TipoBono.DIEZ_DIAS, INICIO, 1500);
        assertEquals(EstadoBono.SIN_BONO, GestorBonos.obtenerEstado(bd, cliente, INICIO.minusDays(1)));
        assertEquals(EstadoBono.ACTIVO, GestorBonos.obtenerEstado(bd, cliente, INICIO));
        assertEquals(EstadoBono.ACTIVO, GestorBonos.obtenerEstado(bd, cliente, INICIO.plusDays(9)));
        assertEquals(EstadoBono.CADUCADO, GestorBonos.obtenerEstado(bd, cliente, INICIO.plusDays(10)));
    }

    @Test public void renovacionesConservanHistorialYNoOcultanBonoActivo() {
        long primero = GestorBonos.asignar(bd, token, admin, cliente, TipoBono.MENSUAL, INICIO, 3000);
        long segundo = GestorBonos.renovar(bd, token, admin, cliente, TipoBono.TRIMESTRAL, INICIO.plusDays(1), 8000);
        GestorBonos.renovar(bd, token, admin, cliente, TipoBono.ANUAL, INICIO.plusDays(2), 25000);
        List<Bono> historial = GestorBonos.obtenerHistorial(bd, cliente);
        assertEquals(3, historial.size());
        assertEquals(primero, historial.get(2).getIdBono());
        assertEquals("2026-02-28", historial.get(2).getFechaFin());
        assertEquals(3000, historial.get(2).getImportePagadoCentimos());
        assertEquals(segundo, historial.get(1).getIdBono());
        assertEquals("2026-02-28", historial.get(1).getFechaInicio());
        assertEquals("2026-05-28", historial.get(0).getFechaInicio());
        assertEquals("2027-05-28", GestorBonos.obtenerUltimo(bd, cliente).getFechaFin());
        assertEquals(EstadoBono.ACTIVO, GestorBonos.obtenerEstado(bd, cliente, INICIO));
        assertEquals(EstadoBono.ACTIVO, GestorBonos.obtenerEstado(bd, cliente, LocalDate.of(2026, 2, 28)));
        assertEquals(EstadoBono.ACTIVO, GestorBonos.obtenerEstado(bd, cliente, LocalDate.of(2027, 5, 27)));
        assertEquals(EstadoBono.CADUCADO, GestorBonos.obtenerEstado(bd, cliente, LocalDate.of(2027, 5, 28)));
    }

    @Test public void renovarTrasCaducarNoCubreElHuecoYSoloAfectaAlCliente() {
        GestorBonos.asignar(bd, token, admin, cliente, TipoBono.DIEZ_DIAS, INICIO, 0);
        LocalDate renovacion = INICIO.plusDays(20);
        GestorBonos.renovar(bd, token, admin, cliente, TipoBono.MENSUAL, renovacion, 3000);
        assertEquals(renovacion.toString(), GestorBonos.obtenerUltimo(bd, cliente).getFechaInicio());
        assertEquals(EstadoBono.CADUCADO, GestorBonos.obtenerEstado(bd, cliente, renovacion.minusDays(1)));
        assertEquals(EstadoBono.ACTIVO, GestorBonos.obtenerEstado(bd, cliente, renovacion));
        assertEquals(EstadoBono.SIN_BONO, GestorBonos.obtenerEstado(bd, crearUsuario("otro", false), renovacion));
    }

    @Test public void erroresNoInsertanFilasYSeCompruebanPermisos() {
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.renovar(bd, token, admin, cliente, TipoBono.MENSUAL, INICIO, 1));
        assertThrows(SecurityException.class, () -> GestorBonos.asignar(bd, "incorrecto", admin, cliente, TipoBono.MENSUAL, INICIO, 1));
        String tokenCliente = SesionPrueba.token(bd, cliente, CLAVE);
        assertThrows(SecurityException.class, () -> GestorBonos.asignar(bd, tokenCliente, cliente, cliente, TipoBono.MENSUAL, INICIO, 1));
        // La aplicación solo mantiene una sesión: volver a autenticar al administrador.
        token = SesionPrueba.token(bd, admin, CLAVE);
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.asignar(bd, token, admin, admin, TipoBono.MENSUAL, INICIO, 1));
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.asignar(bd, token, admin, 999, TipoBono.MENSUAL, INICIO, 1));
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.asignar(bd, token, admin, cliente, TipoBono.MENSUAL, INICIO, -1));
        assertTrue(GestorBonos.obtenerHistorial(bd, cliente).isEmpty());
        GestorBonos.asignar(bd, token, admin, cliente, TipoBono.MENSUAL, INICIO, 1);
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.asignar(bd, token, admin, cliente, TipoBono.MENSUAL, INICIO.plusDays(1), 1));
        assertEquals(1, GestorBonos.obtenerHistorial(bd, cliente).size());
        bd.getOpenHelper().getWritableDatabase().execSQL("UPDATE usuarios SET estadoCuenta = 'PENDIENTE' WHERE idUsuario = ?", new Object[]{cliente});
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.renovar(bd, token, admin, cliente, TipoBono.MENSUAL, INICIO, 1));
    }

    @Test public void asignacionesSimultaneasNoSolapanPeriodos() throws Exception {
        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        Callable<Boolean> asignacion = () -> {
            inicio.await();
            try {
                GestorBonos.asignar(bd, token, admin, cliente, TipoBono.MENSUAL, INICIO, 3000);
                return true;
            } catch (IllegalArgumentException esperado) {
                return false;
            }
        };
        try {
            Future<Boolean> primera = ejecutor.submit(asignacion);
            Future<Boolean> segunda = ejecutor.submit(asignacion);
            inicio.countDown();
            assertNotEquals(primera.get(15, TimeUnit.SECONDS), segunda.get(15, TimeUnit.SECONDS));
            assertEquals(1, GestorBonos.obtenerHistorial(bd, cliente).size());
        } finally {
            ejecutor.shutdownNow();
        }
    }

    private int crearUsuario(String nombre, boolean administrador) {
        Usuario usuario = new Usuario();
        usuario.setNombre(nombre);
        usuario.setEmail(nombre + "@bonos.test");
        usuario.setEsAdministrador(administrador);
        String sal = SeguridadContrasenas.generarSal();
        usuario.setSalContrasena(sal);
        usuario.setContrasenaHash(SeguridadContrasenas.generarHash(CLAVE, sal));
        return (int) bd.usuarioDao().insertar(usuario);
    }

    @Test public void fichaRechazaConfirmacionesRepetidasSinCrearOtraRenovacion() {
        long primero = GestorBonos.guardarDesdeFicha(bd, token, admin, cliente, 0,
                TipoBono.MENSUAL, INICIO, 3050);
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.guardarDesdeFicha(bd,
                token, admin, cliente, 0, TipoBono.MENSUAL, INICIO, 3050));
        GestorBonos.guardarDesdeFicha(bd, token, admin, cliente, primero,
                TipoBono.TRIMESTRAL, INICIO, 8000);
        assertThrows(IllegalArgumentException.class, () -> GestorBonos.guardarDesdeFicha(bd,
                token, admin, cliente, primero, TipoBono.TRIMESTRAL, INICIO, 8000));
        assertEquals(2, GestorBonos.obtenerHistorial(bd, cliente).size());
        assertEquals("2026-02-28", GestorBonos.obtenerUltimo(bd, cliente).getFechaInicio());
    }

    @Test public void fichaCompruebaPermisosAunqueLaConfirmacionSigaAbierta() {
        bd.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET estadoCuenta = 'RECHAZADA' WHERE idUsuario = ?", new Object[]{admin});
        assertThrows(SecurityException.class, () -> GestorBonos.guardarDesdeFicha(bd,
                token, admin, cliente, 0, TipoBono.MENSUAL, INICIO, 100));
        assertTrue(GestorBonos.obtenerHistorial(bd, cliente).isEmpty());
    }

    @Test public void consultaPropiaDistingueSinBonoActivoYCaducadoEnElFinExclusivo() {
        String tokenCliente = SesionPrueba.token(bd, cliente, CLAVE);
        GestorBonos.ConsultaCliente sinBono = GestorBonos.consultarMiBono(bd, tokenCliente, cliente, INICIO);
        assertEquals(EstadoBono.SIN_BONO, sinBono.estado);
        assertNull(sinBono.bono);
        bd.bonoDao().insertar(GestorBonos.crearBono(cliente, TipoBono.DIEZ_DIAS, INICIO, 1234));
        GestorBonos.ConsultaCliente activo = GestorBonos.consultarMiBono(bd, tokenCliente, cliente, INICIO.plusDays(9));
        assertEquals(EstadoBono.ACTIVO, activo.estado);
        assertEquals(cliente, activo.bono.getIdUsuario());
        assertEquals(1234, activo.bono.getImportePagadoCentimos());
        GestorBonos.ConsultaCliente caducado = GestorBonos.consultarMiBono(bd, tokenCliente, cliente, INICIO.plusDays(10));
        assertEquals(EstadoBono.CADUCADO, caducado.estado);
        assertEquals(activo.bono.getIdBono(), caducado.bono.getIdBono());
    }

    @Test public void consultaNoPermiteLeerOtroClienteNiReutilizarTokenTrasCambiarSesion() {
        int otro = crearUsuario("otro", false);
        bd.bonoDao().insertar(GestorBonos.crearBono(cliente, TipoBono.MENSUAL, INICIO, 1000));
        bd.bonoDao().insertar(GestorBonos.crearBono(otro, TipoBono.ANUAL, INICIO, 2000));
        String tokenCliente = SesionPrueba.token(bd, cliente, CLAVE);
        assertThrows(SecurityException.class, () -> GestorBonos.consultarMiBono(bd, tokenCliente, otro, INICIO));
        String tokenOtro = SesionPrueba.token(bd, otro, CLAVE);
        assertEquals(2000, GestorBonos.consultarMiBono(bd, tokenOtro, otro, INICIO).bono.getImportePagadoCentimos());
        assertThrows(SecurityException.class, () -> GestorBonos.consultarMiBono(bd, tokenCliente, cliente, INICIO));
        assertEquals(1, bd.bonoDao().obtenerHistorial(cliente).size());
        assertEquals(1, bd.bonoDao().obtenerHistorial(otro).size());
    }

    @Test public void consultaEligeVigenteAunqueHayaRenovacionFuturaYElProximoSiNoHaEmpezado() {
        long primero = bd.bonoDao().insertar(GestorBonos.crearBono(cliente, TipoBono.DIEZ_DIAS, INICIO, 1000));
        bd.bonoDao().insertar(GestorBonos.crearBono(cliente, TipoBono.MENSUAL, INICIO.plusDays(10), 2000));
        String tokenCliente = SesionPrueba.token(bd, cliente, CLAVE);
        assertEquals(primero, GestorBonos.consultarMiBono(bd, tokenCliente, cliente, INICIO).bono.getIdBono());
        GestorBonos.ConsultaCliente futuro = GestorBonos.consultarMiBono(bd, tokenCliente, cliente, INICIO.minusDays(1));
        assertEquals(EstadoBono.SIN_BONO, futuro.estado);
        assertEquals(primero, futuro.bono.getIdBono());
    }

    @Test public void consultaCaducadaMuestraUltimoTerminadoAunqueExistaUnBonoFuturo() {
        long primero = bd.bonoDao().insertar(GestorBonos.crearBono(cliente, TipoBono.DIEZ_DIAS, INICIO, 1000));
        bd.bonoDao().insertar(GestorBonos.crearBono(cliente, TipoBono.MENSUAL, INICIO.plusDays(20), 2000));
        String tokenCliente = SesionPrueba.token(bd, cliente, CLAVE);
        GestorBonos.ConsultaCliente consulta = GestorBonos.consultarMiBono(bd, tokenCliente, cliente, INICIO.plusDays(15));
        assertEquals(EstadoBono.CADUCADO, consulta.estado);
        assertEquals(primero, consulta.bono.getIdBono());
    }

    @Test public void consultaNoAdmiteAdministradorNiClienteInactivo() {
        assertThrows(SecurityException.class, () -> GestorBonos.consultarMiBono(bd, token, admin, INICIO));
        String tokenCliente = SesionPrueba.token(bd, cliente, CLAVE);
        bd.getOpenHelper().getWritableDatabase().execSQL("UPDATE usuarios SET estadoCuenta = 'RECHAZADA' WHERE idUsuario = ?", new Object[]{cliente});
        assertThrows(SecurityException.class, () -> GestorBonos.consultarMiBono(bd, tokenCliente, cliente, INICIO));
    }
}
