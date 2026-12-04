package com.example.gymmanager;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

// Comprueba los cuatro destinos después de sustituir los botones por tarjetas.
@RunWith(AndroidJUnit4.class)
public class InicioAdminActivityTest {
    private Instrumentation instrumentacion;
    private Context contexto;
    private GymManagerDatabase bd;
    private int idAdministrador;
    private String token;
    private final List<Activity> pantallas = new ArrayList<>();

    @Before public void preparar() {
        instrumentacion = InstrumentationRegistry.getInstrumentation();
        contexto = instrumentacion.getTargetContext();
        assertEquals("com.example.gymmanager.ticket363", contexto.getPackageName());
        bd = GymManagerDatabase.obtenerInstancia(contexto);
        SesionActual.cerrar();
        Usuario admin = new Usuario();
        admin.setNombre("Administrador tarjetas");
        admin.setEmail(UUID.randomUUID() + "@tarjetas.test");
        admin.setEsAdministrador(true);
        SesionPrueba.preparar(admin);
        idAdministrador = (int) bd.usuarioDao().insertar(admin);
        token = SesionPrueba.token(bd, idAdministrador);
    }

    @After public void limpiar() {
        instrumentacion.runOnMainSync(() -> {
            for (Activity pantalla : pantallas) pantalla.finish();
        });
        instrumentacion.waitForIdleSync();
        SesionActual.cerrar();
        if (bd != null && idAdministrador > 0) {
            bd.getOpenHelper().getWritableDatabase().execSQL(
                    "DELETE FROM usuarios WHERE idUsuario = ?", new Object[]{idAdministrador});
        }
    }

    @Test public void clasesConservaDestino() {
        comprobarAcceso(R.id.botonGestionarClases, R.string.admin_acceso_clases, GestionClasesActivity.class);
    }

    @Test public void clientesConservaDestino() {
        comprobarAcceso(R.id.botonClientes, R.string.admin_acceso_clientes, GestionClientesActivity.class);
    }

    @Test public void solicitudesConservaDestino() {
        comprobarAcceso(R.id.botonSolicitudesAlta, R.string.admin_acceso_solicitudes, SolicitudesAltaActivity.class);
    }

    @Test public void tornoConservaDestino() {
        comprobarAcceso(R.id.botonTorno, R.string.admin_acceso_torno, TornoActivity.class);
    }

    private void comprobarAcceso(int idTarjeta, int descripcion, Class<? extends Activity> destino) {
        Intent intent = new Intent(contexto, InicioAdminActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("idUsuario", idAdministrador).putExtra("tokenSesion", token);
        Activity inicio = instrumentacion.startActivitySync(intent);
        pantallas.add(inicio);
        instrumentacion.waitForIdleSync();
        onView(withId(idTarjeta)).perform(scrollTo()).check(matches(isClickable()));
        onView(withId(idTarjeta)).check(matches(isFocusable()));
        onView(withId(idTarjeta)).check(matches(hasDescendant(withText(descripcion))));
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(destino.getName(), null, false);
        try {
            onView(withId(idTarjeta)).perform(click());
            Activity pantalla = instrumentacion.waitForMonitorWithTimeout(monitor, 10000);
            assertNotNull("La tarjeta debe abrir su destino", pantalla);
            pantallas.add(pantalla);
            assertEquals(idAdministrador, pantalla.getIntent().getIntExtra("idUsuario", -1));
            assertEquals(token, pantalla.getIntent().getStringExtra("tokenSesion"));
        } finally {
            instrumentacion.removeMonitor(monitor);
        }
    }
}
