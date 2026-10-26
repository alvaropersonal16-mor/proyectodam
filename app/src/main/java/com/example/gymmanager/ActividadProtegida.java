package com.example.gymmanager;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.recordatorios.RecordatoriosClase;
import com.example.gymmanager.seguridad.SesionActual;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Reúne la comprobación de sesión y la salida segura de todas las pantallas privadas.
public abstract class ActividadProtegida extends AppCompatActivity {
    protected String tokenSesion;
    private final ExecutorService comprobaciones = Executors.newSingleThreadExecutor();
    private int revision;

    protected boolean requiereAdministrador() { return true; }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        tokenSesion = getIntent().getStringExtra("tokenSesion");
        if (!SesionActual.coincide(getIntent().getIntExtra("idUsuario", -1), tokenSesion)) {
            volverAlLogin();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isFinishing()) return;
        View contenido = findViewById(android.R.id.content);
        contenido.setVisibility(View.INVISIBLE);
        int turno = ++revision;
        comprobaciones.execute(() -> {
            boolean valida;
            try {
                Usuario usuario = GymManagerDatabase.obtenerInstancia(getApplicationContext())
                        .usuarioDao().buscarPorId(getIntent().getIntExtra("idUsuario", -1));
                valida = SesionActual.esValida(usuario, tokenSesion)
                        && usuario.getEsAdministrador() == requiereAdministrador();
            } catch (RuntimeException error) {
                valida = false; // Si falla la consulta no se permite acceder.
            }
            final boolean acceso = valida;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || revision != turno) return;
                if (!acceso) volverAlLogin();
                else contenido.setVisibility(View.VISIBLE);
            });
        });
    }

    @Override
    protected void onPause() {
        ++revision;
        findViewById(android.R.id.content).setVisibility(View.INVISIBLE);
        super.onPause();
    }

    public String getTokenSesion() { return tokenSesion; }

    public void volverAlLogin() {
        SesionActual.cerrar();
        RecordatoriosClase.desactivar(this);
        Intent login = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        super.startActivity(login);
        finish();
    }

    @Override
    protected void onDestroy() {
        comprobaciones.shutdown();
        super.onDestroy();
    }
}
