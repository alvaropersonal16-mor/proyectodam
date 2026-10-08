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
            cargarClases();
        }
    }

    private void cargarClases() {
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
        for (int indice = 0; indice < clases.size(); indice++) {
            Clase clase = clases.get(indice);
            int inscritos = inscritosPorClase.get(indice);
            int disponibles = clase.getCapacidad() - inscritos;

            View fila = getLayoutInflater().inflate(R.layout.item_clase_admin, listaClases, false);
            TextView textoClase = fila.findViewById(R.id.textoDatosClaseAdmin);
            Button botonVerInscritos = fila.findViewById(R.id.botonVerInscritos);
            textoClase.setText(getString(R.string.datos_clase_admin, clase.getNombre(),
                    clase.getFecha(), clase.getHora(), clase.getCapacidad(), inscritos, disponibles));
            botonVerInscritos.setOnClickListener(v -> {
                Intent intent = new Intent(GestionClasesActivity.this, InscritosClaseActivity.class);
                intent.putExtra("idUsuario", idUsuario);
                intent.putExtra("idClase", clase.getIdClase());
                startActivity(intent);
            });
            listaClases.addView(fila);
        }

        textoEstadoClases.setText(R.string.no_hay_clases);
        textoEstadoClases.setVisibility(clases.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
