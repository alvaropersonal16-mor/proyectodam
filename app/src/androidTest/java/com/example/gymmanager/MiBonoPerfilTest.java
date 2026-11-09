package com.example.gymmanager;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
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
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static org.junit.Assert.*;

// Solo paquete aislado. No abre datos de la aplicación original.
@RunWith(AndroidJUnit4.class)
public class MiBonoPerfilTest {
    private Instrumentation instrumentacion;
    private Context contexto;
    private GymManagerDatabase bd;
    private Usuario cliente;
    private Usuario otro;
    private final List<Integer> usuarios = new ArrayList<>();
    private final List<Activity> pantallas = new ArrayList<>();

    @Before public void preparar() {
        instrumentacion = InstrumentationRegistry.getInstrumentation();
        contexto = instrumentacion.getTargetContext();
        assertEquals("Ejecutar solo en instalación aislada", "com.example.gymmanager.ticket353", contexto.getPackageName());
        if (Build.VERSION.SDK_INT >= 33) {
            assertEquals("Conceder notificaciones al paquete de prueba al instalar con -g",
                    PackageManager.PERMISSION_GRANTED, contexto.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS));
        }
        SesionActual.cerrar();
        bd = GymManagerDatabase.obtenerInstancia(contexto);
        cliente = crearCliente("Cliente A");
        otro = crearCliente("Cliente B");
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

