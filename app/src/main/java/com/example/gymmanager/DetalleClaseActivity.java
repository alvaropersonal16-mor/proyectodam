package com.example.gymmanager;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import android.widget.Button;
import android.widget.Toast;
import android.widget.TextView;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DetalleClaseActivity extends AppCompatActivity {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private int idClase;
    private TextView textoNombreClase;
    private TextView textoFechaClase;
    private TextView textoHoraClase;
    private TextView textoCapacidadClase;
    private TextView textoPlazasDisponibles;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);

        setContentView(R.layout.activity_detalle_clase);
        Button botonVolver = findViewById(R.id.botonVolver);

        botonVolver.setOnClickListener(v -> {
            finish();
        });

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        idClase = getIntent().getIntExtra("idClase", -1);
        if (idUsuario <= 0 || idClase <= 0) {
            Toast.makeText(this, "No se han recibido el usuario y la clase",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        textoNombreClase = findViewById(R.id.textoNombreClase);
        textoFechaClase = findViewById(R.id.textoFechaClase);
        textoHoraClase = findViewById(R.id.textoHoraClase);
        textoCapacidadClase = findViewById(R.id.textoCapacidadClase);
        textoPlazasDisponibles = findViewById(R.id.textoPlazasDisponibles);

        Button botonReservar= findViewById(R.id.botonReservar);


        botonReservar.setOnClickListener( v -> {
                    Toast.makeText (this, "Reserva realizada correctamente", Toast.LENGTH_SHORT).show();
                });





        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (idUsuario > 0 && idClase > 0 && !isFinishing()) {
            cargarClase();
        }
    }

    private void cargarClase() {
        textoNombreClase.setText("Cargando clase...");
        textoFechaClase.setText("");
        textoHoraClase.setText("");
        textoCapacidadClase.setText("");
        textoPlazasDisponibles.setText("");

        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                Clase clase = baseDatos.claseDao().buscarPorId(idClase);
                int plazasDisponibles = clase == null ? 0 : clase.getCapacidad()
                        - baseDatos.reservaDao().contarPorClase(idClase);

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (clase == null) {
                        Toast.makeText(this, "La clase ya no está disponible",
                                Toast.LENGTH_SHORT).show();
                        finish();
                        return;
                    }
                    textoNombreClase.setText(clase.getNombre());
                    textoFechaClase.setText("Fecha: " + clase.getFecha());
                    textoHoraClase.setText("Hora: " + clase.getHora());
                    textoCapacidadClase.setText("Capacidad: " + clase.getCapacidad() + " personas");
                    textoPlazasDisponibles.setText("Plazas disponibles: " + plazasDisponibles);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar el detalle de la clase", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    Toast.makeText(this, "No se han podido cargar los datos de la clase",
                            Toast.LENGTH_SHORT).show();
                    finish();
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
