package com.example.gymmanager;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.ValidacionesClase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Usuario;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class InscritosClaseActivity extends ActividadProtegida {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private int idClase;
    private TextView textoClaseInscritos;
    private TextView textoInscritos;
    private TextView textoEstadoClase;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_inscritos_clase);

        Button botonVolver = findViewById(R.id.botonVolver);
        botonVolver.setOnClickListener(v -> finish());

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        idClase = getIntent().getIntExtra("idClase", -1);
        if (idUsuario <= 0 || idClase <= 0) {
            Toast.makeText(this, R.string.usuario_clase_no_recibidos, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        textoClaseInscritos = findViewById(R.id.textoClaseInscritos);
        textoInscritos = findViewById(R.id.textoInscritos);
        textoEstadoClase = findViewById(R.id.textoEstadoClaseInscritos);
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
        if (idUsuario > 0 && idClase > 0 && !isFinishing()) {
            cargarInscritos();
        }
    }

    private void cargarInscritos() {
        textoClaseInscritos.setText("");
        textoEstadoClase.setText("");
        textoInscritos.setText(R.string.cargando_inscritos);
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

                Clase clase = baseDatos.claseDao().buscarPorId(idClase);
                if (clase == null) {
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(this, R.string.clase_no_disponible,
                                Toast.LENGTH_SHORT).show();
                        finish();
                    });
                    return;
                }

                List<Usuario> usuariosInscritos = baseDatos.reservaDao()
                        .obtenerUsuariosInscritos(idClase);
                StringBuilder contenido = new StringBuilder();
                for (Usuario cliente : usuariosInscritos) {
                    // La consulta existente devuelve usuarios; aquí solo se muestran clientes.
                    if (cliente.getEsAdministrador()) {
                        continue;
                    }
                    if (contenido.length() > 0) {
                        contenido.append("\n\n");
                    }
                    contenido.append(getString(R.string.datos_cliente_inscrito,
                            cliente.getNombre(), cliente.getEmail()));
                    String telefono = cliente.getTelefono();
                    if (telefono != null && !telefono.trim().isEmpty()) {
                        contenido.append("\n").append(getString(R.string.telefono_inscrito, telefono));
                    }
                }

                String resultado = contenido.length() == 0
                        ? getString(R.string.no_hay_inscritos) : contenido.toString();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoClaseInscritos.setText(getString(R.string.clase_de_inscritos, clase.getNombre()));
                    long ahora = System.currentTimeMillis();
                    if (ValidacionesClase.estaFinalizada(clase.getFecha(), clase.getHora(), ahora)) {
                        textoEstadoClase.setText(R.string.clase_finalizada);
                    } else if (ValidacionesClase.admiteCambios(clase.getFecha(), clase.getHora(), ahora)) {
                        textoEstadoClase.setText(R.string.clase_programada);
                    } else {
                        textoEstadoClase.setText(R.string.fecha_hora_clase_no_validas);
                    }
                    textoInscritos.setText(resultado);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar los inscritos de la clase", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoInscritos.setText(R.string.error_cargar_inscritos);
                });
            }
        });
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
