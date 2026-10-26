package com.example.gymmanager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.CodigoQr;
import com.example.gymmanager.logica.GestorContrasenas;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.junit.Assert.*;

// Pruebas de pantalla: se ejecutan en una instalación aislada para no abrir la base real.
// Los usuarios tienen correos UUID y solo se borran los IDs creados por esta clase.
@RunWith(AndroidJUnit4.class)
public class RecuperacionContrasenaTest {

    private static final String NUEVA = "Mi clave nueva 2026";
    private Instrumentation instrumentacion;
    private Context contexto;
    private GymManagerDatabase baseDatos;
    private final List<Integer> usuariosPrueba = new ArrayList<>();
    private final List<Activity> pantallas = new ArrayList<>();

    @Before
    public void preparar() {
        SesionActual.cerrar();
        instrumentacion = InstrumentationRegistry.getInstrumentation();
        contexto = instrumentacion.getTargetContext();
        baseDatos = GymManagerDatabase.obtenerInstancia(contexto);
    }

    @After
    public void cerrar() {
        instrumentacion.runOnMainSync(() -> {
            for (Activity pantalla : pantallas) {
                pantalla.finish();
            }
        });
        instrumentacion.waitForIdleSync();
        SesionActual.cerrar();
        for (int id : usuariosPrueba) {
            baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                    "DELETE FROM usuarios WHERE idUsuario = ?", new Object[]{id});
        }
    }

    @Test
    public void fichaSoloOfreceRestablecerAClientesActivos() {
        Usuario admin = crearUsuario(true, Usuario.ACTIVA);
        for (String estado : new String[]{Usuario.ACTIVA, Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            Usuario cliente = crearUsuario(false, estado);
            Activity ficha = abrirFicha(admin, cliente);
            int esperado = Usuario.ACTIVA.equals(estado) ? View.VISIBLE : View.GONE;
            esperar(() -> visibilidad(ficha, R.id.textoDatosFicha) == View.VISIBLE
                    && visibilidad(ficha, R.id.botonRestablecerContrasena) == esperado, 10000);
            instrumentacion.runOnMainSync(ficha::finish);
            instrumentacion.waitForIdleSync();
        }
    }

    @Test
    public void administradorRestableceConDialogosYLaTemporalSeMuestraUnaVezProtegida() throws Exception {
        Usuario admin = crearUsuario(true, Usuario.ACTIVA);
        Usuario cliente = crearUsuario(false, Usuario.ACTIVA);
        Activity ficha = abrirFicha(admin, cliente);
        esperar(() -> visibilidad(ficha, R.id.botonRestablecerContrasena) == View.VISIBLE
                && visibilidad(ficha, android.R.id.content) == View.VISIBLE, 10000);

        onView(withId(R.id.botonRestablecerContrasena)).perform(click());
        // Cancelar en la confirmación de identidad no cambia nada.
        onView(withText(R.string.cancelar)).inRoot(isDialog()).perform(click());
        assertFalse(baseDatos.usuarioDao().buscarPorId(cliente.getIdUsuario()).getDebeCambiarContrasena());

        // Contraseña de administrador incorrecta: no se emite temporal.
        onView(withId(R.id.botonRestablecerContrasena)).perform(click());
        onView(withText(R.string.restablecer_identidad_comprobada)).inRoot(isDialog()).perform(click());
        onView(withId(R.id.campoContrasenaAdministrador)).inRoot(isDialog())
                .perform(replaceText("Incorrecta 123456"), closeSoftKeyboard());
        onView(withText(R.string.continuar)).inRoot(isDialog()).perform(click());
        esperar(() -> botonHabilitado(ficha), 30000);
        assertFalse(baseDatos.usuarioDao().buscarPorId(cliente.getIdUsuario()).getDebeCambiarContrasena());

        onView(withId(R.id.botonRestablecerContrasena)).perform(click());
        onView(withText(R.string.restablecer_identidad_comprobada)).inRoot(isDialog()).perform(click());
        onView(withId(R.id.campoContrasenaAdministrador)).inRoot(isDialog())
                .perform(replaceText(SesionPrueba.CLAVE), closeSoftKeyboard());
        onView(withText(R.string.continuar)).inRoot(isDialog()).perform(click());
        esperar(() -> baseDatos.usuarioDao().buscarPorId(cliente.getIdUsuario()).getDebeCambiarContrasena(), 30000);
        esperar(() -> botonHabilitado(ficha), 30000);

        String[] mensaje = new String[1];
        boolean[] segura = new boolean[1];
        onView(withId(android.R.id.message)).inRoot(isDialog()).check((vista, error) -> {
            mensaje[0] = ((TextView) vista).getText().toString();
            WindowManager.LayoutParams ventana = (WindowManager.LayoutParams) vista.getRootView().getLayoutParams();
            segura[0] = (ventana.flags & WindowManager.LayoutParams.FLAG_SECURE) != 0;
        });
        assertTrue("La ventana con la temporal debe ocultarse en capturas", segura[0]);
        Matcher encontrada = Pattern.compile("[A-HJ-NP-Za-km-np-z2-9]{20}").matcher(mensaje[0]);
        assertTrue(encontrada.find());
        String temporal = encontrada.group();
        // No se guarda en preferencias de la aplicación.
        File[] preferencias = new File(contexto.getApplicationInfo().dataDir, "shared_prefs").listFiles();
        if (preferencias != null) {
            for (File archivo : preferencias) {
                String contenido = new String(Files.readAllBytes(archivo.toPath()), StandardCharsets.UTF_8);
                assertFalse(contenido.contains(temporal));
            }
        }
        onView(withText(R.string.entendido)).inRoot(isDialog()).perform(click());

        Usuario actualizado = baseDatos.usuarioDao().buscarPorId(cliente.getIdUsuario());
        assertEquals(SesionActual.Acceso.CAMBIO_OBLIGATORIO, SesionActual.autenticar(actualizado, temporal));
        assertEquals(cliente.getCodigoQr(), actualizado.getCodigoQr());
        assertEquals(Usuario.ACTIVA, actualizado.getEstadoCuenta());
    }

    @Test
    public void loginConTemporalSoloAbreElCambioYAtrasVuelveAlLogin() {
        Usuario cliente = crearUsuario(false, Usuario.ACTIVA);
        String temporal = emitirTemporal(cliente);
        Instrumentation.ActivityMonitor cambio = instrumentacion.addMonitor(
                CambioContrasenaActivity.class.getName(), null, false);
        Instrumentation.ActivityMonitor inicio = instrumentacion.addMonitor(
                InicioClienteActivity.class.getName(), null, false);
        try {
            abrirIntent(new Intent(contexto, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            onView(withId(R.id.campoEmail)).perform(replaceText(cliente.getEmail()));
            onView(withId(R.id.campoContrasena)).perform(replaceText(temporal), closeSoftKeyboard());
            onView(withId(R.id.botonIniciarSesion)).perform(click());
            Activity formulario = instrumentacion.waitForMonitorWithTimeout(cambio, 30000);
            assertNotNull("La temporal debe abrir el formulario de cambio", formulario);
            pantallas.add(formulario);
            assertEquals(0, inicio.getHits());
            assertNull(SesionActual.getToken());
            assertNotNull(SesionActual.getTokenCambio());

            Instrumentation.ActivityMonitor login = instrumentacion.addMonitor(
                    MainActivity.class.getName(), null, false);
            try {
                instrumentacion.runOnMainSync(() ->
                        ((CambioContrasenaActivity) formulario).getOnBackPressedDispatcher().onBackPressed());
                Activity pantallaLogin = instrumentacion.waitForMonitorWithTimeout(login, 10000);
                assertNotNull("Atrás debe volver al login", pantallaLogin);
                pantallas.add(pantallaLogin);
            } finally {
                instrumentacion.removeMonitor(login);
            }
            esperar(formulario::isFinishing, 10000);
            assertNull(SesionActual.getTokenCambio());
            assertEquals(0, inicio.getHits());
            assertTrue(baseDatos.usuarioDao().buscarPorId(cliente.getIdUsuario()).getDebeCambiarContrasena());
        } finally {
            instrumentacion.removeMonitor(cambio);
            instrumentacion.removeMonitor(inicio);
        }
    }

    @Test
    public void permisoDeCambioNoAbrePantallasPrivadasNiSeInventa() {
        Usuario cliente = crearUsuario(false, Usuario.ACTIVA);
        String temporal = emitirTemporal(cliente);
        for (Class<?> tipo : new Class<?>[]{InicioClienteActivity.class, DetalleClaseActivity.class}) {
            assertEquals(SesionActual.Acceso.CAMBIO_OBLIGATORIO, SesionActual.autenticar(
                    baseDatos.usuarioDao().buscarPorId(cliente.getIdUsuario()), temporal));
            String tokenCambio = SesionActual.getTokenCambio();
            Activity pantalla = abrirIntent(new Intent(contexto, tipo)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    .putExtra("idUsuario", cliente.getIdUsuario()).putExtra("tokenSesion", tokenCambio)
                    .putExtra("idClase", 1));
            esperar(pantalla::isFinishing, 10000);
        }
        // Un Intent al formulario con un token inventado vuelve al login.
        Activity formulario = abrirIntent(new Intent(contexto, CambioContrasenaActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("idUsuario", cliente.getIdUsuario()).putExtra("tokenCambio", "inventado"));
        esperar(formulario::isFinishing, 10000);
        assertTrue(baseDatos.usuarioDao().buscarPorId(cliente.getIdUsuario()).getDebeCambiarContrasena());
    }

    @Test
    public void giroConservaElFormularioSinConcederSesionYElCambioTerminaEnElLogin() {
        Usuario cliente = crearUsuario(false, Usuario.ACTIVA);
        String temporal = emitirTemporal(cliente);
        assertEquals(SesionActual.Acceso.CAMBIO_OBLIGATORIO, SesionActual.autenticar(
                baseDatos.usuarioDao().buscarPorId(cliente.getIdUsuario()), temporal));
        Intent intent = new Intent(contexto, CambioContrasenaActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("idUsuario", cliente.getIdUsuario())
                .putExtra("tokenCambio", SesionActual.getTokenCambio());
        Activity primera = abrirIntent(intent);
        assertNotEquals(0, primera.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE);

        // recreate() reproduce lo que hace Android al girar la pantalla.
        Instrumentation.ActivityMonitor recreada = instrumentacion.addMonitor(
                CambioContrasenaActivity.class.getName(), null, false);
        Activity formulario;
        try {
            instrumentacion.runOnMainSync(primera::recreate);
            formulario = instrumentacion.waitForMonitorWithTimeout(recreada, 10000);
            assertNotNull(formulario);
            pantallas.add(formulario);
        } finally {
            instrumentacion.removeMonitor(recreada);
        }
        instrumentacion.waitForIdleSync();
        assertFalse(formulario.isFinishing());
        assertNull(SesionActual.getToken());

        Instrumentation.ActivityMonitor login = instrumentacion.addMonitor(
                MainActivity.class.getName(), null, false);
        try {
            onView(withId(R.id.campoContrasenaNueva)).perform(replaceText(NUEVA));
            onView(withId(R.id.campoConfirmacionNueva)).perform(replaceText(NUEVA), closeSoftKeyboard());
            onView(withId(R.id.botonGuardarContrasena)).perform(click());
            Activity pantallaLogin = instrumentacion.waitForMonitorWithTimeout(login, 30000);
            assertNotNull("Tras el cambio se vuelve al login", pantallaLogin);
            pantallas.add(pantallaLogin);
        } finally {
            instrumentacion.removeMonitor(login);
        }
        assertNull(SesionActual.getToken());
        assertNull(SesionActual.getTokenCambio());
        Usuario despues = baseDatos.usuarioDao().buscarPorId(cliente.getIdUsuario());
        assertFalse(despues.getDebeCambiarContrasena());
        assertEquals(0L, despues.getContrasenaTemporalHasta());
        assertEquals(SesionActual.Acceso.NORMAL, SesionActual.autenticar(despues, NUEVA));
    }

    // Emite la temporal con el gestor real, como haría la ficha del administrador.
    private String emitirTemporal(Usuario cliente) {
        Usuario admin = crearUsuario(true, Usuario.ACTIVA);
        GestorContrasenas.Resultado resultado = GestorContrasenas.restablecer(baseDatos,
                SesionPrueba.token(baseDatos, admin.getIdUsuario()), admin.getIdUsuario(),
                SesionPrueba.CLAVE, cliente.getIdUsuario());
        assertNotNull(resultado.contrasenaTemporal);
        SesionActual.cerrar();
        return resultado.contrasenaTemporal;
    }

    private Usuario crearUsuario(boolean admin, String estado) {
        Usuario usuario = new Usuario();
        usuario.setNombre("Prueba de recuperación");
        usuario.setEmail(UUID.randomUUID() + "@prueba.test");
        SesionPrueba.preparar(usuario);
        usuario.setCodigoQr(CodigoQr.generarCodigo());
        usuario.setEsAdministrador(admin);
        usuario.setEstadoCuenta(estado);
        int id = (int) baseDatos.usuarioDao().insertar(usuario);
        usuario.setIdUsuario(id);
        usuariosPrueba.add(id);
        return usuario;
    }

    private Activity abrirFicha(Usuario admin, Usuario cliente) {
        return abrirIntent(new Intent(contexto, FichaClienteActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("idUsuario", admin.getIdUsuario())
                .putExtra("tokenSesion", SesionPrueba.token(baseDatos, admin.getIdUsuario()))
                .putExtra("idCliente", cliente.getIdUsuario()));
    }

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

    private int visibilidad(Activity pantalla, int id) {
        int[] resultado = new int[1];
        instrumentacion.runOnMainSync(() -> {
            View vista = pantalla.findViewById(id);
            resultado[0] = vista == null ? -1 : vista.getVisibility();
        });
        return resultado[0];
    }

    private boolean botonHabilitado(Activity ficha) {
        AtomicBoolean resultado = new AtomicBoolean();
        instrumentacion.runOnMainSync(() -> resultado.set(
                ficha.findViewById(R.id.botonRestablecerContrasena).isEnabled()));
        return resultado.get();
    }

    private void esperar(BooleanSupplier condicion, long milisegundos) {
        long limite = SystemClock.elapsedRealtime() + milisegundos;
        while (!condicion.getAsBoolean() && SystemClock.elapsedRealtime() < limite) {
            SystemClock.sleep(50);
        }
        assertTrue("No se alcanzó el resultado esperado", condicion.getAsBoolean());
    }
}
