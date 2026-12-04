package com.example.gymmanager;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class InicioAdminActivity extends ActividadProtegida {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private TextView textoSaludo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_inicio_admin);

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        if (idUsuario <= 0) {
            Toast.makeText(this, R.string.usuario_login_no_recibido, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        textoSaludo = findViewById(R.id.textoSaludo);
        View botonGestionarClases = findViewById(R.id.botonGestionarClases);
        View botonClientes = findViewById(R.id.botonClientes);
        View botonSolicitudes = findViewById(R.id.botonSolicitudesAlta);
        Button botonCerrarSesion = findViewById(R.id.botonCerrarSesionAdmin);
        botonCerrarSesion.setOnClickListener(v -> cerrarSesion());

        botonGestionarClases.setOnClickListener(v -> {
            Intent intent = new Intent(InicioAdminActivity.this, GestionClasesActivity.class);
            intent.putExtra("idUsuario", idUsuario);
            intent.putExtra("tokenSesion", tokenSesion);
            startActivity(intent);
        });
        botonClientes.setOnClickListener(v -> {
            Intent intent = new Intent(InicioAdminActivity.this, GestionClientesActivity.class);
            intent.putExtra("idUsuario", idUsuario);
            intent.putExtra("tokenSesion", tokenSesion);
            startActivity(intent);
        });
        botonSolicitudes.setOnClickListener(v -> {
            Intent intent = new Intent(this, SolicitudesAltaActivity.class);
            intent.putExtra("idUsuario", idUsuario);
            intent.putExtra("tokenSesion", tokenSesion);
            startActivity(intent);
        });
        findViewById(R.id.botonTorno).setOnClickListener(v -> {
            Intent intent = new Intent(this, TornoActivity.class);
            intent.putExtra("idUsuario", idUsuario);
            intent.putExtra("tokenSesion", tokenSesion);
            startActivity(intent);
        });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets barrasSistema = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barrasSistema.left, barrasSistema.top,
                    barrasSistema.right, barrasSistema.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (idUsuario > 0 && !isFinishing()) {
            cargarSaludo();
        }
    }

    private void cerrarSesion() {
        Intent intent = new Intent(this, MainActivity.class);
        // Crea un login vacío y elimina las pantallas de la sesión anterior.
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    private void cargarSaludo() {
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                if (usuario == null || !SesionActual.esValida(usuario, tokenSesion) || !usuario.getEsAdministrador()) {
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(this, R.string.acceso_solo_administrador,
                                Toast.LENGTH_SHORT).show();
                        volverAlLogin();
                    });
                    return;
                }

                String nombre = usuario.getNombre();
                String saludo = nombre == null || nombre.trim().isEmpty()
                        ? getString(R.string.saludo_generico)
                        : getString(R.string.saludo_usuario, nombre.trim());
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoSaludo.setText(saludo);
                });
            } catch (RuntimeException error) {
                // Si falla Room se conserva el saludo genérico del layout.
                Log.e("GymManager", "Error al cargar el saludo del administrador", error);
            }
        });
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
