package com.example.gymmanager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.GestorRegistro;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;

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
import static androidx.test.espresso.assertion.ViewAssertions.*;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

// Se ejecuta en la copia aislada. Solo crea y limpia sus propios usuarios con correo UUID.
@RunWith(AndroidJUnit4.class)
public class SolicitudesAltaActivityTest {

    private static final String CLAVE = "Clave de solicitud 34!";
    private Instrumentation instrumentacion;
    private Context contexto;
    private GymManagerDatabase baseDatos;
    private final List<Integer> usuarios = new ArrayList<>();
    private final List<Activity> pantallas = new ArrayList<>();
    private int administrador;
    private int cliente;
    private String email;
    private String nombre;

    @Before
    public void preparar() {
        instrumentacion = InstrumentationRegistry.getInstrumentation();
        contexto = instrumentacion.getTargetContext();
        baseDatos = GymManagerDatabase.obtenerInstancia(contexto);
        administrador = crearUsuario(true, Usuario.ACTIVA);
        email = UUID.randomUUID() + "@example.test";
        nombre = "Alta " + UUID.randomUUID();
        assertEquals(R.string.registro_correcto, GestorRegistro.registrar(
                baseDatos, nombre, email, "600123456", CLAVE, CLAVE));
        cliente = baseDatos.usuarioDao().buscarPorEmail(email).getIdUsuario();
        usuarios.add(cliente);
    }

