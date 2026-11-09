package com.example.gymmanager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.espresso.Root;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.GestorBonos;
import com.example.gymmanager.logica.ValidacionesBono;
import com.example.gymmanager.modelo.Bono;
import com.example.gymmanager.modelo.TipoBono;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.hamcrest.Matcher;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.Espresso.onData;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.RootMatchers.isPlatformPopup;
import static androidx.test.espresso.matcher.RootMatchers.withDecorView;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.Assert.*;

// Defensa adicional: estas pruebas de pantalla solo abren el paquete aislado del ticket.
@RunWith(AndroidJUnit4.class)
public class BonosFichaClienteTest {
    private Instrumentation instrumentacion;
    private Context contexto;
    private GymManagerDatabase bd;
    private Usuario admin;
    private Usuario cliente;
    private String token;
    private final List<Integer> usuarios = new ArrayList<>();
    private final List<Activity> pantallas = new ArrayList<>();

    @Before public void preparar() {
        instrumentacion = InstrumentationRegistry.getInstrumentation();
        contexto = instrumentacion.getTargetContext();
        assertEquals("Ejecutar únicamente en el paquete aislado", "com.example.gymmanager.ticket352", contexto.getPackageName());
        SesionActual.cerrar();
        bd = GymManagerDatabase.obtenerInstancia(contexto);
        admin = crearUsuario(true, Usuario.ACTIVA);
        cliente = crearUsuario(false, Usuario.ACTIVA);
        token = SesionPrueba.token(bd, admin.getIdUsuario());
    }

    @After public void limpiar() {
        instrumentacion.runOnMainSync(() -> { for (Activity pantalla : pantallas) pantalla.finish(); });
        instrumentacion.waitForIdleSync();
        SesionActual.cerrar();
        if (bd == null) return;
        for (int id : usuarios) {
            bd.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM bonos WHERE idUsuario = ?", new Object[]{id});
            bd.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM usuarios WHERE idUsuario = ?", new Object[]{id});
        }
    }

