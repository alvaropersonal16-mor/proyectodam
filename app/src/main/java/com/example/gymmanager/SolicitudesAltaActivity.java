package com.example.gymmanager;

import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.GestorSolicitudes;
import com.example.gymmanager.modelo.Usuario;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SolicitudesAltaActivity extends ActividadProtegida {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idAdministrador;
    private TextView textoEstado;
    private LinearLayout listaSolicitudes;
    private boolean resolviendo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_solicitudes_alta);
        findViewById(R.id.botonVolver).setOnClickListener(v -> finish());
        idAdministrador = getIntent().getIntExtra("idUsuario", -1);
        if (idAdministrador <= 0) {
            Toast.makeText(this, R.string.usuario_login_no_recibido, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }
        textoEstado = findViewById(R.id.textoEstadoSolicitudes);
        listaSolicitudes = findViewById(R.id.listaSolicitudes);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (vista, insets) -> {
            Insets espacios = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            vista.setPadding(espacios.left, espacios.top, espacios.right, espacios.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (idAdministrador > 0 && !isFinishing() && !resolviendo) {
            cargarSolicitudes();
        }
    }

    private void cargarSolicitudes() {
        listaSolicitudes.removeAllViews();
        textoEstado.setVisibility(View.VISIBLE);
        textoEstado.setText(R.string.solicitudes_cargando);
        ejecutorDatos.execute(() -> {
            try {
                List<Usuario> solicitudes = GestorSolicitudes.obtenerPendientes(
                        GymManagerDatabase.obtenerInstancia(getApplicationContext()), tokenSesion, idAdministrador);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (solicitudes == null) {
                        cerrarPorPermisos();
                        return;
                    }
                    mostrarSolicitudes(solicitudes);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al consultar solicitudes", error);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        textoEstado.setText(R.string.solicitudes_error);
                    }
                });
            }
        });
    }

    private void mostrarSolicitudes(List<Usuario> solicitudes) {
        listaSolicitudes.removeAllViews();
        textoEstado.setVisibility(solicitudes.isEmpty() ? View.VISIBLE : View.GONE);
        textoEstado.setText(R.string.solicitudes_vacias);
        for (Usuario cliente : solicitudes) {
            View fila = getLayoutInflater().inflate(R.layout.item_solicitud_alta, listaSolicitudes, false);
            TextView nombre = fila.findViewById(R.id.textoNombreSolicitud);
            TextView datos = fila.findViewById(R.id.textoDatosSolicitud);
            nombre.setText(nombreCliente(cliente));
            String telefono = cliente.getTelefono();
            if (telefono == null || telefono.trim().isEmpty()) {
                telefono = getString(R.string.telefono_no_registrado);
            }
            datos.setText(getString(R.string.solicitud_datos, cliente.getEmail(), telefono));
            Button aprobar = fila.findViewById(R.id.botonAprobarSolicitud);
            Button rechazar = fila.findViewById(R.id.botonRechazarSolicitud);
            aprobar.setOnClickListener(v -> confirmar(cliente, true));
            rechazar.setOnClickListener(v -> confirmar(cliente, false));
            listaSolicitudes.addView(fila);
        }
    }

    private String nombreCliente(Usuario cliente) {
        return cliente.getNombre() == null || cliente.getNombre().trim().isEmpty()
                ? getString(R.string.solicitud_sin_nombre) : cliente.getNombre();
    }

    private void confirmar(Usuario cliente, boolean aprobar) {
        if (resolviendo) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(aprobar ? R.string.aprobar_solicitud : R.string.rechazar_solicitud)
                .setMessage(getString(aprobar ? R.string.confirmar_aprobar_solicitud
                        : R.string.confirmar_rechazar_solicitud, nombreCliente(cliente), cliente.getEmail()))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(aprobar ? R.string.aprobar_solicitud : R.string.rechazar_solicitud,
                        (dialogo, opcion) -> resolver(cliente.getIdUsuario(), aprobar))
                .show();
    }

    private void resolver(int idCliente, boolean aprobar) {
        if (resolviendo) {
            return;
        }
        resolviendo = true;
        listaSolicitudes.removeAllViews();
        textoEstado.setVisibility(View.VISIBLE);
        textoEstado.setText(R.string.solicitud_resolviendo);
        ejecutorDatos.execute(() -> {
            int mensaje;
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(getApplicationContext());
                mensaje = aprobar ? GestorSolicitudes.aprobar(baseDatos, tokenSesion, idAdministrador, idCliente)
                        : GestorSolicitudes.rechazar(baseDatos, tokenSesion, idAdministrador, idCliente);
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al resolver solicitud", error);
                mensaje = R.string.solicitud_error_guardar;
            }
            final int resultado = mensaje;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                resolviendo = false;
                if (resultado == R.string.acceso_solo_administrador) {
                    cerrarPorPermisos();
                    return;
                }
                Toast.makeText(this, resultado, Toast.LENGTH_LONG).show();
                cargarSolicitudes();
            });
        });
    }

    private void cerrarPorPermisos() {
        Toast.makeText(this, R.string.acceso_solo_administrador, Toast.LENGTH_SHORT).show();
        volverAlLogin();
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
