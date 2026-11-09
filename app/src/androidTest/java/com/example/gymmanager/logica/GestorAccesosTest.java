package com.example.gymmanager.logica;

import android.content.Context;
import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.gymmanager.SesionPrueba;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Acceso;
import com.example.gymmanager.modelo.TipoBono;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;
import org.junit.*;
import org.junit.runner.RunWith;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class GestorAccesosTest {
    private GymManagerDatabase bd;
    private int admin;
    private int cliente;
    private String token;
    private String qr;
    private static final long AHORA = ValidacionesClase.inicioEnMillis("29/10/2026", "12:00");

    @Before public void preparar() {
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        bd = Room.inMemoryDatabaseBuilder(contexto, GymManagerDatabase.class).build();
        admin = usuario(true, "admin@torno.test");
        cliente = usuario(false, "cliente@torno.test");
        qr = bd.usuarioDao().buscarPorId(cliente).getCodigoQr();
        token = SesionPrueba.token(bd, admin);
    }

    @After public void cerrar() { SesionActual.cerrar(); bd.close(); }

    private int usuario(boolean administrador, String correo) {
        Usuario usuario = new Usuario();
        SesionPrueba.preparar(usuario);
        usuario.setEmail(correo);
        usuario.setNombre("Usuario del torno");
        usuario.setCodigoQr(CodigoQr.generarCodigo());
        usuario.setEsAdministrador(administrador);
        return (int) bd.usuarioDao().insertar(usuario);
    }

    private void bono(String inicio) {
        bd.bonoDao().insertar(GestorBonos.crearBono(cliente, TipoBono.DIEZ_DIAS,
                LocalDate.parse(inicio), 0));
    }

    private GestorAccesos.Resultado leer() {
        return GestorAccesos.registrar(bd, admin, token, qr, UUID.randomUUID().toString(), AHORA);
    }

    @Test public void bonoActivoRegistraEntradaConFechaHora() {
        bono("2026-10-29");
        GestorAccesos.Resultado resultado = leer();
        assertTrue(resultado.permitido);
        assertEquals(Acceso.ENTRADA, resultado.movimiento.tipo);
        assertEquals(AHORA, resultado.movimiento.fechaHoraMillis);
        assertEquals(cliente, resultado.movimiento.idUsuario);
        assertEquals(1, bd.accesoDao().obtenerPorUsuario(cliente).size());
    }

    @Test public void lecturasNuevasAlternanEntradaSalidaEntrada() {
        bono("2026-10-29");
        assertEquals(Acceso.ENTRADA, leer().movimiento.tipo);
        assertEquals(Acceso.SALIDA, leer().movimiento.tipo);
        assertEquals(Acceso.ENTRADA, leer().movimiento.tipo);
    }

    @Test public void qrInventadoOFormatoIncorrectoNoRegistra() {
        bono("2026-10-29");
        for (String falso : new String[]{null, "", "cliente@torno.test", "gymmanager:qr:1", CodigoQr.generarCodigo()}) {
            assertFalse(GestorAccesos.registrar(bd, admin, token, falso, UUID.randomUUID().toString(), AHORA).permitido);
        }
        assertTrue(bd.accesoDao().obtenerPorUsuario(cliente).isEmpty());
    }

    @Test public void qrDeAdministradorNoSirveComoCliente() {
        assertFalse(GestorAccesos.registrar(bd, admin, token, bd.usuarioDao().buscarPorId(admin).getCodigoQr(),
                UUID.randomUUID().toString(), AHORA).permitido);
        assertTrue(bd.accesoDao().obtenerPorUsuario(admin).isEmpty());
    }

    @Test public void sinBonoNoRegistra() {
        assertFalse(leer().permitido);
        assertTrue(bd.accesoDao().obtenerPorUsuario(cliente).isEmpty());
    }

    @Test public void bonoCaducadoEnFinExclusivoNoRegistra() {
        bono("2026-10-19");
        assertFalse(leer().permitido);
        assertTrue(bd.accesoDao().obtenerPorUsuario(cliente).isEmpty());
    }

    @Test public void bonoFuturoNoAutoriza() {
        bono("2026-10-30");
        assertFalse(leer().permitido);
        assertTrue(bd.accesoDao().obtenerPorUsuario(cliente).isEmpty());
    }

    @Test public void renovacionFuturaNoOcultaBonoActivo() {
        bono("2026-10-20");
        bono("2026-10-30");
        assertTrue(leer().permitido); // Último día válido del primer bono.
    }

    @Test public void cuentaPendienteORechazadaNoRegistraNiCambiaPresencia() {
        bono("2026-10-29");
        assertEquals(Acceso.ENTRADA, leer().movimiento.tipo);
        for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            bd.getOpenHelper().getWritableDatabase().execSQL("UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = ?",
                    new Object[]{estado, cliente});
            assertFalse(leer().permitido);
        }
        bd.getOpenHelper().getWritableDatabase().execSQL("UPDATE usuarios SET estadoCuenta = 'ACTIVA' WHERE idUsuario = ?",
                new Object[]{cliente});
        assertEquals(Acceso.SALIDA, leer().movimiento.tipo);
        assertEquals(2, bd.accesoDao().obtenerPorUsuario(cliente).size());
    }

    @Test public void clienteNoPuedeOperarElTornoAunqueTengaToken() {
        bono("2026-10-29");
        String tokenCliente = SesionPrueba.token(bd, cliente);
        GestorAccesos.Resultado resultado = GestorAccesos.registrar(bd, cliente, tokenCliente, qr,
                UUID.randomUUID().toString(), AHORA);
        assertFalse(resultado.sesionValida);
        assertFalse(resultado.permitido);
        assertTrue(bd.accesoDao().obtenerPorUsuario(cliente).isEmpty());
    }

    @Test public void sesionCerradaInventadaOAdministradorInactivoNoRegistra() {
        bono("2026-10-29");
        assertFalse(GestorAccesos.registrar(bd, admin, "inventado", qr, UUID.randomUUID().toString(), AHORA).sesionValida);
        bd.getOpenHelper().getWritableDatabase().execSQL("UPDATE usuarios SET estadoCuenta = 'RECHAZADA' WHERE idUsuario = ?",
                new Object[]{admin});
        assertFalse(leer().sesionValida);
        SesionActual.cerrar();
        assertFalse(leer().sesionValida);
        assertTrue(bd.accesoDao().obtenerPorUsuario(cliente).isEmpty());
    }

    @Test public void revocarCredencialesDeAdministradorInvalidaElTorno() {
        bono("2026-10-29");
        bd.getOpenHelper().getWritableDatabase().execSQL("UPDATE usuarios SET versionCredenciales = versionCredenciales + 1 WHERE idUsuario = ?",
                new Object[]{admin});
        assertFalse(leer().sesionValida);
        assertTrue(bd.accesoDao().obtenerPorUsuario(cliente).isEmpty());
    }

    @Test public void entregasSimultaneasDeMismaLecturaNoDuplicanNiAlternan() throws Exception {
        bono("2026-10-29");
        String lectura = UUID.randomUUID().toString();
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        CountDownLatch inicio = new CountDownLatch(1);
        Callable<GestorAccesos.Resultado> tarea = () -> {
            inicio.await();
            return GestorAccesos.registrar(bd, admin, token, qr, lectura, AHORA);
        };
        try {
            Future<GestorAccesos.Resultado> a = hilos.submit(tarea);
            Future<GestorAccesos.Resultado> b = hilos.submit(tarea);
            inicio.countDown();
            assertEquals(a.get(15, TimeUnit.SECONDS).movimiento.idAcceso,
                    b.get(15, TimeUnit.SECONDS).movimiento.idAcceso);
            List<Acceso> movimientos = bd.accesoDao().obtenerPorUsuario(cliente);
            assertEquals(1, movimientos.size());
            assertEquals(Acceso.ENTRADA, movimientos.get(0).tipo);
        } finally { hilos.shutdownNow(); }
    }

    @Test public void insercionFallidaNoConsumeUnaEntrada() {
        bono("2026-10-29");
        bd.getOpenHelper().getWritableDatabase().execSQL("CREATE TRIGGER fallo_acceso BEFORE INSERT ON accesos BEGIN SELECT RAISE(ABORT, 'fallo simulado'); END");
        assertThrows(RuntimeException.class, this::leer);
        assertTrue(bd.accesoDao().obtenerPorUsuario(cliente).isEmpty());
        bd.getOpenHelper().getWritableDatabase().execSQL("DROP TRIGGER fallo_acceso");
        assertEquals(Acceso.ENTRADA, leer().movimiento.tipo);
    }

    @Test public void lecturaInvalidaNoInserta() {
        bono("2026-10-29");
        assertFalse(GestorAccesos.registrar(bd, admin, token, qr, "", AHORA).permitido);
        assertTrue(bd.accesoDao().obtenerPorUsuario(cliente).isEmpty());
    }
}