    @After
    public void cerrar() {
        instrumentacion.runOnMainSync(() -> {
            for (Activity pantalla : pantallas) pantalla.finish();
        });
        instrumentacion.waitForIdleSync();
        for (int id : usuarios) {
            baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                    "DELETE FROM usuarios WHERE idUsuario = ?", new Object[]{id});
        }
    }

    @Test
    public void menuAbreListaConNombreCorreoTelefonoYSoloPendientes() {
        int activo = crearUsuario(false, Usuario.ACTIVA);
        int rechazado = crearUsuario(false, Usuario.RECHAZADA);
        Activity inicio = abrir(InicioAdminActivity.class, administrador);
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(
                SolicitudesAltaActivity.class.getName(), null, false);
        try {
            onView(withId(R.id.botonSolicitudesAlta)).perform(scrollTo(), click());
            Activity solicitudes = instrumentacion.waitForMonitorWithTimeout(monitor, 5000);
            assertNotNull(solicitudes);
            pantallas.add(solicitudes);
            esperar(() -> filas(solicitudes) == 1);
            onView(withText(nombre)).check(matches(isDisplayed()));
            onView(withText(contexto.getString(R.string.solicitud_datos, email, "600123456")))
                    .check(matches(isDisplayed()));
            onView(withText(baseDatos.usuarioDao().buscarPorId(activo).getNombre())).check(doesNotExist());
            onView(withText(baseDatos.usuarioDao().buscarPorId(rechazado).getNombre())).check(doesNotExist());
            assertFalse(inicio.isFinishing());
        } finally {
            instrumentacion.removeMonitor(monitor);
        }
    }

    @Test
    public void aprobarPideConfirmacionCancelarNoCambiaYConfirmarRefresca() {
        Activity solicitudes = abrir(SolicitudesAltaActivity.class, administrador);
        esperar(() -> filas(solicitudes) == 1);
        onView(withId(R.id.botonAprobarSolicitud)).perform(scrollTo(), click());
        onView(withText(contexto.getString(R.string.confirmar_aprobar_solicitud, nombre, email)))
                .check(matches(isDisplayed()));
        assertEquals(Usuario.PENDIENTE, estado());
        onView(withId(android.R.id.button2)).perform(click());
        assertEquals(Usuario.PENDIENTE, estado());
        onView(withId(R.id.botonAprobarSolicitud)).perform(scrollTo(), click());
        onView(withId(android.R.id.button1)).perform(click());
        esperar(() -> Usuario.ACTIVA.equals(estado()) && vacia(solicitudes));
        onView(withId(R.id.textoEstadoSolicitudes)).check(matches(withText(R.string.solicitudes_vacias)));
        comprobarLogin(true);
    }

    @Test
    public void rechazarPideConfirmacionCancelarNoCambiaYLaCuentaSigueBloqueada() {
        Activity solicitudes = abrir(SolicitudesAltaActivity.class, administrador);
        esperar(() -> filas(solicitudes) == 1);
        onView(withId(R.id.botonRechazarSolicitud)).perform(scrollTo(), click());
        onView(withText(contexto.getString(R.string.confirmar_rechazar_solicitud, nombre, email)))
                .check(matches(isDisplayed()));
        assertEquals(Usuario.PENDIENTE, estado());
        onView(withId(android.R.id.button2)).perform(click());
        assertEquals(Usuario.PENDIENTE, estado());
        onView(withId(R.id.botonRechazarSolicitud)).perform(scrollTo(), click());
        onView(withId(android.R.id.button1)).perform(click());
        esperar(() -> Usuario.RECHAZADA.equals(estado()) && vacia(solicitudes));
        comprobarLogin(false);
    }

    @Test
    public void permisosSeCompruebanDeNuevoConElDialogoYaAbierto() {
        Activity solicitudes = abrir(SolicitudesAltaActivity.class, administrador);
        esperar(() -> filas(solicitudes) == 1);
        onView(withId(R.id.botonAprobarSolicitud)).perform(scrollTo(), click());
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = ?",
                new Object[]{Usuario.RECHAZADA, administrador});
        onView(withId(android.R.id.button1)).perform(click());
        esperar(solicitudes::isFinishing);
        assertEquals(Usuario.PENDIENTE, estado());
    }

    @Test
    public void solicitudResueltaMientrasElDialogoEstaAbiertoNoSeSobrescribe() {
        Activity solicitudes = abrir(SolicitudesAltaActivity.class, administrador);
        esperar(() -> filas(solicitudes) == 1);
        onView(withId(R.id.botonAprobarSolicitud)).perform(scrollTo(), click());
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = ?",
                new Object[]{Usuario.RECHAZADA, cliente});
        onView(withId(android.R.id.button1)).perform(click());
        esperar(() -> vacia(solicitudes));
        assertEquals(Usuario.RECHAZADA, estado());
    }

    @Test
    public void accesoDirectoDeClienteOAdministradorNoActivoSeCierra() {
        for (int actor : new int[]{cliente, crearUsuario(false, Usuario.ACTIVA),
                crearUsuario(true, Usuario.PENDIENTE), crearUsuario(true, Usuario.RECHAZADA), 99999}) {
            Activity solicitudes = abrir(SolicitudesAltaActivity.class, actor);
            esperar(solicitudes::isFinishing);
            assertEquals(Usuario.PENDIENTE, estado());
        }
    }

    private void comprobarLogin(boolean permitido) {
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(
                InicioClienteActivity.class.getName(), null, false);
        try {
            Activity login = abrir(MainActivity.class, -1);
            onView(withId(R.id.campoEmail)).perform(replaceText(email));
            onView(withId(R.id.campoContrasena)).perform(replaceText(CLAVE), closeSoftKeyboard());
            onView(withId(R.id.botonIniciarSesion)).perform(scrollTo(), click());
            if (permitido) {
                Activity inicio = instrumentacion.waitForMonitorWithTimeout(monitor, 10000);
                assertNotNull(inicio);
                pantallas.add(inicio);
                assertEquals(cliente, inicio.getIntent().getIntExtra("idUsuario", -1));
            } else {
                esperar(() -> enHiloPrincipal(() -> ((Button) login.findViewById(R.id.botonIniciarSesion)).isEnabled()));
                assertEquals(0, monitor.getHits());
                assertFalse(login.isFinishing());
            }
        } finally {
            instrumentacion.removeMonitor(monitor);
        }
    }

    private Activity abrir(Class<? extends Activity> tipo, int actor) {
        Activity pantalla = instrumentacion.startActivitySync(new Intent(contexto, tipo)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("idUsuario", actor).putExtra("tokenSesion", SesionPrueba.token(baseDatos, actor, CLAVE)));
        pantallas.add(pantalla);
        return pantalla;
    }

    private String estado() {
        return baseDatos.usuarioDao().buscarPorId(cliente).getEstadoCuenta();
    }

    private int filas(Activity pantalla) {
        final int[] cantidad = {-1};
        instrumentacion.runOnMainSync(() -> cantidad[0] =
                ((LinearLayout) pantalla.findViewById(R.id.listaSolicitudes)).getChildCount());
        return cantidad[0];
    }

    private boolean vacia(Activity pantalla) {
        return enHiloPrincipal(() -> {
            LinearLayout lista = pantalla.findViewById(R.id.listaSolicitudes);
            TextView estado = pantalla.findViewById(R.id.textoEstadoSolicitudes);
            return lista.getChildCount() == 0 && contexto.getString(R.string.solicitudes_vacias).contentEquals(estado.getText());
        });
    }

    private int crearUsuario(boolean admin, String estado) {
        Usuario usuario = new Usuario();
        usuario.setNombre("Prueba " + UUID.randomUUID());
        usuario.setEmail(UUID.randomUUID() + "@example.test");
        usuario.setEsAdministrador(admin);
        usuario.setEstadoCuenta(estado);
        usuario.setSalContrasena(SeguridadContrasenas.generarSal());
        usuario.setContrasenaHash(SeguridadContrasenas.generarHash(CLAVE, usuario.getSalContrasena()));
        int id = (int) baseDatos.usuarioDao().insertar(usuario);
        usuarios.add(id);
        return id;
    }

    private boolean enHiloPrincipal(BooleanSupplier condicion) {
        AtomicBoolean resultado = new AtomicBoolean();
        instrumentacion.runOnMainSync(() -> resultado.set(condicion.getAsBoolean()));
        return resultado.get();
    }

    private void esperar(BooleanSupplier condicion) {
        long limite = SystemClock.elapsedRealtime() + 10000;
        while (!condicion.getAsBoolean() && SystemClock.elapsedRealtime() < limite) SystemClock.sleep(50);
        assertTrue("No se alcanzó el resultado esperado", condicion.getAsBoolean());
    }
}
