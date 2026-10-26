package com.example.gymmanager;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.ValidacionesClase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Usuario;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Resumen del cliente. Solo consulta datos; las reservas se gestionan en las pantallas existentes.
public class InicioFragment extends Fragment {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private TextView textoSaludo;
    private TextView textoProximaClase;
    private TextView textoDatosProximaClase;
    private Button botonVerProximaClase;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_inicio, contenedor, false);
    }

    @Override
    public void onViewCreated(@NonNull View vista, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(vista, savedInstanceState);
        textoSaludo = vista.findViewById(R.id.textoSaludoInicio);
        textoProximaClase = vista.findViewById(R.id.textoProximaClase);
        textoDatosProximaClase = vista.findViewById(R.id.textoDatosProximaClase);
        botonVerProximaClase = vista.findViewById(R.id.botonVerProximaClase);
        InicioClienteActivity actividad = (InicioClienteActivity) requireActivity();
        vista.findViewById(R.id.botonMisClasesInicio).setOnClickListener(v -> actividad.abrirMisClases());
        vista.findViewById(R.id.botonClasesInicio).setOnClickListener(v ->
                actividad.seleccionarPestana(R.id.pestanaClases));
        vista.findViewById(R.id.botonQrInicio).setOnClickListener(v ->
                actividad.seleccionarPestana(R.id.pestanaMiQr));
    }

    @Override
    public void onResume() {
        super.onResume();
        cargarResumen();
    }

    private void cargarResumen() {
        InicioClienteActivity actividad = (InicioClienteActivity) requireActivity();
        int idUsuario = actividad.getIdUsuario();
        // Se oculta la acción anterior mientras se consulta, para no abrir una reserva cancelada.
        botonVerProximaClase.setVisibility(View.GONE);
        textoProximaClase.setText(R.string.cargando_resumen_inicio);
        textoDatosProximaClase.setText("");
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        actividad.getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                Clase proxima = null;
                if (SesionActual.esValida(usuario, actividad.getTokenSesion()) && !usuario.getEsAdministrador()) {
                    proxima = buscarProximaClase(baseDatos, actividad.getTokenSesion(), idUsuario, System.currentTimeMillis());
                }
                Clase claseEncontrada = proxima;
                actividad.runOnUiThread(() -> {
                    if (!isAdded() || getView() == null
                            || actividad.isFinishing() || actividad.isDestroyed()) {
                        return;
                    }
                    if (usuario == null || !SesionActual.esValida(usuario, ((InicioClienteActivity) actividad).getTokenSesion()) || usuario.getEsAdministrador()) {
                        Toast.makeText(actividad, R.string.acceso_solo_clientes,
                                Toast.LENGTH_SHORT).show();
                        ((ActividadProtegida) actividad).volverAlLogin();
                        return;
                    }
                    String nombre = usuario.getNombre();
                    textoSaludo.setText(nombre == null || nombre.trim().isEmpty()
                            ? getString(R.string.saludo_generico)
                            : getString(R.string.saludo_usuario, nombre.trim()));
                    mostrarProximaClase(claseEncontrada, idUsuario);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar el inicio del cliente", error);
                actividad.runOnUiThread(() -> {
                    if (isAdded() && getView() != null) {
                        textoProximaClase.setText(R.string.error_cargar_resumen_inicio);
                        textoDatosProximaClase.setText("");
                        botonVerProximaClase.setVisibility(View.GONE);
                    }
                });
            }
        });
    }

    @Nullable
    static Clase buscarProximaClase(GymManagerDatabase baseDatos, String tokenSesion, int idUsuario, long ahoraMillis) {
        Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
        if (!SesionActual.esValida(usuario, tokenSesion) || usuario.getEsAdministrador()) {
            return null;
        }
        // El DAO ya ordena por año, mes, día y hora. La primera reserva futura es la próxima.
        for (Clase clase : baseDatos.claseDao().obtenerTodas()) {
            if (ValidacionesClase.admiteCambios(clase.getFecha(), clase.getHora(), ahoraMillis)
                    && baseDatos.reservaDao().existeReserva(idUsuario, clase.getIdClase())) {
                return clase;
            }
        }
        return null;
    }

    private void mostrarProximaClase(@Nullable Clase clase, int idUsuario) {
        if (clase == null) {
            textoProximaClase.setText(R.string.sin_proxima_clase);
            textoDatosProximaClase.setText(R.string.sin_proxima_clase_explicacion);
            return;
        }
        textoProximaClase.setText(clase.getNombre());
        textoDatosProximaClase.setText(getString(R.string.proxima_clase_datos,
                clase.getFecha(), clase.getHora()));
        botonVerProximaClase.setVisibility(View.VISIBLE);
        botonVerProximaClase.setOnClickListener(v -> {
            Intent intent = new Intent(requireActivity(), DetalleClaseActivity.class);
            intent.putExtra("idUsuario", idUsuario);
                intent.putExtra("tokenSesion", ((InicioClienteActivity) requireActivity()).getTokenSesion());
            intent.putExtra("idClase", clase.getIdClase());
            startActivity(intent);
        });
    }

    @Override
    public void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
