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
import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.seguridad.PermisoRestablecimiento;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.Assert.*;

// Base en memoria: nunca abre gymmanager.db. El reloj se pasa como parámetro.
@RunWith(AndroidJUnit4.class)
public class GestorContrasenasTest {

    private static final long AHORA = 1_900_000_000_000L;
    private static final String NUEVA = "Mi clave nueva 2026";
    private GymManagerDatabase db;
    private int admin, cliente, clase, reserva;
    private String qrCliente;

    @Before public void preparar() {
        SesionActual.cerrar();
        Context contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        db = Room.inMemoryDatabaseBuilder(contexto, GymManagerDatabase.class).build();
        admin = usuario(true, Usuario.ACTIVA, "admin");
        cliente = usuario(false, Usuario.ACTIVA, "cliente");
        qrCliente = db.usuarioDao().buscarPorId(cliente).getCodigoQr();
        Clase nueva = new Clase(); nueva.setNombre("Pilates"); nueva.setFecha("21/10/2035");
        nueva.setHora("19:00"); nueva.setCapacidad(5);
        clase = (int) db.claseDao().insertar(nueva);
        Reserva existente = new Reserva(); existente.setIdUsuario(cliente); existente.setIdClase(clase);
        reserva = (int) db.reservaDao().insertar(existente);
    }

    @After public void cerrar() { SesionActual.cerrar(); db.close(); }

    private int usuario(boolean administrador, String estado, String nombre) {
        Usuario u = new Usuario(); u.setNombre(nombre); u.setEmail(nombre + "@example.test");
        u.setEsAdministrador(administrador); u.setEstadoCuenta(estado);
        u.setCodigoQr(CodigoQr.generarCodigo()); SesionPrueba.preparar(u);
        return (int) db.usuarioDao().insertar(u);
    }

    private GestorContrasenas.Resultado restablecer(int idCliente) {
        return GestorContrasenas.restablecer(db, SesionPrueba.token(db, admin), admin,
                SesionPrueba.CLAVE, idCliente, AHORA);
    }

    // Entra con la temporal y devuelve el permiso de cambio (nunca una sesión normal).
    private String entrarConTemporal(String temporal, long momento) {
        assertEquals(SesionActual.Acceso.CAMBIO_OBLIGATORIO,
                SesionActual.autenticar(db.usuarioDao().buscarPorId(cliente), temporal, momento));
        assertNull(SesionActual.getToken());
        return SesionActual.getTokenCambio();
    }

    @Test public void permisoCanceladoConservaLasCredencialesEnRoom() {
        Usuario antes = db.usuarioDao().buscarPorId(cliente);
        String token = SesionPrueba.token(db, admin);
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        permiso.cancelar();
        GestorContrasenas.Resultado resultado = GestorContrasenas.restablecer(db, token, admin,
                SesionPrueba.CLAVE, cliente, AHORA, permiso);
        assertEquals(R.string.restablecer_cancelado, resultado.mensaje);
        assertNull(resultado.contrasenaTemporal);
        Usuario despues = db.usuarioDao().buscarPorId(cliente);
        assertEquals(antes.getContrasenaHash(), despues.getContrasenaHash());
        assertEquals(antes.getSalContrasena(), despues.getSalContrasena());
        assertEquals(antes.getVersionCredenciales(), despues.getVersionCredenciales());
        assertEquals(antes.getDebeCambiarContrasena(), despues.getDebeCambiarContrasena());
    }

    @Test public void confirmarYCancelarDespuesNoRevierteNiRepiteLaEmision() {
        int version = db.usuarioDao().buscarPorId(cliente).getVersionCredenciales();
        String token = SesionPrueba.token(db, admin);
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        GestorContrasenas.Resultado resultado = GestorContrasenas.restablecer(db, token, admin,
                SesionPrueba.CLAVE, cliente, AHORA, permiso);
        assertEquals(R.string.restablecer_correcto, resultado.mensaje);
        assertNotNull(resultado.contrasenaTemporal);
        permiso.cancelar();
        GestorContrasenas.Resultado repetido = GestorContrasenas.restablecer(db, token, admin,
                SesionPrueba.CLAVE, cliente, AHORA, permiso);
        assertEquals(R.string.restablecer_cancelado, repetido.mensaje);
        assertNull(repetido.contrasenaTemporal);
        assertEquals(version + 1, db.usuarioDao().buscarPorId(cliente).getVersionCredenciales());
        assertTrue(db.usuarioDao().buscarPorId(cliente).getDebeCambiarContrasena());
    }

