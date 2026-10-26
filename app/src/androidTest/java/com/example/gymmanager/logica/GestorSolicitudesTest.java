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
import com.example.gymmanager.seguridad.SeguridadContrasenas;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

// Solo Room en memoria; nunca abre gymmanager.db ni cambia cuentas de demostración.
@RunWith(AndroidJUnit4.class)
public class GestorSolicitudesTest {

    private static final String CLAVE = "Clave de solicitud 34!";
    private GymManagerDatabase baseDatos;
    private int administrador;
    private String sal;
    private String hash;

    @Before
    public void preparar() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        baseDatos = Room.inMemoryDatabaseBuilder(contexto, GymManagerDatabase.class).build();
        sal = SeguridadContrasenas.generarSal();
        hash = SeguridadContrasenas.generarHash(CLAVE, sal);
        administrador = usuario("Administrador", true, Usuario.ACTIVA);
    }

    @After
    public void cerrar() {
        baseDatos.close();
    }

    @Test
    public void listaSoloClientesPendientesOrdenadosYConSusDatos() {
        int zoe = usuario("Zoe", false, Usuario.PENDIENTE);
        int ana = usuario("Ana", false, Usuario.PENDIENTE);
        usuario("Activo", false, Usuario.ACTIVA);
        usuario("Rechazado", false, Usuario.RECHAZADA);
        usuario("Administrador pendiente", true, Usuario.PENDIENTE);
        List<Usuario> pendientes = GestorSolicitudes.obtenerPendientes(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador);
        assertNotNull(pendientes);
        assertEquals(2, pendientes.size());
        assertEquals(ana, pendientes.get(0).getIdUsuario());
        assertEquals(zoe, pendientes.get(1).getIdUsuario());
        assertEquals("Ana@example.test", pendientes.get(0).getEmail());
        assertEquals("600123456", pendientes.get(0).getTelefono());
    }

    @Test
    public void aprobarCambiaSoloEstadoYConservaCredencialesQrClaseYReserva() {
        comprobarConservacion(true);
    }

    @Test
    public void rechazarCambiaSoloEstadoYConservaCredencialesQrClaseYReserva() {
        comprobarConservacion(false);
    }

    private void comprobarConservacion(boolean aprobar) {
        int cliente = usuario("Cliente", false, Usuario.PENDIENTE);
        Usuario anterior = baseDatos.usuarioDao().buscarPorId(cliente);
        Clase clase = new Clase();
        clase.setNombre("Clase que se conserva");
        clase.setFecha("21/10/2035");
        clase.setHora("19:00");
        clase.setCapacidad(5);
        int idClase = (int) baseDatos.claseDao().insertar(clase);
        Reserva reserva = new Reserva();
        reserva.setIdUsuario(cliente);
        reserva.setIdClase(idClase);
        int idReserva = (int) baseDatos.reservaDao().insertar(reserva);
        assertEquals(aprobar ? R.string.solicitud_aprobada : R.string.solicitud_rechazada,
                aprobar ? GestorSolicitudes.aprobar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, cliente)
                        : GestorSolicitudes.rechazar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, cliente));
        Usuario posterior = baseDatos.usuarioDao().buscarPorId(cliente);
        assertEquals(aprobar ? Usuario.ACTIVA : Usuario.RECHAZADA, posterior.getEstadoCuenta());
        assertEquals(anterior.getIdUsuario(), posterior.getIdUsuario());
        assertEquals(anterior.getNombre(), posterior.getNombre());
        assertEquals(anterior.getEmail(), posterior.getEmail());
        assertEquals(anterior.getTelefono(), posterior.getTelefono());
        assertEquals(anterior.getContrasenaHash(), posterior.getContrasenaHash());
        assertEquals(anterior.getSalContrasena(), posterior.getSalContrasena());
        assertEquals(anterior.getCodigoQr(), posterior.getCodigoQr());
        assertFalse(posterior.getEsAdministrador());
        assertTrue(SeguridadContrasenas.comprobarContrasena(CLAVE,
                posterior.getContrasenaHash(), posterior.getSalContrasena()));
        Reserva conservada = baseDatos.reservaDao().obtenerPorUsuario(cliente).get(0);
        assertEquals(idReserva, conservada.getIdReserva());
        assertEquals(cliente, conservada.getIdUsuario());
        assertEquals(idClase, conservada.getIdClase());
        Clase conservadaClase = baseDatos.claseDao().buscarPorId(idClase);
        assertEquals("Clase que se conserva", conservadaClase.getNombre());
        assertEquals("21/10/2035", conservadaClase.getFecha());
        assertEquals("19:00", conservadaClase.getHora());
        assertEquals(5, conservadaClase.getCapacidad());
        assertTrue(GestorSolicitudes.obtenerPendientes(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador).isEmpty());
        Usuario actor = baseDatos.usuarioDao().buscarPorId(administrador);
        assertTrue(actor.estaActiva());
        assertTrue(actor.getEsAdministrador());
        assertEquals(hash, actor.getContrasenaHash());
    }

    @Test
    public void soloAdministradorActivoPuedeListarAprobarORechazar() {
        int cliente = usuario("Solicitud", false, Usuario.PENDIENTE);
        int[] actores = {0, -1, 99999,
                usuario("Cliente activo", false, Usuario.ACTIVA),
                usuario("Cliente pendiente", false, Usuario.PENDIENTE),
                usuario("Cliente rechazado", false, Usuario.RECHAZADA),
                usuario("Admin pendiente", true, Usuario.PENDIENTE),
                usuario("Admin rechazado", true, Usuario.RECHAZADA)};
        for (int actor : actores) {
            assertNull(GestorSolicitudes.obtenerPendientes(baseDatos, SesionPrueba.token(baseDatos, actor, CLAVE), actor));
            assertEquals(R.string.acceso_solo_administrador,
                    GestorSolicitudes.aprobar(baseDatos, SesionPrueba.token(baseDatos, actor, CLAVE), actor, cliente));
            assertEquals(R.string.acceso_solo_administrador,
                    GestorSolicitudes.rechazar(baseDatos, SesionPrueba.token(baseDatos, actor, CLAVE), actor, cliente));
            assertEquals(Usuario.PENDIENTE, baseDatos.usuarioDao().buscarPorId(cliente).getEstadoCuenta());
        }
    }

    @Test
    public void administradorNoPuedeResolverSuPropiaCuenta() {
        assertEquals(R.string.solicitud_propia_no_permitida,
                GestorSolicitudes.aprobar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, administrador));
        assertEquals(R.string.solicitud_propia_no_permitida,
                GestorSolicitudes.rechazar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, administrador));
        assertTrue(baseDatos.usuarioDao().buscarPorId(administrador).estaActiva());
    }

    @Test
    public void noResuelveUsuariosInexistentesNiCuentasAdministradoras() {
        for (int cliente : new int[]{0, -1, 99999,
                usuario("Admin activo", true, Usuario.ACTIVA),
                usuario("Admin pendiente", true, Usuario.PENDIENTE),
                usuario("Admin rechazado", true, Usuario.RECHAZADA)}) {
            Usuario anterior = baseDatos.usuarioDao().buscarPorId(cliente);
            assertEquals(R.string.solicitud_no_disponible,
                    GestorSolicitudes.aprobar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, cliente));
            assertEquals(R.string.solicitud_no_disponible,
                    GestorSolicitudes.rechazar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, cliente));
            if (anterior != null) {
                assertEquals(anterior.getEstadoCuenta(), baseDatos.usuarioDao().buscarPorId(cliente).getEstadoCuenta());
            }
        }
    }

    @Test
    public void noRepiteDecisionesNiRevierteEstadosActivosRechazadosODesconocidos() {
        int aprobado = usuario("Aprobado", false, Usuario.PENDIENTE);
        int rechazado = usuario("Rechazado", false, Usuario.PENDIENTE);
        assertEquals(R.string.solicitud_aprobada, GestorSolicitudes.aprobar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, aprobado));
        assertEquals(R.string.solicitud_rechazada, GestorSolicitudes.rechazar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, rechazado));
        int desconocido = usuario("Estado desconocido", false, "DESCONOCIDO");
        for (int cliente : new int[]{aprobado, rechazado, desconocido}) {
            String anterior = baseDatos.usuarioDao().buscarPorId(cliente).getEstadoCuenta();
            assertEquals(R.string.solicitud_ya_resuelta, GestorSolicitudes.aprobar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, cliente));
            assertEquals(R.string.solicitud_ya_resuelta, GestorSolicitudes.rechazar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, cliente));
            assertEquals(anterior, baseDatos.usuarioDao().buscarPorId(cliente).getEstadoCuenta());
        }
    }

    @Test
    public void vuelveAComprobarPermisosAlConfirmarUnaListaAnterior() {
        int cliente = usuario("Cliente", false, Usuario.PENDIENTE);
        assertEquals(1, GestorSolicitudes.obtenerPendientes(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador).size());
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = ?",
                new Object[]{Usuario.RECHAZADA, administrador});
        assertEquals(R.string.acceso_solo_administrador, GestorSolicitudes.aprobar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, cliente));
        assertEquals(Usuario.PENDIENTE, baseDatos.usuarioDao().buscarPorId(cliente).getEstadoCuenta());
    }

    @Test
    public void dosDecisionesSimultaneasSoloResuelvenUnaVez() throws Exception {
        int cliente = usuario("Cliente", false, Usuario.PENDIENTE);
        ExecutorService ejecutor = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        try {
            Future<Integer> aprobar = ejecutor.submit(() -> { inicio.await(); return GestorSolicitudes.aprobar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, cliente); });
            Future<Integer> rechazar = ejecutor.submit(() -> { inicio.await(); return GestorSolicitudes.rechazar(baseDatos, SesionPrueba.token(baseDatos, administrador, CLAVE), administrador, cliente); });
            inicio.countDown();
            int resultadoAprobar = aprobar.get(15, TimeUnit.SECONDS);
            int resultadoRechazar = rechazar.get(15, TimeUnit.SECONDS);
            String estado = baseDatos.usuarioDao().buscarPorId(cliente).getEstadoCuenta();
            assertTrue((resultadoAprobar == R.string.solicitud_aprobada
                    && resultadoRechazar == R.string.solicitud_ya_resuelta && Usuario.ACTIVA.equals(estado))
                    || (resultadoRechazar == R.string.solicitud_rechazada
                    && resultadoAprobar == R.string.solicitud_ya_resuelta && Usuario.RECHAZADA.equals(estado)));
        } finally {
            ejecutor.shutdownNow();
            assertTrue(ejecutor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    private int usuario(String nombre, boolean admin, String estado) {
        Usuario usuario = new Usuario();
        usuario.setNombre(nombre);
        usuario.setEmail(nombre + "@example.test");
        usuario.setTelefono("600123456");
        usuario.setEsAdministrador(admin);
        usuario.setEstadoCuenta(estado);
        usuario.setContrasenaHash(hash);
        usuario.setSalContrasena(sal);
        usuario.setCodigoQr(CodigoQr.generarCodigo());
        return (int) baseDatos.usuarioDao().insertar(usuario);
    }
}
