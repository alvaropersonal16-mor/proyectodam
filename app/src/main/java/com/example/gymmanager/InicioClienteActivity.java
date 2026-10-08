package com.example.gymmanager;

import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.content.Intent;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class InicioClienteActivity extends AppCompatActivity {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private int idClase = -1;
    private Button botonVerClase;
    private TextView textoNombreClase;
    private TextView textoFechaHoraClase;
    private TextView textoPlazasDisponibles;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_inicio_cliente);

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        if (idUsuario <= 0) {
            Toast.makeText(this, "No se ha recibido el usuario del login", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        botonVerClase = findViewById((R.id.botonVerClase));
        textoNombreClase = findViewById(R.id.textoNombreClase);
        textoFechaHoraClase = findViewById(R.id.textoFechaHoraClase);
        textoPlazasDisponibles = findViewById(R.id.textoPlazasDisponibles);
        botonVerClase.setEnabled(false);


        botonVerClase.setOnClickListener(v -> {
                    Intent intent = new Intent(InicioClienteActivity.this, DetalleClaseActivity.class);
                    intent.putExtra("idUsuario", idUsuario);
                    intent.putExtra("idClase", idClase);
                    startActivity(intent);
                });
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
            // También refresca la tarjeta al volver desde el detalle.
            cargarClase();
        }
    }

    private void cargarClase() {
        idClase = -1;
        botonVerClase.setEnabled(false);
        textoNombreClase.setText("Cargando clase...");
        textoFechaHoraClase.setText("");
        textoPlazasDisponibles.setText("");

        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                // La tarjeta muestra una clase real, aunque el administrador la edite.
                List<Clase> clases = baseDatos.claseDao().obtenerTodas();
                Clase clase = clases.isEmpty() ? null : clases.get(0);
                int plazasDisponibles = clase == null ? 0 : clase.getCapacidad()
                        - baseDatos.reservaDao().contarPorClase(clase.getIdClase());

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (clase == null) {
                        textoNombreClase.setText("Clase no disponible");
                        return;
                    }
                    // Se conserva el ID real generado por Room, sin asumir que es 1.
                    idClase = clase.getIdClase();
                    textoNombreClase.setText(clase.getNombre());
                    textoFechaHoraClase.setText(clase.getFecha() + " · " + clase.getHora());
                    textoPlazasDisponibles.setText(plazasDisponibles + " plazas disponibles");
                    botonVerClase.setEnabled(true);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar la clase del inicio", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoNombreClase.setText("Clase no disponible");
                    Toast.makeText(this, "No se han podido cargar los datos de la clase",
                            Toast.LENGTH_SHORT).show();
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
