package com.example.gymmanager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.widget.Button;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry;
import androidx.test.runner.lifecycle.Stage;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.CodigoQr;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;
import com.example.gymmanager.seguridad.SesionActual;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.*;

// Pruebas de pantalla: se ejecutan en una instalación aislada para no abrir la base real.
// Los registros tienen correos UUID y solo se limpian los IDs creados por esta clase.
@RunWith(AndroidJUnit4.class)
public class AccesoEstadoCuentaTest {

    @Test
    public void intentConSoloIdentificadorDeCuentaActivaNoAutorizaNingunaPantalla() {
        Usuario admin = crearUsuario(true, Usuario.ACTIVA);
        Usuario cliente = crearUsuario(false, Usuario.ACTIVA);
        for (Class<?> tipo : new Class<?>[]{InicioAdminActivity.class, GestionClasesActivity.class,
                FormularioClaseActivity.class, GestionClientesActivity.class, FichaClienteActivity.class,
                InscritosClaseActivity.class, SolicitudesAltaActivity.class, InicioClienteActivity.class,
                DetalleClaseActivity.class}) {
            SesionActual.cerrar();
            int id = tipo == InicioClienteActivity.class || tipo == DetalleClaseActivity.class
                    ? cliente.getIdUsuario() : admin.getIdUsuario();
            Activity pantalla = abrirIntent(new Intent(contexto, tipo)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    .putExtra("idUsuario", id).putExtra("idClase", idClase).putExtra("idCliente", cliente.getIdUsuario()));
            pantallas.add(pantalla);
            esperar(pantalla::isFinishing);
        }
    }

    @Test
    public void tokenAntiguoNoVuelveAEntrarAunqueYaNoHayaCambioObligatorio() {
        Usuario usuario = crearUsuario(false, Usuario.ACTIVA);
        assertEquals(SesionActual.Acceso.NORMAL, SesionActual.autenticar(usuario, "Clave de prueba 34!"));
        String anterior = SesionActual.getToken();
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET versionCredenciales = 1 WHERE idUsuario = ?",
                new Object[]{usuario.getIdUsuario()});
        Activity pantalla = abrirIntent(new Intent(contexto, InicioClienteActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("idUsuario", usuario.getIdUsuario()).putExtra("tokenSesion", anterior));
        pantallas.add(pantalla);
        esperar(pantalla::isFinishing);
        assertNull(SesionActual.getToken());
    }