    @Test public void restablecerYCambiarConservaDatosEInvalidaSesionesAntiguas() {
        Usuario antes = db.usuarioDao().buscarPorId(cliente);
        String sesionCliente = SesionPrueba.token(db, cliente);
        assertNotNull(sesionCliente);

        GestorContrasenas.Resultado resultado = restablecer(cliente);
        assertEquals(R.string.restablecer_correcto, resultado.mensaje);
        String temporal = resultado.contrasenaTemporal;
        assertEquals(20, temporal.length());
        Usuario emitido = db.usuarioDao().buscarPorId(cliente);
        assertTrue(emitido.getDebeCambiarContrasena());
        assertEquals(AHORA + GestorContrasenas.DURACION_TEMPORAL, emitido.getContrasenaTemporalHasta());
        assertEquals(antes.getVersionCredenciales() + 1, emitido.getVersionCredenciales());
        assertNotEquals(antes.getSalContrasena(), emitido.getSalContrasena());
        assertNotEquals(temporal, emitido.getContrasenaHash());
        // La sesión anterior del cliente y su contraseña anterior dejan de servir.
        assertFalse(SesionActual.esValida(emitido, sesionCliente));
        assertEquals(SesionActual.Acceso.CREDENCIALES_INCORRECTAS,
                SesionActual.autenticar(emitido, SesionPrueba.CLAVE, AHORA));

        String cambio = entrarConTemporal(temporal, AHORA + 1);
        // Mientras el cambio sea obligatorio no hay reservas ni recordatorios.
        assertEquals(GestorReservas.MENSAJE_SESION_NO_VALIDA, GestorReservas.cancelar(db, cambio, cliente, reserva));
        assertEquals(-1, SesionActual.versionAutenticada(cliente, cambio));
        assertEquals(R.string.cambio_contrasena_correcto, GestorContrasenas.establecerContrasenaNueva(
                db, cambio, cliente, NUEVA, NUEVA, AHORA + 2));
        assertNull(SesionActual.getTokenCambio());

        Usuario despues = db.usuarioDao().buscarPorId(cliente);
        assertFalse(despues.getDebeCambiarContrasena());
        assertEquals(0L, despues.getContrasenaTemporalHasta());
        assertEquals(antes.getVersionCredenciales() + 2, despues.getVersionCredenciales());
        assertEquals(antes.getIdUsuario(), despues.getIdUsuario());
        assertEquals(antes.getNombre(), despues.getNombre());
        assertEquals(antes.getEmail(), despues.getEmail());
        assertFalse(despues.getEsAdministrador());
        assertEquals(Usuario.ACTIVA, despues.getEstadoCuenta());
        assertEquals(qrCliente, despues.getCodigoQr());
        assertEquals(reserva, db.reservaDao().obtenerPorUsuario(cliente).get(0).getIdReserva());
        assertEquals("Pilates", db.claseDao().buscarPorId(clase).getNombre());
        // La temporal no se puede reutilizar y la nueva da una sesión normal.
        assertEquals(SesionActual.Acceso.CREDENCIALES_INCORRECTAS,
                SesionActual.autenticar(despues, temporal, AHORA + 3));
        assertEquals(SesionActual.Acceso.NORMAL, SesionActual.autenticar(despues, NUEVA, AHORA + 3));
        assertTrue(SesionActual.esValida(despues, SesionActual.getToken()));
    }

    @Test public void soloAdministradorActivoAutenticadoYConSuContrasena() {
        int pendiente = usuario(false, Usuario.PENDIENTE, "pendiente");
        int rechazada = usuario(false, Usuario.RECHAZADA, "rechazada");
        int otroAdmin = usuario(true, Usuario.ACTIVA, "otroadmin");
        String token = SesionPrueba.token(db, admin);
        assertEquals(R.string.contrasena_administrador_incorrecta, GestorContrasenas.restablecer(
                db, token, admin, "Incorrecta 123456", cliente, AHORA).mensaje);
        assertEquals(R.string.acceso_solo_administrador, GestorContrasenas.restablecer(
                db, "inventado", admin, SesionPrueba.CLAVE, cliente, AHORA).mensaje);
        assertEquals(R.string.acceso_solo_administrador, GestorContrasenas.restablecer(
                db, null, admin, SesionPrueba.CLAVE, cliente, AHORA).mensaje);
        assertEquals(R.string.restablecer_propia_no_permitido, restablecer(admin).mensaje);
        assertEquals(R.string.cliente_no_disponible, restablecer(otroAdmin).mensaje);
        assertEquals(R.string.restablecer_solo_activas, restablecer(pendiente).mensaje);
        assertEquals(R.string.restablecer_solo_activas, restablecer(rechazada).mensaje);
        assertEquals(R.string.cliente_no_disponible, restablecer(9999).mensaje);
        // Un cliente autenticado no puede restablecer a otro cliente.
        int otroCliente = usuario(false, Usuario.ACTIVA, "otrocliente");
        assertEquals(R.string.acceso_solo_administrador, GestorContrasenas.restablecer(
                db, SesionPrueba.token(db, cliente), cliente, SesionPrueba.CLAVE, otroCliente, AHORA).mensaje);
        // Un administrador que deja de estar activo pierde el permiso aunque tenga token.
        String tokenAdmin = SesionPrueba.token(db, admin);
        db.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET estadoCuenta = 'RECHAZADA' WHERE idUsuario = ?", new Object[]{admin});
        assertEquals(R.string.acceso_solo_administrador, GestorContrasenas.restablecer(
                db, tokenAdmin, admin, SesionPrueba.CLAVE, cliente, AHORA).mensaje);
        for (int id : new int[]{cliente, pendiente, rechazada, otroAdmin, otroCliente}) {
            Usuario sinCambios = db.usuarioDao().buscarPorId(id);
            assertFalse(sinCambios.getDebeCambiarContrasena());
            assertEquals(0, sinCambios.getVersionCredenciales());
        }
    }

