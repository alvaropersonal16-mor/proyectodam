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
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DetalleClaseActivity extends AppCompatActivity {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private int idClase;
    private Button botonReservar;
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

        botonReservar = findViewById(R.id.botonReservar);
        botonReservar.setEnabled(false);
        botonReservar.setOnClickListener(v -> reservarClase());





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
        botonReservar.setEnabled(false);
        botonReservar.setText("Cargando...");
        textoNombreClase.setText("Cargando clase...");
        textoFechaClase.setText("");
        textoHoraClase.setText("");
        textoCapacidadClase.setText("");
        textoPlazasDisponibles.setText("");

        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                Clase clase = baseDatos.claseDao().buscarPorId(idClase);
                boolean yaReservada = clase != null
                        && baseDatos.reservaDao().existeReserva(idUsuario, idClase);
                int plazasDisponibles = clase == null ? 0 : clase.getCapacidad()
                        - baseDatos.reservaDao().contarPorClase(idClase);

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (usuario == null) {
                        Toast.makeText(this, "El usuario ya no existe", Toast.LENGTH_SHORT).show();
                        finish();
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

                    if (usuario.getEsAdministrador()) {
                        botonReservar.setText("Solo clientes pueden reservar");
                    } else if (yaReservada) {
                        botonReservar.setText("Ya tienes una reserva");
                    } else if (plazasDisponibles <= 0) {
                        botonReservar.setText("Clase completa");
                    } else {
                        botonReservar.setText("RESERVAR");
                        botonReservar.setEnabled(true);
                    }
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

    private void reservarClase() {
        // Impide pulsaciones repetidas mientras se comprueba y guarda la reserva.
        botonReservar.setEnabled(false);
        botonReservar.setText("Reservando...");

        ejecutorDatos.execute(() -> {
            String mensaje;
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                mensaje = reservarEnRoom(baseDatos);
            } catch (RuntimeException error) {
                // La excepción sale de la transacción: Room deshace la operación.
                Log.e("GymManager", "Error al guardar la reserva", error);
                mensaje = "No se ha podido realizar la reserva. Inténtalo de nuevo.";
            }

            final String mensajeResultado = mensaje;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(this, mensajeResultado, Toast.LENGTH_SHORT).show();
                // Vuelve a leer las plazas y si el usuario ya tiene una reserva.
                cargarClase();
            });
        });
    }

    private String reservarEnRoom(GymManagerDatabase baseDatos) {
        // Las comprobaciones y la inserción forman una única operación de Room.
        return baseDatos.runInTransaction(() -> {
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
            Clase clase = baseDatos.claseDao().buscarPorId(idClase);
            if (usuario == null) {
                return "El usuario ya no existe";
            }
            if (clase == null) {
                return "La clase ya no está disponible";
            }
            if (usuario.getEsAdministrador()) {
                return "Solo clientes pueden reservar";
            }
            if (baseDatos.reservaDao().existeReserva(idUsuario, idClase)) {
                return "Ya tienes una reserva";
            }

            int numeroReservas = baseDatos.reservaDao().contarPorClase(idClase);
            if (numeroReservas >= clase.getCapacidad()) {
                return "Clase completa";
            }

            Reserva reserva = new Reserva();
            reserva.setIdUsuario(idUsuario);
            reserva.setIdClase(idClase);
            baseDatos.reservaDao().insertar(reserva);
            return "Reserva realizada correctamente";
        });
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
