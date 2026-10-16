package com.example.gymmanager;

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
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MisReservasActivity extends AppCompatActivity {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private TextView textoReservas;
    private LinearLayout listaReservas;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);



        setContentView(R.layout.activity_mis_reservas);
        Button botonVolver = findViewById(R.id.botonVolver);

        botonVolver.setOnClickListener(v -> {
            finish();
        });

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        if (idUsuario <= 0) {
            Toast.makeText(this, "No se ha recibido el usuario del login",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        textoReservas = findViewById(R.id.textoReservas);
        listaReservas = findViewById(R.id.listaReservas);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (idUsuario > 0 && !isFinishing()) {
            cargarReservas();
        }
    }

    private void cargarReservas() {
        listaReservas.removeAllViews();
        textoReservas.setVisibility(View.VISIBLE);
        textoReservas.setText("Cargando reservas...");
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
                        Toast.makeText(this, "Usuario cliente no válido",
                                Toast.LENGTH_SHORT).show();
                        finish();
                    });
                    return;
                }
                List<Reserva> reservas = baseDatos.reservaDao().obtenerPorUsuario(idUsuario);
                List<Clase> clases = new ArrayList<>();

                for (Reserva reserva : reservas) {
                    // Cada clase ocupa la misma posición que su reserva.
                    clases.add(baseDatos.claseDao().buscarPorId(reserva.getIdClase()));
                }

                runOnUiThread(() -> mostrarReservas(reservas, clases));
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar las reservas del cliente", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoReservas.setText("No se han podido cargar las reservas. Inténtalo de nuevo.");
                });
            }
        });
    }

    private void mostrarReservas(List<Reserva> reservas, List<Clase> clases) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        listaReservas.removeAllViews();
        for (int indice = 0; indice < reservas.size(); indice++) {
            Reserva reserva = reservas.get(indice);
            Clase clase = clases.get(indice);
            // La clase puede haberse eliminado después de leer las reservas.
            if (clase == null) {
                continue;
            }

            View fila = getLayoutInflater().inflate(R.layout.item_reserva, listaReservas, false);
            TextView textoNombre = fila.findViewById(R.id.textoNombreClaseReservada);
            TextView textoClase = fila.findViewById(R.id.textoClaseReservada);
            Button botonCancelar = fila.findViewById(R.id.botonCancelarReserva);
            textoNombre.setText(clase.getNombre());
            textoClase.setText(getString(R.string.fecha_hora_reserva,
                    clase.getFecha(), clase.getHora()));
            botonCancelar.setOnClickListener(v -> confirmarCancelacion(reserva, botonCancelar));
            listaReservas.addView(fila);
        }

        textoReservas.setText("No tienes reservas");
        textoReservas.setVisibility(listaReservas.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    // La reserva solo se cancela si el usuario pulsa "Sí, cancelar".
    private void confirmarCancelacion(Reserva reserva, Button botonCancelar) {
        new AlertDialog.Builder(this)
                .setMessage(R.string.confirmar_cancelar_reserva)
                .setNegativeButton(R.string.volver_dialogo, null)
                .setPositiveButton(R.string.si_cancelar,
                        (dialogo, boton) -> cancelarReserva(reserva, botonCancelar))
                .show();
    }

    private void cancelarReserva(Reserva reserva, Button botonCancelar) {
        // Solo se permite eliminar una reserva cargada para este usuario.
        if (reserva.getIdUsuario() != idUsuario) {
            Toast.makeText(this, "No puedes cancelar esta reserva", Toast.LENGTH_SHORT).show();
            return;
        }
        botonCancelar.setEnabled(false);
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                // @Delete elimina únicamente el registro con este idReserva.
                baseDatos.reservaDao().eliminar(reserva);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    Toast.makeText(this, "Reserva cancelada", Toast.LENGTH_SHORT).show();
                    cargarReservas();
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cancelar la reserva", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    botonCancelar.setEnabled(true);
                    Toast.makeText(this, "No se ha podido cancelar la reserva. Inténtalo de nuevo.",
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
