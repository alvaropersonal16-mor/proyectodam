package com.example.gymmanager;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Usuario;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GestionClasesActivity extends AppCompatActivity {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private TextView textoEstadoClases;
    private LinearLayout listaClases;
    private Button botonCrearClase;
    private boolean eliminacionEnCurso;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_gestion_clases);

        Button botonVolver = findViewById(R.id.botonVolver);
        botonVolver.setOnClickListener(v -> finish());

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        if (idUsuario <= 0) {
            Toast.makeText(this, R.string.usuario_login_no_recibido, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        textoEstadoClases = findViewById(R.id.textoEstadoClases);
        listaClases = findViewById(R.id.listaClases);
        botonCrearClase = findViewById(R.id.botonCrearClase);
        botonCrearClase.setEnabled(false);
        botonCrearClase.setOnClickListener(v -> abrirFormulario(0));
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
        if (idUsuario > 0 && !isFinishing() && !eliminacionEnCurso) {
            cargarClases();
        }
    }

    private void cargarClases() {
        botonCrearClase.setEnabled(false);
        listaClases.removeAllViews();
        textoEstadoClases.setVisibility(View.VISIBLE);
        textoEstadoClases.setText(R.string.cargando_clases);
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                if (usuario == null || !usuario.getEsAdministrador()) {
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(this, R.string.acceso_solo_administrador,
                                Toast.LENGTH_SHORT).show();
                        finish();
                    });
                    return;
                }

                List<Clase> clases = baseDatos.claseDao().obtenerTodas();
                List<Integer> inscritosPorClase = new ArrayList<>();
                for (Clase clase : clases) {
                    // El número de inscritos ocupa la misma posición que su clase.
                    inscritosPorClase.add(baseDatos.reservaDao().contarPorClase(clase.getIdClase()));
                }
                runOnUiThread(() -> mostrarClases(clases, inscritosPorClase));
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar las clases del administrador", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoEstadoClases.setText(R.string.error_cargar_clases);
                });
            }
        });
    }

    private void mostrarClases(List<Clase> clases, List<Integer> inscritosPorClase) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        listaClases.removeAllViews();
        botonCrearClase.setEnabled(true);
        for (int indice = 0; indice < clases.size(); indice++) {
            Clase clase = clases.get(indice);
            int inscritos = inscritosPorClase.get(indice);
            int disponibles = clase.getCapacidad() - inscritos;

            View fila = getLayoutInflater().inflate(R.layout.item_clase_admin, listaClases, false);
            TextView textoClase = fila.findViewById(R.id.textoDatosClaseAdmin);
            Button botonVerInscritos = fila.findViewById(R.id.botonVerInscritos);
            Button botonEditarClase = fila.findViewById(R.id.botonEditarClase);
            Button botonEliminarClase = fila.findViewById(R.id.botonEliminarClase);
            textoClase.setText(getString(R.string.datos_clase_admin, clase.getNombre(),
                    clase.getFecha(), clase.getHora(), clase.getCapacidad(), inscritos, disponibles));
            botonVerInscritos.setOnClickListener(v -> {
                if (eliminacionEnCurso) {
                    return;
                }
                Intent intent = new Intent(GestionClasesActivity.this, InscritosClaseActivity.class);
                intent.putExtra("idUsuario", idUsuario);
                intent.putExtra("idClase", clase.getIdClase());
                startActivity(intent);
            });
            botonEditarClase.setOnClickListener(v -> abrirFormulario(clase.getIdClase()));
            botonEliminarClase.setOnClickListener(v -> confirmarEliminacion(clase));
            listaClases.addView(fila);
        }

        textoEstadoClases.setText(R.string.no_hay_clases);
        textoEstadoClases.setVisibility(clases.isEmpty() ? View.VISIBLE : View.GONE);
    }

    private void abrirFormulario(int idClase) {
        if (eliminacionEnCurso) {
            return;
        }
        Intent intent = new Intent(this, FormularioClaseActivity.class);
        intent.putExtra("idUsuario", idUsuario);
        // Sin idClase, el formulario crea una clase; con idClase, la edita.
        if (idClase > 0) {
            intent.putExtra("idClase", idClase);
        }
        startActivity(intent);
    }

    private void confirmarEliminacion(Clase clase) {
        if (eliminacionEnCurso) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.eliminar_clase)
                .setMessage(getString(R.string.confirmar_eliminar_clase, clase.getNombre()))
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.eliminar, (dialogo, boton) -> eliminarClase(clase.getIdClase()))
                .show();
    }

    private void eliminarClase(int idClase) {
        if (eliminacionEnCurso) {
            return;
        }
        eliminacionEnCurso = true;
        botonCrearClase.setEnabled(false);
        // Quita las acciones mientras se comprueba y elimina la clase.
        listaClases.removeAllViews();
        textoEstadoClases.setVisibility(View.VISIBLE);
        textoEstadoClases.setText(R.string.eliminando_clase);
        ejecutorDatos.execute(() -> {
            int mensaje;
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                mensaje = eliminarEnRoom(baseDatos, idClase);
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al eliminar la clase", error);
                mensaje = R.string.error_eliminar_clase;
            }
            final int mensajeResultado = mensaje;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                eliminacionEnCurso = false;
                Toast.makeText(this, mensajeResultado, Toast.LENGTH_LONG).show();
                if (mensajeResultado == R.string.acceso_solo_administrador) {
                    finish();
                    return;
                }
                cargarClases();
            });
        });
    }

    private int eliminarEnRoom(GymManagerDatabase baseDatos, int idClase) {
        Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
        if (usuario == null || !usuario.getEsAdministrador()) {
            return R.string.acceso_solo_administrador;
        }
        if (baseDatos.reservaDao().contarPorClase(idClase) > 0) {
            return R.string.clase_con_reservas_no_eliminable;
        }

        // Repite las comprobaciones y borra dentro de la misma transacción.
        return baseDatos.runInTransaction(() -> {
            Usuario administrador = baseDatos.usuarioDao().buscarPorId(idUsuario);
            if (administrador == null || !administrador.getEsAdministrador()) {
                return R.string.acceso_solo_administrador;
            }
            Clase clase = baseDatos.claseDao().buscarPorId(idClase);
            if (clase == null) {
                return R.string.clase_no_disponible;
            }
            if (baseDatos.reservaDao().contarPorClase(idClase) > 0) {
                return R.string.clase_con_reservas_no_eliminable;
            }
            baseDatos.claseDao().eliminar(clase);
            return R.string.clase_eliminada;
        });
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