    @Test
    public void atrasTrasInvalidarSesionNoRecuperaPantallasProtegidas() {
        Usuario usuario = crearUsuario(false, Usuario.ACTIVA);
        InicioClienteActivity inicio = (InicioClienteActivity) abrir(
                InicioClienteActivity.class, usuario.getIdUsuario());
        esperar(() -> habilitadoQr(inicio));
        DetalleClaseActivity detalle = (DetalleClaseActivity) abrir(
                DetalleClaseActivity.class, usuario.getIdUsuario());
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(
                MainActivity.class.getName(), null, false);
        try {
            baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                    "UPDATE usuarios SET versionCredenciales = versionCredenciales + 1 WHERE idUsuario = ?",
                    new Object[]{usuario.getIdUsuario()});
            instrumentacion.runOnMainSync(() -> detalle.getOnBackPressedDispatcher().onBackPressed());
            Activity login = instrumentacion.waitForMonitorWithTimeout(monitor, 10000);
            assertNotNull("Atrás debe devolver al login al revalidar Inicio", login);
            pantallas.add(login);
            esperar(inicio::isDestroyed);
            instrumentacion.waitForIdleSync();
            pressBackUnconditionally();
            instrumentacion.waitForIdleSync();
            assertNull(SesionActual.getToken());
            instrumentacion.runOnMainSync(() -> {
                for (Activity visible : ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(Stage.RESUMED)) {
                    assertFalse("Atrás no debe recuperar una pantalla privada",
                            visible instanceof ActividadProtegida);
                }
            });
        } finally {
            instrumentacion.removeMonitor(monitor);
        }
    }

    @Test
    public void invalidarVersionCierraClasesPerfilQrYReservasAlConsultarlos() {
        for (int seccion : new int[]{R.id.pestanaClases, R.id.pestanaPerfil,
                R.id.pestanaMiQr, R.id.seccionMisClases}) {
            Usuario usuario = crearUsuario(false, Usuario.ACTIVA);
            InicioClienteActivity inicio = (InicioClienteActivity) abrir(InicioClienteActivity.class, usuario.getIdUsuario());
            esperar(() -> enHiloPrincipal(() -> inicio.findViewById(R.id.botonClasesInicio) != null));
            baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                    "UPDATE usuarios SET versionCredenciales = versionCredenciales + 1 WHERE idUsuario = ?",
                    new Object[]{usuario.getIdUsuario()});
            instrumentacion.runOnMainSync(() -> {
                if (seccion == R.id.seccionMisClases) inicio.abrirMisClases();
                else inicio.seleccionarPestana(seccion);
            });
            esperar(inicio::isFinishing);
            esperar(inicio::isDestroyed);
            instrumentacion.waitForIdleSync();
        }
    }

    private boolean enHiloPrincipal(BooleanSupplier condicion) {
        AtomicBoolean resultado = new AtomicBoolean();
        instrumentacion.runOnMainSync(() -> resultado.set(condicion.getAsBoolean()));
        return resultado.get();
    }

    private Instrumentation instrumentacion;
    private Context contexto;
    private GymManagerDatabase baseDatos;
    private final List<Integer> usuariosPrueba = new ArrayList<>();
    private final List<Activity> pantallas = new ArrayList<>();
    private String sal;
    private String hash;
    private int idClase;

    @Before
    public void preparar() {
        instrumentacion = InstrumentationRegistry.getInstrumentation();
        contexto = instrumentacion.getTargetContext();
        baseDatos = GymManagerDatabase.obtenerInstancia(contexto);
        sal = SeguridadContrasenas.generarSal();
        hash = SeguridadContrasenas.generarHash("Clave de prueba 34!", sal);
        Clase clase = new Clase();
        clase.setNombre("Prueba de acceso " + UUID.randomUUID());
        clase.setFecha("21/10/2035");
        clase.setHora("19:00");
        clase.setCapacidad(5);
        idClase = (int) baseDatos.claseDao().insertar(clase);
    }

    @After
    public void cerrar() {
        instrumentacion.runOnMainSync(() -> {
            for (Activity pantalla : pantallas) {
                pantalla.finish();
            }
        });
        instrumentacion.waitForIdleSync();
        for (int id : usuariosPrueba) {
            baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                    "DELETE FROM usuarios WHERE idUsuario = ?", new Object[]{id});
        }
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "DELETE FROM clases WHERE idClase = ?", new Object[]{idClase});
    }

    @Test
    public void loginConClaveCorrectaBloqueaPendienteYRechazadaEnAmbosRoles() {
        Instrumentation.ActivityMonitor clientes = instrumentacion.addMonitor(
                InicioClienteActivity.class.getName(), null, false);
        Instrumentation.ActivityMonitor admins = instrumentacion.addMonitor(
                InicioAdminActivity.class.getName(), null, false);
        try {
            for (boolean admin : new boolean[]{false, true}) {
                for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
                    Usuario usuario = crearUsuario(admin, estado);
                    Activity login = abrir(MainActivity.class, usuario.getIdUsuario());
                    escribirCredenciales(usuario);
                    esperar(() -> habilitado(login));
                    assertFalse(login.isFinishing());
                    assertEquals(0, clientes.getHits());
                    assertEquals(0, admins.getHits());
                    instrumentacion.runOnMainSync(login::finish);
                    instrumentacion.waitForIdleSync();
                }
            }
        } finally {
            instrumentacion.removeMonitor(clientes);
            instrumentacion.removeMonitor(admins);
        }
    }

    @Test
    public void loginDeClienteActivoSigueAbriendoInicioCliente() {
        comprobarLoginActivo(false, InicioClienteActivity.class);
    }

    @Test
    public void loginDeAdministradorActivoSigueAbriendoInicioAdmin() {
        comprobarLoginActivo(true, InicioAdminActivity.class);
    }

    private void comprobarLoginActivo(boolean admin, Class<? extends Activity> destino) {
        Usuario usuario = crearUsuario(admin, Usuario.ACTIVA);
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(destino.getName(), null, false);
        try {
            abrir(MainActivity.class, usuario.getIdUsuario());
            escribirCredenciales(usuario);
            Activity inicio = instrumentacion.waitForMonitorWithTimeout(monitor, 10000);
            assertNotNull("La cuenta activa debe entrar", inicio);
            pantallas.add(inicio);
            assertEquals(usuario.getIdUsuario(), inicio.getIntent().getIntExtra("idUsuario", -1));
        } finally {
            instrumentacion.removeMonitor(monitor);
        }
    }

    @Test
    public void accesoDirectoAInicioYDetalleRechazaClientesNoActivos() {
        for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            Usuario usuario = crearUsuario(false, estado);
            for (Class<?> tipo : new Class<?>[]{InicioClienteActivity.class,
                    DetalleClaseActivity.class}) {
                Activity pantalla = abrir(tipo.asSubclass(Activity.class), usuario.getIdUsuario());
                esperar(pantalla::isFinishing);
            }
            // El código se conserva para consultas del administrador; no concede acceso.
            assertEquals(usuario.getIdUsuario(), baseDatos.usuarioDao()
                    .buscarPorCodigoQr(usuario.getCodigoQr()).getIdUsuario());
        }
    }

    @Test
    public void pantallasAdministrativasRechazanAdministradoresNoActivos() {
        for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            Usuario usuario = crearUsuario(true, estado);
            for (Class<?> tipo : new Class<?>[]{InicioAdminActivity.class,
                    GestionClasesActivity.class, FormularioClaseActivity.class,
                    GestionClientesActivity.class, FichaClienteActivity.class,
                    InscritosClaseActivity.class}) {
                Activity pantalla = abrir(tipo.asSubclass(Activity.class), usuario.getIdUsuario());
                esperar(pantalla::isFinishing);
            }
        }
    }

    @Test
    public void volverAInicioTrasCambioDeEstadoCierraLaSesionYElAccesoAlQr() {
        for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            Usuario usuario = crearUsuario(false, Usuario.ACTIVA);
            InicioClienteActivity inicio = (InicioClienteActivity) abrir(
                    InicioClienteActivity.class, usuario.getIdUsuario());
            esperar(() -> habilitadoQr(inicio));
            instrumentacion.runOnMainSync(() -> inicio.seleccionarPestana(R.id.pestanaMiQr));
            instrumentacion.waitForIdleSync();
            // Se abre otra pantalla propia para pausar Inicio sin cambiar datos del sistema.
            Activity delante = abrir(DetalleClaseActivity.class, usuario.getIdUsuario());
            baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                    "UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = ?",
                    new Object[]{estado, usuario.getIdUsuario()});
            instrumentacion.runOnMainSync(delante::finish);
            esperar(inicio::isFinishing);
            // El login debe terminar de cerrar la sesión antes de crear la siguiente.
            esperar(inicio::isDestroyed);
            instrumentacion.waitForIdleSync();
            assertEquals(usuario.getCodigoQr(), baseDatos.usuarioDao()
                    .buscarPorId(usuario.getIdUsuario()).getCodigoQr());
        }
    }

    private Usuario crearUsuario(boolean admin, String estado) {
        Usuario usuario = new Usuario();
        usuario.setNombre("Prueba de estado");
        usuario.setEmail(UUID.randomUUID() + "@prueba.test");
        usuario.setContrasenaHash(hash);
        usuario.setSalContrasena(sal);
        usuario.setCodigoQr(CodigoQr.generarCodigo());
        usuario.setEsAdministrador(admin);
        usuario.setEstadoCuenta(estado);
        int id = (int) baseDatos.usuarioDao().insertar(usuario);
        usuario.setIdUsuario(id);
        usuariosPrueba.add(id);
        return usuario;
    }

    private Activity abrir(Class<? extends Activity> tipo, int idUsuario) {
        Intent intent = new Intent(contexto, tipo).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("idUsuario", idUsuario).putExtra("tokenSesion", SesionPrueba.token(baseDatos, idUsuario, "Clave de prueba 34!")).putExtra("idClase", idClase)
                .putExtra("idCliente", idUsuario);
        // Cada escenario empieza en una tarea nueva. Detalle conserva Inicio debajo
        // para comprobar el regreso real con Atrás.
        if (tipo != DetalleClaseActivity.class) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK);
        return abrirIntent(intent);
    }

    // El monitor limita la espera aunque Android reutilice la tarea o cierre la pantalla al crearla.
    private Activity abrirIntent(Intent intent) {
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(
                intent.getComponent().getClassName(), null, false);
        Activity pantalla;
        try {
            instrumentacion.runOnMainSync(() -> contexto.startActivity(intent));
            pantalla = instrumentacion.waitForMonitorWithTimeout(monitor, 10000);
            assertNotNull("La pantalla debe crearse dentro del tiempo límite", pantalla);
        } finally {
            instrumentacion.removeMonitor(monitor);
        }
        instrumentacion.waitForIdleSync();
        pantallas.add(pantalla);
        return pantalla;
    }

    private void escribirCredenciales(Usuario usuario) {
        onView(withId(R.id.campoEmail)).perform(replaceText(usuario.getEmail()));
        onView(withId(R.id.campoContrasena)).perform(replaceText("Clave de prueba 34!"), closeSoftKeyboard());
        onView(withId(R.id.botonIniciarSesion)).perform(click());
    }

    private boolean habilitado(Activity login) {
        AtomicBoolean resultado = new AtomicBoolean();
        instrumentacion.runOnMainSync(() -> resultado.set(
                ((Button) login.findViewById(R.id.botonIniciarSesion)).isEnabled()));
        return resultado.get();
    }

    private boolean habilitadoQr(InicioClienteActivity inicio) {
        AtomicBoolean resultado = new AtomicBoolean();
        instrumentacion.runOnMainSync(() -> resultado.set(
                inicio.findViewById(R.id.botonQrInicio) != null));
        return resultado.get();
    }

    private void esperar(BooleanSupplier condicion) {
        long limite = SystemClock.elapsedRealtime() + 10000;
        while (!condicion.getAsBoolean() && SystemClock.elapsedRealtime() < limite) {
            SystemClock.sleep(50);
        }
        assertTrue("No se alcanzó el resultado esperado", condicion.getAsBoolean());
    }
}
