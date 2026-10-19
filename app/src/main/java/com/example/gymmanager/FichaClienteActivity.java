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

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.ValidacionesClase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FichaClienteActivity extends AppCompatActivity {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private int idCliente;
    private TextView textoDatosFicha;
    private TextView textoReservasFicha;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ficha_cliente);

        Button botonVolver = findViewById(R.id.botonVolver);
        botonVolver.setOnClickListener(v -> finish());

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        idCliente = getIntent().getIntExtra("idCliente", -1);
        if (idUsuario <= 0 || idCliente <= 0) {
            Toast.makeText(this, R.string.usuario_cliente_no_recibidos, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        textoDatosFicha = findViewById(R.id.textoDatosFicha);
        textoReservasFicha = findViewById(R.id.textoReservasFicha);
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
        if (idUsuario > 0 && idCliente > 0 && !isFinishing()) {
            cargarFicha();
        }
    }

    private void cargarFicha() {
        textoDatosFicha.setText(R.string.cargando_ficha);
        textoReservasFicha.setText("");
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                Usuario administrador = baseDatos.usuarioDao().buscarPorId(idUsuario);
                if (administrador == null || !administrador.getEsAdministrador()) {
                    cerrarConMensaje(R.string.acceso_solo_administrador);
                    return;
                }
                Usuario cliente = baseDatos.usuarioDao().buscarPorId(idCliente);
                // Solo se muestran fichas de clientes, nunca de administradores.
                if (cliente == null || cliente.getEsAdministrador()) {
                    cerrarConMensaje(R.string.cliente_no_disponible);
                    return;
                }

                String telefono = cliente.getTelefono();
                if (telefono == null || telefono.trim().isEmpty()) {
                    telefono = getString(R.string.telefono_no_registrado);
                }
                String datos = getString(R.string.datos_ficha_cliente,
                        cliente.getNombre(), cliente.getEmail(), telefono);

                List<Reserva> reservas = baseDatos.reservaDao().obtenerPorUsuario(idCliente);
                StringBuilder clases = new StringBuilder();
                long ahora = System.currentTimeMillis();
                for (Reserva reserva : reservas) {
                    Clase clase = baseDatos.claseDao().buscarPorId(reserva.getIdClase());
                    if (clase == null) {
                        continue;
                    }
                    if (clases.length() > 0) {
                        clases.append("\n\n");
                    }
                    clases.append(getString(R.string.reserva_ficha, clase.getNombre(),
                            clase.getFecha(), clase.getHora()));
                    int estado;
                    if (ValidacionesClase.estaFinalizada(clase.getFecha(), clase.getHora(), ahora)) {
                        estado = R.string.clase_finalizada;
                    } else if (ValidacionesClase.admiteCambios(clase.getFecha(), clase.getHora(), ahora)) {
                        estado = R.string.clase_programada;
                    } else {
                        estado = R.string.fecha_hora_clase_no_validas;
                    }
                    clases.append("\n").append(getString(estado));
                }
                String resultadoReservas = clases.length() == 0
                        ? getString(R.string.sin_reservas_cliente) : clases.toString();

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoDatosFicha.setText(datos);
                    textoReservasFicha.setText(resultadoReservas);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar la ficha del cliente", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoDatosFicha.setText(R.string.error_cargar_ficha);
                });
            }
        });
    }

    private void cerrarConMensaje(int mensaje) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show();
            finish();
        });
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
