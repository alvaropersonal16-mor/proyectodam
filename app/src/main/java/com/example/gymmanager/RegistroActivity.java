package com.example.gymmanager;

import android.os.Bundle;
import android.util.Log;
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
import com.example.gymmanager.logica.GestorRegistro;
import com.example.gymmanager.logica.ValidacionesRegistro;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RegistroActivity extends AppCompatActivity {

    private final ExecutorService ejecutorRegistro = Executors.newSingleThreadExecutor();
    private EditText campoNombre;
    private EditText campoEmail;
    private EditText campoTelefono;
    private EditText campoContrasena;
    private EditText campoConfirmacion;
    private Button botonRegistrar;
    private Button botonVolver;
    private boolean guardando;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_registro);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (vista, insets) -> {
            Insets espacios = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            vista.setPadding(espacios.left, espacios.top, espacios.right, espacios.bottom);
            return insets;
        });
        campoNombre = findViewById(R.id.campoNombreRegistro);
        campoEmail = findViewById(R.id.campoEmailRegistro);
        campoTelefono = findViewById(R.id.campoTelefonoRegistro);
        campoContrasena = findViewById(R.id.campoContrasenaRegistro);
        campoConfirmacion = findViewById(R.id.campoConfirmacionRegistro);
        botonRegistrar = findViewById(R.id.botonRegistrar);
        botonVolver = findViewById(R.id.botonVolverLogin);
        botonRegistrar.setOnClickListener(v -> registrar());
        botonVolver.setOnClickListener(v -> finish());
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                // La escritura en curso termina antes de abandonar la pantalla.
                if (!guardando) {
                    finish();
                }
            }
        });
    }

    private void registrar() {
        if (guardando) {
            return;
        }
        String nombre = campoNombre.getText().toString();
        String email = campoEmail.getText().toString();
        String telefono = campoTelefono.getText().toString();
        String contrasena = campoContrasena.getText().toString();
        String confirmacion = campoConfirmacion.getText().toString();
        campoNombre.setError(null);
        campoEmail.setError(null);
        campoTelefono.setError(null);
        campoContrasena.setError(null);
        campoConfirmacion.setError(null);
        int error = ValidacionesRegistro.validar(nombre, email, telefono, contrasena, confirmacion);
        if (error != 0) {
            mostrarError(error);
            return;
        }
        guardando = true;
        botonRegistrar.setEnabled(false);
        botonVolver.setEnabled(false);
        botonRegistrar.setText(R.string.registro_guardando);
        ejecutorRegistro.execute(() -> {
            int resultado;
            try {
                resultado = GestorRegistro.registrar(GymManagerDatabase.obtenerInstancia(
                        getApplicationContext()), nombre, email, telefono, contrasena, confirmacion);
            } catch (RuntimeException fallo) {
                Log.e("GymManager", "Error al registrar la cuenta", fallo);
                resultado = R.string.registro_error;
            }
            final int mensaje = resultado;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                guardando = false;
                botonVolver.setEnabled(true);
                if (mensaje == R.string.registro_correcto) {
                    campoContrasena.setText("");
                    campoConfirmacion.setText("");
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.crear_cuenta)
                            .setMessage(R.string.registro_correcto)
                            .setCancelable(false)
                            .setPositiveButton(R.string.volver_login, (dialogo, opcion) -> finish())
                            .show();
                } else {
                    botonRegistrar.setEnabled(true);
                    botonRegistrar.setText(R.string.crear_cuenta);
                    mostrarError(mensaje);
                }
            });
        });
    }

    private void mostrarError(int mensaje) {
        EditText campo;
        if (mensaje == R.string.registro_nombre_invalido) {
            campo = campoNombre;
        } else if (mensaje == R.string.registro_email_invalido
                || mensaje == R.string.registro_email_existente) {
            campo = campoEmail;
        } else if (mensaje == R.string.registro_telefono_invalido) {
            campo = campoTelefono;
        } else if (mensaje == R.string.registro_contrasena_invalida) {
            campo = campoContrasena;
        } else if (mensaje == R.string.registro_confirmacion_invalida) {
            campo = campoConfirmacion;
        } else {
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
            return;
        }
        campo.setError(getString(mensaje));
        campo.requestFocus();
    }

    @Override
    protected void onDestroy() {
        ejecutorRegistro.shutdown();
        super.onDestroy();
    }
}
