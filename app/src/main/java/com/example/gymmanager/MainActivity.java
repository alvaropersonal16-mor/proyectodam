package com.example.gymmanager;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import android.content.Intent;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private final ExecutorService ejecutorLogin = Executors.newSingleThreadExecutor();
    private EditText campoEmail;
    private EditText campoContrasena;
    private Button botonIniciarSesion;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            // Deja espacio para las barras del sistema y para el teclado.
            Insets espacios = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(espacios.left, espacios.top, espacios.right, espacios.bottom);
            return insets;
        });

        campoEmail = findViewById(R.id.campoEmail);
        campoContrasena = findViewById(R.id.campoContrasena);
        botonIniciarSesion = findViewById(R.id.botonIniciarSesion);
        botonIniciarSesion.setOnClickListener(v -> iniciarSesion());
    }

    private void iniciarSesion() {
        String email = campoEmail.getText().toString().trim();
        // La contraseña se comprueba tal como se escribe, sin quitar espacios.
        String contrasena = campoContrasena.getText().toString();

        campoEmail.setError(null);
        campoContrasena.setError(null);
        boolean hayCamposVacios = false;

        if (email.isEmpty()) {
            campoEmail.setError(getString(R.string.email_obligatorio));
            hayCamposVacios = true;
        }
        if (contrasena.isEmpty()) {
            campoContrasena.setError(getString(R.string.contrasena_obligatoria));
            hayCamposVacios = true;
        }
        if (hayCamposVacios) {
            return;
        }

        botonIniciarSesion.setEnabled(false);
        botonIniciarSesion.setText("COMPROBANDO...");
        ejecutorLogin.execute(() -> comprobarCredenciales(email, contrasena));
    }

    private void comprobarCredenciales(String email, String contrasena) {
        int mensaje;
        boolean abrirInicioCliente = false;
        boolean abrirInicioAdmin = false;
        int idUsuarioAutenticado = -1;
        try {
            // Tanto la apertura de Room como PBKDF2 se ejecutan en segundo plano.
            GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                    getApplicationContext());
            Usuario usuario = baseDatos.usuarioDao().buscarPorEmail(email);

            if (usuario == null || !SeguridadContrasenas.comprobarContrasena(
                    contrasena, usuario.getContrasenaHash(), usuario.getSalContrasena())) {
                mensaje = R.string.credenciales_incorrectas;
            } else if (usuario.getEsAdministrador()) {
                mensaje = R.string.login_correcto_administrador;
                abrirInicioAdmin = true;
                idUsuarioAutenticado = usuario.getIdUsuario();
            } else {
                mensaje = R.string.login_correcto_cliente;
                abrirInicioCliente = true;
                idUsuarioAutenticado = usuario.getIdUsuario();
            }
        } catch (RuntimeException error) {
            Log.e("GymManager", "Error al comprobar el inicio de sesión", error);
            mensaje = R.string.error_inicio_sesion;
        }

        final int mensajeResultado = mensaje;
        final boolean debeAbrirInicioCliente = abrirInicioCliente;
        final boolean debeAbrirInicioAdmin = abrirInicioAdmin;
        final int idUsuarioResultado = idUsuarioAutenticado;
        runOnUiThread(() -> {
            // Ignora el resultado si esta pantalla ya se ha cerrado o recreado.
            if (isFinishing() || isDestroyed()) {
                return;
            }
            botonIniciarSesion.setEnabled(true);
            botonIniciarSesion.setText("INICIAR SESIÓN");
            Toast.makeText(this, mensajeResultado, Toast.LENGTH_SHORT).show();
            if (debeAbrirInicioAdmin || debeAbrirInicioCliente) {
                // Al volver atrás al login, la contraseña ya no aparece escrita.
                campoContrasena.setText("");
            }
            if (debeAbrirInicioAdmin) {
                Intent intent = new Intent(MainActivity.this, InicioAdminActivity.class);
                intent.putExtra("idUsuario", idUsuarioResultado);
                startActivity(intent);
                // Se cierra el login para que "Atrás" no vuelva a él con la sesión abierta.
                finish();
            } else if (debeAbrirInicioCliente) {
                Intent intent = new Intent(MainActivity.this, InicioClienteActivity.class);
                intent.putExtra("idUsuario", idUsuarioResultado);
                startActivity(intent);
                finish();
            }
        });
    }

    @Override
    protected void onDestroy() {
        ejecutorLogin.shutdown();
        super.onDestroy();
    }
}
