package com.example.gymmanager;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.GestorContrasenas;
import com.example.gymmanager.seguridad.SesionActual;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Única pantalla accesible con la contraseña temporal. No hereda de ActividadProtegida
// porque no hay sesión normal: usa el permiso de cambio que crea el login.
public class CambioContrasenaActivity extends AppCompatActivity {

    private final ExecutorService ejecutorCambio = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private String tokenCambio;
    private EditText campoNueva;
    private EditText campoConfirmacion;
    private Button botonGuardar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        tokenCambio = getIntent().getStringExtra("tokenCambio");
        if (SesionActual.versionCambio(idUsuario, tokenCambio) < 0) {
            volverAlLogin();
            return;
        }
        // Evita capturas y la miniatura de recientes mientras se escriben contraseñas.
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_cambio_contrasena);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets espacios = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(espacios.left, espacios.top, espacios.right, espacios.bottom);
            return insets;
        });

        campoNueva = findViewById(R.id.campoContrasenaNueva);
        campoConfirmacion = findViewById(R.id.campoConfirmacionNueva);
        botonGuardar = findViewById(R.id.botonGuardarContrasena);
        botonGuardar.setOnClickListener(v -> guardar());
        findViewById(R.id.botonCancelarCambio).setOnClickListener(v -> cancelarCambio());
        // Atrás no lleva a ninguna otra pantalla: cierra el permiso y vuelve al login.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                cancelarCambio();
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Si el permiso se cerró mientras la pantalla estaba en segundo plano, no se continúa.
        if (!isFinishing() && SesionActual.versionCambio(idUsuario, tokenCambio) < 0) {
            volverAlLogin();
        }
    }

    private void guardar() {
        String nueva = campoNueva.getText().toString();
        String confirmacion = campoConfirmacion.getText().toString();
        campoNueva.setError(null);
        campoConfirmacion.setError(null);
        botonGuardar.setEnabled(false);
        ejecutorCambio.execute(() -> {
            int mensaje;
            try {
                mensaje = GestorContrasenas.establecerContrasenaNueva(
                        GymManagerDatabase.obtenerInstancia(getApplicationContext()),
                        tokenCambio, idUsuario, nueva, confirmacion);
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cambiar la contraseña", error);
                mensaje = R.string.error_cambio_contrasena;
            }
            final int resultado = mensaje;
            runOnUiThread(() -> mostrarResultado(resultado));
        });
    }

    private void mostrarResultado(int mensaje) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        botonGuardar.setEnabled(true);
        if (mensaje == R.string.registro_contrasena_invalida || mensaje == R.string.cambio_igual_temporal) {
            campoNueva.setError(getString(mensaje));
            campoNueva.requestFocus();
        } else if (mensaje == R.string.registro_confirmacion_invalida) {
            campoConfirmacion.setError(getString(mensaje));
            campoConfirmacion.requestFocus();
        } else if (mensaje == R.string.error_cambio_contrasena) {
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
        } else {
            // Correcto, caducada o permiso no válido: siempre se vuelve a iniciar sesión.
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
            volverAlLogin();
        }
    }

    private void cancelarCambio() {
        // No basta con cerrar la pantalla: invalida el permiso que el gestor
        // volverá a comprobar justo antes de actualizar Room.
        volverAlLogin();
    }

    private void volverAlLogin() {
        SesionActual.cerrar();
        Intent login = new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(login);
        finish();
    }

    @Override
    protected void onDestroy() {
        ejecutorCambio.shutdown();
        super.onDestroy();
    }
}
