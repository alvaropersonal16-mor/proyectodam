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

public class InicioClienteActivity extends AppCompatActivity {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private TextView textoSaludo;
    private TextView textoEstadoClases;
    private LinearLayout listaClases;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_inicio_cliente);

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        if (idUsuario <= 0) {
            Toast.makeText(this, R.string.usuario_login_no_recibido, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        textoSaludo = findViewById(R.id.textoSaludo);
        textoEstadoClases = findViewById(R.id.textoEstadoClases);
        listaClases = findViewById(R.id.listaClases);

        Button botonMisReservas = findViewById(R.id.botonMisReservas);
        botonMisReservas.setOnClickListener(v -> {
            Intent intent = new Intent(InicioClienteActivity.this, MisReservasActivity.class);
            intent.putExtra("idUsuario", idUsuario);
            startActivity(intent);
        });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (idUsuario > 0 && !isFinishing()) {
            // También refresca el listado al volver desde el detalle o desde Mis reservas.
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
                if (usuario == null || usuario.getEsAdministrador()) {
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(this, R.string.acceso_solo_clientes,
                                Toast.LENGTH_SHORT).show();
                        finish();
                    });
                    return;
                }

                String nombre = usuario.getNombre();
                String saludo = nombre == null || nombre.trim().isEmpty()
                        ? getString(R.string.saludo_generico)
                        : getString(R.string.saludo_usuario, nombre.trim());

                List<Clase> clases = baseDatos.claseDao().obtenerTodas();
                List<Integer> disponiblesPorClase = new ArrayList<>();
                for (Clase clase : clases) {
                    // Las plazas disponibles ocupan la misma posición que su clase.
                    int inscritos = baseDatos.reservaDao().contarPorClase(clase.getIdClase());
                    disponiblesPorClase.add(clase.getCapacidad() - inscritos);
                }
                runOnUiThread(() -> {
                    textoSaludo.setText(saludo);
                    mostrarClases(clases, disponiblesPorClase);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar las clases del cliente", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoEstadoClases.setText(R.string.error_cargar_clases);
                });
            }
        });
    }

    private void mostrarClases(List<Clase> clases, List<Integer> disponiblesPorClase) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        listaClases.removeAllViews();
        for (int indice = 0; indice < clases.size(); indice++) {
            Clase clase = clases.get(indice);
            int disponibles = disponiblesPorClase.get(indice);

            View fila = getLayoutInflater().inflate(R.layout.item_clase_cliente, listaClases, false);
            TextView textoClase = fila.findViewById(R.id.textoDatosClaseCliente);
            TextView textoCompleta = fila.findViewById(R.id.textoClaseCompleta);
            Button botonVerClase = fila.findViewById(R.id.botonVerClase);

            // Si hay más reservas que capacidad no se muestran plazas negativas.
            textoClase.setText(getString(R.string.datos_clase_cliente, clase.getNombre(),
                    clase.getFecha(), clase.getHora(), clase.getCapacidad(),
                    Math.max(disponibles, 0)));
            textoCompleta.setVisibility(disponibles <= 0 ? View.VISIBLE : View.GONE);
            botonVerClase.setOnClickListener(v -> {
                Intent intent = new Intent(InicioClienteActivity.this, DetalleClaseActivity.class);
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
