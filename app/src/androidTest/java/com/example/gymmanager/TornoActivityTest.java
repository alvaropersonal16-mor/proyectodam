package com.example.gymmanager;

import android.Manifest;
import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.os.SystemClock;
import android.widget.TextView;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.modelo.Usuario;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static org.junit.Assert.*;

// Solo instalación del ticket. Las imágenes reales de la cámara no se sustituyen en producción.
@RunWith(AndroidJUnit4.class)
public class TornoActivityTest {
    private Instrumentation inst;
    private Context contexto;
    private GymManagerDatabase bd;
    private final List<Integer> usuarios = new ArrayList<>();
    private final List<Activity> pantallas = new ArrayList<>();

    @Before public void preparar() {
        inst = InstrumentationRegistry.getInstrumentation();
        contexto = inst.getTargetContext();
        assertEquals("com.example.gymmanager.ticket355", contexto.getPackageName());
        bd = GymManagerDatabase.obtenerInstancia(contexto);
        SesionActual.cerrar();
    }

    @After public void limpiar() {
        inst.runOnMainSync(() -> { for (Activity pantalla : pantallas) pantalla.finish(); });
        inst.waitForIdleSync();
        SesionActual.cerrar();
        if (bd != null) for (int id : usuarios) {
            bd.getOpenHelper().getWritableDatabase().execSQL("DELETE FROM usuarios WHERE idUsuario = ?", new Object[]{id});
        }
    }

    @Test public void pantallaNoEstaExportada() throws Exception {
        ActivityInfo info = contexto.getPackageManager().getActivityInfo(
                new android.content.ComponentName(contexto, TornoActivity.class), 0);
        assertFalse(info.exported);
    }

    @Test public void clienteAutenticadoEsDevueltoAlLogin() {
        Usuario cliente = crearUsuario(false);
        String token = SesionPrueba.token(bd, cliente.getIdUsuario());
        Instrumentation.ActivityMonitor monitor = inst.addMonitor(MainActivity.class.getName(), null, false);
        try {
            abrir(cliente, token);
            Activity login = monitor.waitForActivityWithTimeout(5000);
            assertNotNull(login);
            pantallas.add(login);
            assertFalse(SesionActual.coincide(cliente.getIdUsuario(), token));
        } finally { inst.removeMonitor(monitor); }
    }

    @Test public void administradorVeCamaraConTornoCerradoYNoRegistraSinQr() {
        Usuario administrador = crearUsuario(true);
        String token = SesionPrueba.token(bd, administrador.getIdUsuario());
        TornoActivity pantalla = abrir(administrador, token);
        esperarVisible(pantalla);
        // Confirma que llegan imágenes reales de CameraX a ML Kit y se detecta la retirada.
        long limite = SystemClock.elapsedRealtime() + 45000;
        boolean[] preparado = {false};
        while (!preparado[0] && SystemClock.elapsedRealtime() < limite) {
            inst.runOnMainSync(() -> preparado[0] = contexto.getString(R.string.torno_preparado).equals(
                    ((TextView) pantalla.findViewById(R.id.textoDetalleTorno)).getText().toString()));
            if (!preparado[0]) SystemClock.sleep(100);
        }
        String[] mensaje = {""};
        inst.runOnMainSync(() -> mensaje[0] = ((TextView) pantalla.findViewById(R.id.textoDetalleTorno)).getText().toString());
        assertTrue("La sesión del administrador debe seguir activa", SesionActual.coincide(administrador.getIdUsuario(), token));
        assertTrue("La cámara debe entregar imágenes al lector. Estado: " + mensaje[0], preparado[0]);
        inst.runOnMainSync(() -> {
            assertEquals(contexto.getString(R.string.torno_cerrado),
                    ((TextView) pantalla.findViewById(R.id.textoEstadoTorno)).getText().toString());
            assertNotNull(pantalla.findViewById(R.id.vistaCamaraTorno));
        });
        assertTrue(bd.accesoDao().obtenerPorUsuario(administrador.getIdUsuario()).isEmpty());
        assertEquals(android.content.pm.PackageManager.PERMISSION_GRANTED,
                contexto.checkSelfPermission(Manifest.permission.CAMERA));
    }

    private Usuario crearUsuario(boolean admin) {
        Usuario usuario = new Usuario();
        SesionPrueba.preparar(usuario);
        usuario.setNombre("Demo pantalla torno");
        usuario.setEmail(UUID.randomUUID() + "@torno.test");
        usuario.setEsAdministrador(admin);
        usuario.setIdUsuario((int) bd.usuarioDao().insertar(usuario));
        usuarios.add(usuario.getIdUsuario());
        return usuario;
    }

    private TornoActivity abrir(Usuario usuario, String token) {
        Intent intent = new Intent(contexto, TornoActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra("idUsuario", usuario.getIdUsuario()).putExtra("tokenSesion", token);
        TornoActivity pantalla = (TornoActivity) inst.startActivitySync(intent);
        pantallas.add(pantalla);
        inst.waitForIdleSync();
        return pantalla;
    }

    private void esperarVisible(TornoActivity pantalla) {
        long limite = SystemClock.elapsedRealtime() + 5000;
        boolean[] visible = {false};
        while (!visible[0] && SystemClock.elapsedRealtime() < limite) {
            inst.runOnMainSync(() -> visible[0] = pantalla.findViewById(R.id.textoEstadoTorno).isShown());
            if (!visible[0]) SystemClock.sleep(50);
        }
        assertTrue(visible[0]);
    }
}
