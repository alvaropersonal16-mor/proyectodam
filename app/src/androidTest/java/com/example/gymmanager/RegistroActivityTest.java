package com.example.gymmanager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.widget.Button;
import android.widget.EditText;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

// Ejecutar en la copia aislada. Solo se limpia el correo UUID creado por cada prueba.
@RunWith(AndroidJUnit4.class)
public class RegistroActivityTest {

    private static final String CLAVE = "Una clave larga 34!";
    private Instrumentation instrumentacion;
    private Context contexto;
    private GymManagerDatabase baseDatos;
    private Activity login;
    private Activity registro;
    private String email;

    @Before
    public void preparar() {
        instrumentacion = InstrumentationRegistry.getInstrumentation();
        contexto = instrumentacion.getTargetContext();
        baseDatos = GymManagerDatabase.obtenerInstancia(contexto);
        email = UUID.randomUUID() + "@example.com";
        login = instrumentacion.startActivitySync(new Intent(contexto, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(
                RegistroActivity.class.getName(), null, false);
        try {
            onView(withId(R.id.botonCrearCuenta)).perform(scrollTo(), click());
            registro = instrumentacion.waitForMonitorWithTimeout(monitor, 5000);
            assertNotNull(registro);
        } finally {
            instrumentacion.removeMonitor(monitor);
        }
    }

    @After
    public void cerrar() {
        instrumentacion.runOnMainSync(() -> {
            if (registro != null) registro.finish();
            if (login != null) login.finish();
        });
        instrumentacion.waitForIdleSync();
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "DELETE FROM usuarios WHERE email = ?", new Object[]{email});
    }

    @Test
    public void camposVaciosMuestranErrorYVolverNoCreaCuenta() {
        onView(withId(R.id.botonRegistrar)).perform(scrollTo(), click());
        onView(withId(R.id.campoNombreRegistro)).perform(scrollTo())
                .check(matches(hasErrorText(contexto.getString(R.string.registro_nombre_invalido))));
        assertNull(baseDatos.usuarioDao().buscarPorEmail(email));
        onView(withId(R.id.botonVolverLogin)).perform(scrollTo(), click());
        onView(withId(R.id.botonIniciarSesion)).check(matches(isDisplayed()));
    }

    @Test
    public void registroInformaVuelveAlLoginYLaCuentaPendienteNoPuedeEntrar() {
        Instrumentation.ActivityMonitor clientes = instrumentacion.addMonitor(
                InicioClienteActivity.class.getName(), null, false);
        Instrumentation.ActivityMonitor administradores = instrumentacion.addMonitor(
                InicioAdminActivity.class.getName(), null, false);
        try {
            rellenar(" " + email.toUpperCase(java.util.Locale.ROOT) + " ");
            onView(withId(R.id.botonRegistrar)).perform(scrollTo(), click());
            esperar(() -> baseDatos.usuarioDao().buscarPorEmail(email) != null);
            // Esperar al diálogo, no solo a que la transacción haya terminado.
            esperar(() -> enHiloPrincipal(() -> !((Button) registro.findViewById(R.id.botonRegistrar)).isEnabled()
                    && ((EditText) registro.findViewById(R.id.campoContrasenaRegistro)).getText().length() == 0));
            onView(withText(R.string.registro_correcto)).check(matches(isDisplayed()));
            Usuario nuevo = baseDatos.usuarioDao().buscarPorEmail(email);
            assertFalse(nuevo.getEsAdministrador());
            assertEquals(Usuario.PENDIENTE, nuevo.getEstadoCuenta());
            assertTrue(SeguridadContrasenas.comprobarContrasena(CLAVE, nuevo.getContrasenaHash(), nuevo.getSalContrasena()));
            assertEquals(0, clientes.getHits());
            assertEquals(0, administradores.getHits());
            onView(withId(android.R.id.button1)).perform(click());
            onView(withId(R.id.campoEmail)).perform(replaceText(email.toUpperCase(java.util.Locale.ROOT)));
            onView(withId(R.id.campoContrasena)).perform(replaceText(CLAVE), closeSoftKeyboard());
            onView(withId(R.id.botonIniciarSesion)).perform(scrollTo(), click());
            esperar(() -> enHiloPrincipal(() -> ((Button) login.findViewById(R.id.botonIniciarSesion)).isEnabled()));
            assertFalse(login.isFinishing());
            assertEquals(0, clientes.getHits());
            assertEquals(0, administradores.getHits());
        } finally {
            instrumentacion.removeMonitor(clientes);
            instrumentacion.removeMonitor(administradores);
        }
    }

    @Test
    public void correoDuplicadoMuestraErrorSinSustituirElUsuario() {
        Usuario previo = new Usuario();
        previo.setEmail(email);
        previo.setNombre("Nombre anterior");
        previo.setEstadoCuenta(Usuario.RECHAZADA);
        int id = (int) baseDatos.usuarioDao().insertar(previo);
        rellenar(email.toUpperCase(java.util.Locale.ROOT));
        onView(withId(R.id.botonRegistrar)).perform(scrollTo(), click());
        esperar(() -> enHiloPrincipal(() -> ((EditText) registro.findViewById(R.id.campoEmailRegistro)).getError() != null));
        onView(withId(R.id.campoEmailRegistro)).perform(scrollTo())
                .check(matches(hasErrorText(contexto.getString(R.string.registro_email_existente))));
        Usuario conservado = baseDatos.usuarioDao().buscarPorId(id);
        assertEquals("Nombre anterior", conservado.getNombre());
        assertEquals(Usuario.RECHAZADA, conservado.getEstadoCuenta());
        assertEquals(email, conservado.getEmail());
    }

    private void rellenar(String correo) {
        onView(withId(R.id.campoNombreRegistro)).perform(scrollTo(), replaceText("Cliente de prueba"));
        onView(withId(R.id.campoEmailRegistro)).perform(scrollTo(), replaceText(correo));
        onView(withId(R.id.campoTelefonoRegistro)).perform(scrollTo(), replaceText("600123456"));
        onView(withId(R.id.campoContrasenaRegistro)).perform(scrollTo(), replaceText(CLAVE));
        onView(withId(R.id.campoConfirmacionRegistro)).perform(scrollTo(), replaceText(CLAVE), closeSoftKeyboard());
    }

    private boolean enHiloPrincipal(BooleanSupplier condicion) {
        AtomicBoolean resultado = new AtomicBoolean();
        instrumentacion.runOnMainSync(() -> resultado.set(condicion.getAsBoolean()));
        return resultado.get();
    }

    private void esperar(BooleanSupplier condicion) {
        long limite = SystemClock.elapsedRealtime() + 15000;
        while (!condicion.getAsBoolean() && SystemClock.elapsedRealtime() < limite) {
            SystemClock.sleep(50);
        }
        assertTrue("No se alcanzó el resultado esperado", condicion.getAsBoolean());
    }
}