    @Test public void elDaoNoEmiteTemporalesParaAdministradoresNiCuentasNoActivas() {
        int pendiente = usuario(false, Usuario.PENDIENTE, "pendiente");
        assertEquals(0, db.usuarioDao().emitirContrasenaTemporal(admin, "h", "s", AHORA, 0));
        assertEquals(0, db.usuarioDao().emitirContrasenaTemporal(pendiente, "h", "s", AHORA, 0));
        assertEquals(0, db.usuarioDao().emitirContrasenaTemporal(cliente, "h", "s", AHORA, 7));
        assertEquals(0, db.usuarioDao().completarCambioContrasena(cliente, "h", "s", AHORA, 0));
    }

    @Test public void temporalCaducaALosTreintaMinutos() {
        String temporal = restablecer(cliente).contrasenaTemporal;
        long caducidad = AHORA + GestorContrasenas.DURACION_TEMPORAL;
        assertEquals(SesionActual.Acceso.TEMPORAL_CADUCADA,
                SesionActual.autenticar(db.usuarioDao().buscarPorId(cliente), temporal, caducidad));
        assertNull(SesionActual.getTokenCambio());
        // Si caduca con el formulario abierto, el cambio tampoco se acepta.
        String cambio = entrarConTemporal(temporal, caducidad - 1);
        assertEquals(R.string.contrasena_temporal_caducada, GestorContrasenas.establecerContrasenaNueva(
                db, cambio, cliente, NUEVA, NUEVA, caducidad));
        assertEquals(-1, SesionActual.versionCambio(cliente, cambio));
        assertTrue(db.usuarioDao().buscarPorId(cliente).getDebeCambiarContrasena());
    }