    @Test public void sinBonoMuestraAyudaYSoloConsulta() {
        InicioClienteActivity actividad = abrirPerfil(cliente);
        View perfil = vistaPerfil(actividad);
        assertEquals(contexto.getString(R.string.bono_estado_actual, contexto.getString(R.string.bono_sin_bono)), texto(perfil, R.id.textoEstadoMiBono));
        assertEquals(contexto.getString(R.string.mi_bono_sin_bono), texto(perfil, R.id.textoAyudaMiBono));
        instrumentacion.runOnMainSync(() -> {
            assertEquals(View.GONE, perfil.findViewById(R.id.textoDatosMiBono).getVisibility());
            assertNull(perfil.findViewById(R.id.botonGestionarBono));
            assertNull(perfil.findViewById(R.id.campoImporteBono));
        });
        assertTrue(bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).isEmpty());
    }

    @Test public void activoMuestraUltimoDiaValidoImporteYNoLaFechaExclusiva() {
        Bono bono = insertarBono(cliente, TipoBono.MENSUAL, LocalDate.now().minusDays(2), 3050);
        View perfil = vistaPerfil(abrirPerfil(cliente));
        assertTrue(texto(perfil, R.id.textoEstadoMiBono).endsWith(contexto.getString(R.string.bono_activo)));
        String datos = texto(perfil, R.id.textoDatosMiBono);
        assertTrue(datos.contains("Mensual"));
        assertTrue(datos.contains("Fecha de inicio: " + ValidacionesBono.formatearFecha(LocalDate.parse(bono.getFechaInicio()))));
        assertTrue(datos.contains("Último día válido: " + ValidacionesBono.formatearFecha(GestorBonos.calcularUltimoDiaValido(bono))));
        assertFalse(datos.contains(ValidacionesBono.formatearFecha(LocalDate.parse(bono.getFechaFin()))));
        assertTrue(datos.contains("30,50 €"));
        assertEquals(1, bd.bonoDao().obtenerHistorial(cliente.getIdUsuario()).size());
    }

    @Test public void caducadoMuestraFechasYRemiteAAdministracionParaRenovar() {
        insertarBono(cliente, TipoBono.DIEZ_DIAS, LocalDate.now().minusDays(11), 1000);
        View perfil = vistaPerfil(abrirPerfil(cliente));
        assertTrue(texto(perfil, R.id.textoEstadoMiBono).endsWith(contexto.getString(R.string.bono_caducado)));
        assertEquals(contexto.getString(R.string.mi_bono_caducado), texto(perfil, R.id.textoAyudaMiBono));
        assertTrue(texto(perfil, R.id.textoDatosMiBono).contains("10,00 €"));
    }

    @Test public void alVolverALaPestanaActualizaBonoSinRecrearLaActividad() {
        InicioClienteActivity actividad = abrirPerfil(cliente);
        View perfil = vistaPerfil(actividad);
        irAInicio(actividad);
        assertEquals("", texto(perfil, R.id.textoDatosMiBono));
        insertarBono(cliente, TipoBono.ANUAL, LocalDate.now(), 25000);
        instrumentacion.runOnMainSync(() -> actividad.seleccionarPestana(R.id.pestanaPerfil));
        esperar(() -> texto(perfil, R.id.textoDatosMiBono).contains("250,00 €"));
        assertTrue(texto(perfil, R.id.textoEstadoMiBono).endsWith(contexto.getString(R.string.bono_activo)));
        assertFalse(actividad.isFinishing());
    }

    @Test public void usuariosDistintosNoCompartenDatosAunqueExistaUnExtraDeOtroCliente() {
        insertarBono(cliente, TipoBono.DIEZ_DIAS, LocalDate.now(), 1535);
        insertarBono(otro, TipoBono.ANUAL, LocalDate.now(), 9999);
        InicioClienteActivity primera = abrirPerfil(cliente);
        View vistaPrimera = vistaPerfil(primera);
        assertTrue(texto(vistaPrimera, R.id.textoDatosMiBono).contains("15,35 €"));
        assertFalse(texto(vistaPrimera, R.id.textoDatosMiBono).contains("99,99 €"));
        InicioClienteActivity segunda = abrirPerfil(otro);
        View vistaSegunda = vistaPerfil(segunda);
        assertTrue(texto(vistaSegunda, R.id.textoDatosMiBono).contains("99,99 €"));
        assertFalse(texto(vistaSegunda, R.id.textoDatosMiBono).contains("15,35 €"));
        assertEquals("", texto(vistaPrimera, R.id.textoNombrePerfil));
        assertEquals("", texto(vistaPrimera, R.id.textoDatosMiBono));
    }

    @Test public void unaCargaPendienteNoMuestraDatosTrasCambiarLaSesion() throws Exception {
        insertarBono(cliente, TipoBono.MENSUAL, LocalDate.now(), 1234);
        InicioClienteActivity actividad = abrirPerfil(cliente);
        View perfil = vistaPerfil(actividad);
        irAInicio(actividad);
        CountDownLatch bloqueada = new CountDownLatch(1);
        CountDownLatch liberar = new CountDownLatch(1);
        ExecutorService ejecutor = Executors.newSingleThreadExecutor();
        Future<?> bloqueo = ejecutor.submit(() -> bd.runInTransaction(() -> {
            bloqueada.countDown();
            try { assertTrue(liberar.await(30, TimeUnit.SECONDS)); }
            catch (InterruptedException error) { Thread.currentThread().interrupt(); throw new RuntimeException(error); }
        }));
        try {
            assertTrue(bloqueada.await(10, TimeUnit.SECONDS));
            instrumentacion.runOnMainSync(() -> actividad.seleccionarPestana(R.id.pestanaPerfil));
            assertEquals("", texto(perfil, R.id.textoNombrePerfil));
            assertEquals("", texto(perfil, R.id.textoDatosMiBono));
            assertEquals(SesionActual.Acceso.NORMAL, SesionActual.autenticar(otro, SesionPrueba.CLAVE));
            String tokenNuevo = SesionActual.getToken();
            liberar.countDown();
            bloqueo.get(30, TimeUnit.SECONDS);
            esperar(actividad::isFinishing);
            assertEquals("", texto(perfil, R.id.textoDatosMiBono));
            assertTrue(SesionActual.coincide(otro.getIdUsuario(), tokenNuevo));
        } finally {
            liberar.countDown();
            ejecutor.shutdownNow();
        }
    }

    @Test public void cerrarSesionLimpiaDatosYElToken() {
        insertarBono(cliente, TipoBono.ANUAL, LocalDate.now(), 25000);
        View perfil = vistaPerfil(abrirPerfil(cliente));
        Instrumentation.ActivityMonitor login = instrumentacion.addMonitor(MainActivity.class.getName(), null, false);
        try {
            onView(withId(R.id.botonCerrarSesion)).perform(scrollTo(), click());
            Activity pantallaLogin = instrumentacion.waitForMonitorWithTimeout(login, 10000);
            assertNotNull(pantallaLogin);
            pantallas.add(pantallaLogin);
            assertNull(SesionActual.getToken());
            assertEquals("", texto(perfil, R.id.textoNombrePerfil));
            assertEquals("", texto(perfil, R.id.textoDatosMiBono));
        } finally { instrumentacion.removeMonitor(login); }
    }

    private Usuario crearCliente(String nombre) {
        Usuario usuario = new Usuario();
        usuario.setNombre(nombre);
        usuario.setEmail(UUID.randomUUID() + "@mi-bono.test");
        SesionPrueba.preparar(usuario);
        usuario.setIdUsuario((int) bd.usuarioDao().insertar(usuario));
        usuarios.add(usuario.getIdUsuario());
        return usuario;
    }

    private Bono insertarBono(Usuario usuario, TipoBono tipo, LocalDate inicio, long importe) {
        Bono bono = GestorBonos.crearBono(usuario.getIdUsuario(), tipo, inicio, importe);
        bono.setIdBono(bd.bonoDao().insertar(bono));
        return bono;
    }

    private InicioClienteActivity abrirPerfil(Usuario usuario) {
        String token = SesionPrueba.token(bd, usuario.getIdUsuario());
        Intent intent = new Intent(contexto, InicioClienteActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("idUsuario", usuario.getIdUsuario()).putExtra("tokenSesion", token)
                // El perfil debe ignorarlo y usar siempre el identificador de su sesión.
                .putExtra("idCliente", otro.getIdUsuario());
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(InicioClienteActivity.class.getName(), null, false);
        InicioClienteActivity actividad;
        try {
            instrumentacion.runOnMainSync(() -> contexto.startActivity(intent));
            actividad = (InicioClienteActivity) instrumentacion.waitForMonitorWithTimeout(monitor, 10000);
            assertNotNull(actividad);
            pantallas.add(actividad);
        } finally { instrumentacion.removeMonitor(monitor); }
        esperar(() -> texto(actividad.findViewById(android.R.id.content), R.id.textoProximaClase)
                .equals(contexto.getString(R.string.sin_proxima_clase)));
        instrumentacion.runOnMainSync(() -> actividad.seleccionarPestana(R.id.pestanaPerfil));
        esperar(() -> texto(vistaPerfil(actividad), R.id.textoEstadoMiBono).startsWith("Estado actual:"));
        return actividad;
    }

    private void irAInicio(InicioClienteActivity actividad) {
        instrumentacion.runOnMainSync(() -> actividad.seleccionarPestana(R.id.pestanaInicio));
        esperar(() -> texto(actividad.findViewById(android.R.id.content), R.id.textoProximaClase)
                .equals(contexto.getString(R.string.sin_proxima_clase)));
    }

    private View vistaPerfil(InicioClienteActivity actividad) {
        View[] vista = new View[1];
        instrumentacion.runOnMainSync(() -> {
            androidx.fragment.app.Fragment perfil = actividad.getSupportFragmentManager()
                    .findFragmentByTag(String.valueOf(R.id.pestanaPerfil));
            vista[0] = perfil == null ? null : perfil.getView();
        });
        return vista[0];
    }

    private String texto(View raiz, int id) {
        String[] valor = {""};
        instrumentacion.runOnMainSync(() -> {
            TextView vista = raiz == null ? null : raiz.findViewById(id);
            if (vista != null) valor[0] = vista.getText().toString();
        });
        return valor[0];
    }

    private void esperar(BooleanSupplier condicion) {
        long limite = SystemClock.elapsedRealtime() + 15000;
        while (!condicion.getAsBoolean() && SystemClock.elapsedRealtime() < limite) SystemClock.sleep(50);
        assertTrue("No llegó el resultado esperado", condicion.getAsBoolean());
    }
}
