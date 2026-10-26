package com.example.gymmanager;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import android.content.Intent;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.logica.ValidacionesRegistro;
import com.example.gymmanager.recordatorios.RecordatoriosClase;
import com.example.gymmanager.seguridad.SesionActual;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private final ExecutorService ejecutorLogin = Executors.newSingleThreadExecutor();
    private EditText campoEmail;
    private EditText campoContrasena;
    private Button botonIniciarSesion;
    private Button botonCrearCuenta;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        SesionActual.cerrar();
        // Entrar al login retira cualquier aviso de la cuenta anterior; no hay acceso automático.
        RecordatoriosClase.desactivar(this);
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
        botonCrearCuenta = findViewById(R.id.botonCrearCuenta);
        botonCrearCuenta.setOnClickListener(v -> {
            campoContrasena.setText("");
            startActivity(new Intent(this, RegistroActivity.class));
        });
        findViewById(R.id.botonAyudaContrasena).setOnClickListener(v ->
                new AlertDialog.Builder(this)
                        .setTitle(R.string.ayuda_contrasena)
                        .setMessage(R.string.ayuda_contrasena_mensaje)
                        .setPositiveButton(R.string.entendido, null)
                        .show());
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
        botonCrearCuenta.setEnabled(false);
        botonIniciarSesion.setText("COMPROBANDO...");
        ejecutorLogin.execute(() -> comprobarCredenciales(email, contrasena));
    }

    private void comprobarCredenciales(String email, String contrasena) {
        int mensaje;
        boolean abrirInicioCliente = false;
        boolean abrirInicioAdmin = false;
        boolean abrirCambioContrasena = false;
        int idUsuarioAutenticado = -1;
        try {
            // Tanto la apertura de Room como PBKDF2 se ejecutan en segundo plano.
            GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                    getApplicationContext());
            Usuario usuario = baseDatos.usuarioDao().buscarPorEmail(email);
            // Conserva la búsqueda exacta de cuentas anteriores y admite el correo normalizado
            // de las nuevas cuentas cuando se escribe con otras mayúsculas.
            if (usuario == null) {
                usuario = baseDatos.usuarioDao().buscarPorEmail(
                        ValidacionesRegistro.normalizarEmail(email));
            }

            SesionActual.Acceso acceso = SesionActual.autenticar(usuario, contrasena);
            if (acceso == SesionActual.Acceso.CREDENCIALES_INCORRECTAS) {
                mensaje = R.string.credenciales_incorrectas;
            } else if (acceso == SesionActual.Acceso.CUENTA_NO_ACTIVA) {
                mensaje = R.string.cuenta_no_activa;
            } else if (acceso == SesionActual.Acceso.TEMPORAL_CADUCADA) {
                mensaje = R.string.contrasena_temporal_caducada;
            } else if (acceso == SesionActual.Acceso.CAMBIO_OBLIGATORIO) {
                // Solo se abre el formulario de contraseña nueva, sin sesión normal.
                mensaje = R.string.titulo_cambio_contrasena;
                abrirCambioContrasena = true;
                idUsuarioAutenticado = usuario.getIdUsuario();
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
        final boolean debeAbrirCambio = abrirCambioContrasena;
        final int idUsuarioResultado = idUsuarioAutenticado;
        final String tokenAutenticado = SesionActual.getToken();
        final String tokenCambio = SesionActual.getTokenCambio();
        runOnUiThread(() -> {
            // Ignora el resultado si esta pantalla ya se ha cerrado o recreado.
            if (isFinishing() || isDestroyed()) {
                return;
            }
            botonIniciarSesion.setEnabled(true);
            botonCrearCuenta.setEnabled(true);
            botonIniciarSesion.setText("INICIAR SESIÓN");
            Toast.makeText(this, mensajeResultado, Toast.LENGTH_SHORT).show();
            if (debeAbrirInicioAdmin || debeAbrirInicioCliente || debeAbrirCambio) {
                // Al volver atrás al login, la contraseña ya no aparece escrita.
                campoContrasena.setText("");
            }
            if (debeAbrirCambio) {
                Intent intent = new Intent(MainActivity.this, CambioContrasenaActivity.class);
                intent.putExtra("idUsuario", idUsuarioResultado);
                intent.putExtra("tokenCambio", tokenCambio);
                startActivity(intent);
                finish();
            } else if (debeAbrirInicioAdmin) {
                RecordatoriosClase.desactivar(this);
                Intent intent = new Intent(MainActivity.this, InicioAdminActivity.class);
                intent.putExtra("idUsuario", idUsuarioResultado);
                intent.putExtra("tokenSesion", tokenAutenticado);
                startActivity(intent);
                // Se cierra el login para que "Atrás" no vuelva a él con la sesión abierta.
                finish();
            } else if (debeAbrirInicioCliente) {
                RecordatoriosClase.activarCliente(this, idUsuarioResultado, tokenAutenticado);
                Intent intent = new Intent(MainActivity.this, InicioClienteActivity.class);
                intent.putExtra("idUsuario", idUsuarioResultado);
                intent.putExtra("tokenSesion", tokenAutenticado);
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