    @Test public void regenerarInvalidaLaTemporalYElPermisoAnteriores() {
        String primera = restablecer(cliente).contrasenaTemporal;
        String cambioAntiguo = entrarConTemporal(primera, AHORA + 1);
        SesionActual.cerrar();
        String segunda = restablecer(cliente).contrasenaTemporal;
        assertNotEquals(primera, segunda);
        assertEquals(SesionActual.Acceso.CREDENCIALES_INCORRECTAS,
                SesionActual.autenticar(db.usuarioDao().buscarPorId(cliente), primera, AHORA + 1));
        String cambio = entrarConTemporal(segunda, AHORA + 1);
        assertEquals(-1, SesionActual.versionCambio(cliente, cambioAntiguo));
        // Si la versión cambia en Room (otra emisión), el permiso en memoria ya no sirve.
        db.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET versionCredenciales = versionCredenciales + 1 WHERE idUsuario = ?",
                new Object[]{cliente});
        assertEquals(R.string.cambio_sesion_no_valida, GestorContrasenas.establecerContrasenaNueva(
                db, cambio, cliente, NUEVA, NUEVA, AHORA + 2));
        assertTrue(db.usuarioDao().buscarPorId(cliente).getDebeCambiarContrasena());
    }

    @Test public void validaLongitudConfirmacionYQueSeaDistintaDeLaTemporal() {
        String temporal = restablecer(cliente).contrasenaTemporal;
        String cambio = entrarConTemporal(temporal, AHORA + 1);
        assertEquals(R.string.registro_contrasena_invalida, GestorContrasenas.establecerContrasenaNueva(
                db, cambio, cliente, "Once letras", "Once letras", AHORA + 2));
        String larga = new String(new char[129]).replace('\0', 'a');
        assertEquals(R.string.registro_contrasena_invalida, GestorContrasenas.establecerContrasenaNueva(
                db, cambio, cliente, larga, larga, AHORA + 2));
        assertEquals(R.string.registro_confirmacion_invalida, GestorContrasenas.establecerContrasenaNueva(
                db, cambio, cliente, NUEVA, NUEVA + "x", AHORA + 2));
        assertEquals(R.string.cambio_igual_temporal, GestorContrasenas.establecerContrasenaNueva(
                db, cambio, cliente, temporal, temporal, AHORA + 2));
        assertEquals(R.string.cambio_sesion_no_valida, GestorContrasenas.establecerContrasenaNueva(
                db, "inventado", cliente, NUEVA, NUEVA, AHORA + 2));
        assertTrue(db.usuarioDao().buscarPorId(cliente).getDebeCambiarContrasena());
        // Con 12 caracteres exactos sí se acepta.
        String cambioNuevo = entrarConTemporal(temporal, AHORA + 3);
        assertEquals(R.string.cambio_contrasena_correcto, GestorContrasenas.establecerContrasenaNueva(
                db, cambioNuevo, cliente, "Doce letras!", "Doce letras!", AHORA + 4));
    }

    @Test public void dosCambiosSimultaneosSoloAplicanUno() throws Exception {
        String temporal = restablecer(cliente).contrasenaTemporal;
        String cambio = entrarConTemporal(temporal, AHORA + 1);
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> primero = hilos.submit(() -> {
                salida.await();
                return GestorContrasenas.establecerContrasenaNueva(db, cambio, cliente,
                        "Primera clave nueva", "Primera clave nueva", AHORA + 2);
            });
            Future<Integer> segundo = hilos.submit(() -> {
                salida.await();
                return GestorContrasenas.establecerContrasenaNueva(db, cambio, cliente,
                        "Segunda clave nueva", "Segunda clave nueva", AHORA + 2);
            });
            salida.countDown();
            int correctos = 0;
            for (int mensaje : new int[]{primero.get(), segundo.get()}) {
                if (mensaje == R.string.cambio_contrasena_correcto) correctos++;
                else assertEquals(R.string.cambio_sesion_no_valida, mensaje);
            }
            assertEquals(1, correctos);
        } finally {
            hilos.shutdownNow();
        }
        Usuario despues = db.usuarioDao().buscarPorId(cliente);
        assertEquals(2, despues.getVersionCredenciales());
        assertFalse(despues.getDebeCambiarContrasena());
        boolean primera = SesionActual.autenticar(despues, "Primera clave nueva", AHORA + 3)
                == SesionActual.Acceso.NORMAL;
        boolean segunda = SesionActual.autenticar(despues, "Segunda clave nueva", AHORA + 3)
                == SesionActual.Acceso.NORMAL;
        assertTrue(primera ^ segunda);
    }

    @Test public void dosRestablecimientosSimultaneosDejanSoloUnaTemporalValida() throws Exception {
        String token = SesionPrueba.token(db, admin);
        CountDownLatch salida = new CountDownLatch(1);
        ExecutorService hilos = Executors.newFixedThreadPool(2);
        GestorContrasenas.Resultado[] resultados = new GestorContrasenas.Resultado[2];
        try {
            Future<?> a = hilos.submit(() -> { salida.await(); resultados[0] = GestorContrasenas.restablecer(
                    db, token, admin, SesionPrueba.CLAVE, cliente, AHORA); return null; });
            Future<?> b = hilos.submit(() -> { salida.await(); resultados[1] = GestorContrasenas.restablecer(
                    db, token, admin, SesionPrueba.CLAVE, cliente, AHORA); return null; });
            salida.countDown();
            a.get(); b.get();
        } finally {
            hilos.shutdownNow();
        }
        // Según el orden de los hilos, el segundo se rechaza o sustituye al primero.
        // En ambos casos solo queda una temporal válida y cada emisión suma una versión.
        int emitidas = 0;
        int validas = 0;
        for (GestorContrasenas.Resultado resultado : resultados) {
            if (resultado.contrasenaTemporal == null) {
                assertEquals(R.string.restablecer_datos_cambiados, resultado.mensaje);
                continue;
            }
            emitidas++;
            if (SesionActual.autenticar(db.usuarioDao().buscarPorId(cliente),
                    resultado.contrasenaTemporal, AHORA + 1) == SesionActual.Acceso.CAMBIO_OBLIGATORIO) {
                validas++;
            }
        }
        assertTrue(emitidas >= 1);
        assertEquals(1, validas);
        assertEquals(emitidas, db.usuarioDao().buscarPorId(cliente).getVersionCredenciales());
    }
}