    @Test public void validaConfirmaAsignaYActualizaSinDuplicarPorDoblePulsacion() {
        abrirFicha(admin);
        abrirFormulario();
        onView(withId(R.id.campoFechaInicioBono)).perform(replaceText("31/02/2026"));
        onView(withId(R.id.campoImporteBono)).perform(replaceText("30,50"), closeSoftKeyboard());
        onView(withText(R.string.continuar)).inRoot(isDialog()).perform(click());
        onView(withId(R.id.campoFechaInicioBono)).check(matches(hasErrorText(contexto.getString(R.string.bono_fecha_invalida))));
        onView(withId(R.id.campoFechaInicioBono)).perform(replaceText(ValidacionesBono.formatearFecha(LocalDate.now())));
        onView(withId(R.id.campoImporteBono)).perform(replaceText("1,001"), closeSoftKeyboard());
        onView(withText(R.string.continuar)).inRoot(isDialog()).perform(click());
        onView(withId(R.id.campoImporteBono)).check(matches(hasErrorText(contexto.getString(R.string.bono_importe_invalido))));
        onView(withId(R.id.campoImporteBono)).perform(replaceText("30,50"), closeSoftKeyboard());
        onView(withText(R.string.continuar)).inRoot(isDialog()).perform(click());
        onView(withId(android.R.id.message)).inRoot(raizConfirmacion()).check(matches(withText(containsString("30,50 €"))));
        assertTrue(bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).isEmpty());
        onView(withText(R.string.cancelar)).inRoot(raizConfirmacion()).perform(click());
        assertTrue(bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).isEmpty());
        onView(withText(R.string.continuar)).inRoot(isDialog()).perform(click());
        // Dos eventos antes de que el hilo de datos termine: solo se debe guardar una vez.
        onView(withText(R.string.bono_guardar)).inRoot(raizConfirmacion()).check((vista, error) -> {
            assertNull(error);
            vista.performClick();
            vista.performClick();
        });
        esperar(() -> bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).size() == 1);
        esperar(() -> textoFicha(R.id.botonGestionarBono).equals(contexto.getString(R.string.bono_renovar)));
        assertEquals(3050L, bd.bonoDao().obtenerUltimo(cliente.getIdUsuario()).getImportePagadoCentimos());
        onView(withId(R.id.textoEstadoBono)).check(matches(withText(containsString("Activo"))));
        onView(withId(R.id.textoUltimoBono)).check(matches(withText(containsString("30,50 €"))));
    }

    @Test public void renovacionMuestraInicioEfectivoYConservaHistorial() {
        LocalDate inicio = LocalDate.now().plusDays(5);
        GestorBonos.asignar(bd, token, admin.getIdUsuario(), cliente.getIdUsuario(), TipoBono.MENSUAL, inicio, 2000);
        Bono anterior = bd.bonoDao().obtenerUltimo(cliente.getIdUsuario());
        abrirFicha(admin);
        onView(withId(R.id.textoEstadoBono)).check(matches(withText(containsString("Sin bono"))));
        abrirFormulario();
        onView(withId(R.id.selectorTipoBono)).perform(click());
        onData(equalTo("Trimestral")).inRoot(isPlatformPopup()).perform(click());
        onView(withId(R.id.campoImporteBono)).perform(replaceText("40.01"), closeSoftKeyboard());
        onView(withText(R.string.continuar)).inRoot(isDialog()).perform(click());
        String inicioEfectivo = ValidacionesBono.formatearFecha(LocalDate.parse(anterior.getFechaFin()));
        onView(withId(android.R.id.message)).inRoot(raizConfirmacion()).check(matches(withText(containsString("Inicio efectivo: " + inicioEfectivo))));
        onView(withText(R.string.bono_guardar)).inRoot(raizConfirmacion()).perform(click());
        esperar(() -> bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).size() == 2);
        esperar(() -> textoFicha(R.id.textoUltimoBono).contains("40,01 €"));
        Bono nuevo = bd.bonoDao().obtenerUltimo(cliente.getIdUsuario());
        assertEquals(anterior.getFechaFin(), nuevo.getFechaInicio());
        assertEquals(TipoBono.TRIMESTRAL, nuevo.getTipo());
        assertEquals(4001L, nuevo.getImportePagadoCentimos());
        assertEquals(2000L, bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).get(1).getImportePagadoCentimos());
    }

    @Test public void fichaMuestraCaducadoYNoOfreceAccionesACuentaInactiva() {
        GestorBonos.asignar(bd, token, admin.getIdUsuario(), cliente.getIdUsuario(), TipoBono.DIEZ_DIAS, LocalDate.now().minusDays(11), 1000);
        bd.getOpenHelper().getWritableDatabase().execSQL("UPDATE usuarios SET estadoCuenta = 'RECHAZADA' WHERE idUsuario = ?", new Object[]{cliente.getIdUsuario()});
        Activity ficha = abrirFicha(admin);
        onView(withId(R.id.textoEstadoBono)).check(matches(withText(containsString("Caducado"))));
        instrumentacion.runOnMainSync(() -> assertEquals(View.GONE, ficha.findViewById(R.id.botonGestionarBono).getVisibility()));
    }

    @Test public void cancelarFormularioNoGuarda() {
        abrirFicha(admin);
        abrirFormulario();
        onView(withId(R.id.campoImporteBono)).perform(replaceText("10"), closeSoftKeyboard());
        onView(withText(R.string.cancelar)).inRoot(isDialog()).perform(click());
        assertTrue(bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).isEmpty());
    }

    @Test public void clienteNoPuedeEntrarEnFichaAdministrativa() {
        Instrumentation.ActivityMonitor login = instrumentacion.addMonitor(MainActivity.class.getName(), null, false);
        try {
            abrirFichaSinEsperarDatos(cliente);
            Activity pantallaLogin = instrumentacion.waitForMonitorWithTimeout(login, 10000);
            assertNotNull(pantallaLogin);
            pantallas.add(pantallaLogin);
            assertTrue(bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).isEmpty());
        } finally {
            instrumentacion.removeMonitor(login);
        }
    }

    @Test public void confirmaConSesionRevocadaNoGuarda() {
        abrirFicha(admin);
        abrirFormulario();
        onView(withId(R.id.campoImporteBono)).perform(replaceText("12"), closeSoftKeyboard());
        onView(withText(R.string.continuar)).inRoot(isDialog()).perform(click());
        bd.getOpenHelper().getWritableDatabase().execSQL("UPDATE usuarios SET estadoCuenta = 'RECHAZADA' WHERE idUsuario = ?", new Object[]{admin.getIdUsuario()});
        Instrumentation.ActivityMonitor login = instrumentacion.addMonitor(MainActivity.class.getName(), null, false);
        try {
            onView(withText(R.string.bono_guardar)).inRoot(raizConfirmacion()).perform(click());
            Activity pantallaLogin = instrumentacion.waitForMonitorWithTimeout(login, 10000);
            assertNotNull(pantallaLogin);
            pantallas.add(pantallaLogin);
            assertTrue(bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).isEmpty());
        } finally {
            instrumentacion.removeMonitor(login);
        }
    }

    private Usuario crearUsuario(boolean esAdmin, String estado) {
        Usuario usuario = new Usuario();
        usuario.setNombre(esAdmin ? "Admin bonos" : "Cliente bonos");
        usuario.setEmail(UUID.randomUUID() + "@bonos-ficha.test");
        usuario.setEsAdministrador(esAdmin);
        usuario.setEstadoCuenta(estado);
        SesionPrueba.preparar(usuario);
        usuario.setIdUsuario((int) bd.usuarioDao().insertar(usuario));
        usuarios.add(usuario.getIdUsuario());
        return usuario;
    }

    private Activity abrirFicha(Usuario actor) {
        Activity ficha = abrirFichaSinEsperarDatos(actor);
        esperar(() -> textoFicha(R.id.textoEstadoBono).startsWith("Estado actual:"));
        esperar(() -> {
            boolean[] visible = new boolean[1];
            instrumentacion.runOnMainSync(() -> visible[0] = ficha.findViewById(android.R.id.content).isShown());
            return visible[0];
        });
        return ficha;
    }

    private Activity abrirFichaSinEsperarDatos(Usuario actor) {
        String tokenActor = SesionPrueba.token(bd, actor.getIdUsuario());
        Intent intent = new Intent(contexto, FichaClienteActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("idUsuario", actor.getIdUsuario()).putExtra("idCliente", cliente.getIdUsuario())
                .putExtra("tokenSesion", tokenActor);
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(FichaClienteActivity.class.getName(), null, false);
        try {
            instrumentacion.runOnMainSync(() -> contexto.startActivity(intent));
            Activity ficha = instrumentacion.waitForMonitorWithTimeout(monitor, 10000);
            assertNotNull(ficha);
            pantallas.add(ficha);
            instrumentacion.waitForIdleSync();
            return ficha;
        } finally { instrumentacion.removeMonitor(monitor); }
    }

    private void abrirFormulario() {
        onView(withId(R.id.botonGestionarBono)).perform(scrollTo(), click());
    }

    private Matcher<Root> raizConfirmacion() {
        // El formulario queda debajo: seleccionar el diálogo por su título evita confundirlos.
        return withDecorView(hasDescendant(withText(R.string.bono_confirmar)));
    }

    private String textoFicha(int id) {
        String[] texto = new String[1];
        instrumentacion.runOnMainSync(() -> texto[0] = ((TextView) pantallas.get(pantallas.size() - 1).findViewById(id)).getText().toString());
        return texto[0];
    }

    private void esperar(BooleanSupplier condicion) {
        long limite = SystemClock.elapsedRealtime() + 15000;
        while (!condicion.getAsBoolean() && SystemClock.elapsedRealtime() < limite) SystemClock.sleep(50);
        assertTrue("No llegó el resultado esperado", condicion.getAsBoolean());
    }
}
