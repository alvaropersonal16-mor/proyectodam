package com.example.gymmanager;

import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.recordatorios.RecordatoriosClase;
import com.example.gymmanager.logica.GestorReservas;
import com.example.gymmanager.logica.ValidacionesClase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Sección "Mis clases": reservas del cliente con la opción de cancelarlas.
// Es la antigua MisReservasActivity convertida en fragment.
public class MisClasesFragment extends Fragment {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private TextView textoReservas;
    private LinearLayout listaReservas;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_mis_clases, contenedor, false);
    }

    @Override
    public void onViewCreated(@NonNull View vista, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(vista, savedInstanceState);
        idUsuario = ((InicioClienteActivity) requireActivity()).getIdUsuario();
        textoReservas = vista.findViewById(R.id.textoReservas);
        listaReservas = vista.findViewById(R.id.listaReservas);
        vista.findViewById(R.id.botonVolverMisClases).setOnClickListener(v ->
                ((InicioClienteActivity) requireActivity()).volverDeMisClases());
    }

    @Override
    public void onResume() {
        super.onResume();
        cargarReservas();
    }

    private void cargarReservas() {
        FragmentActivity actividad = requireActivity();
        listaReservas.removeAllViews();
        textoReservas.setVisibility(View.VISIBLE);
        textoReservas.setText("Cargando reservas...");
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        actividad.getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                if (usuario == null || !SesionActual.esValida(usuario, ((InicioClienteActivity) actividad).getTokenSesion()) || usuario.getEsAdministrador()) {
                    actividad.runOnUiThread(() -> {
                        if (!isAdded()) {
                            return;
                        }
                        Toast.makeText(actividad, "Usuario cliente no válido",
                                Toast.LENGTH_SHORT).show();
                        ((ActividadProtegida) actividad).volverAlLogin();
                    });
                    return;
                }
                List<Reserva> reservas = baseDatos.reservaDao().obtenerPorUsuario(idUsuario);
                List<Clase> clases = new ArrayList<>();

                for (Reserva reserva : reservas) {
                    // Cada clase ocupa la misma posición que su reserva.
                    clases.add(baseDatos.claseDao().buscarPorId(reserva.getIdClase()));
                }

                actividad.runOnUiThread(() -> mostrarReservas(reservas, clases));
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar las reservas del cliente", error);
                actividad.runOnUiThread(() -> {
                    if (!isAdded()) {
                        return;
                    }
                    textoReservas.setText("No se han podido cargar las reservas. Inténtalo de nuevo.");
                });
            }
        });
    }

    private void mostrarReservas(List<Reserva> reservas, List<Clase> clases) {
        if (!isAdded()) {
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
            TextView textoFinalizada = fila.findViewById(R.id.textoReservaFinalizada);
            Button botonCancelar = fila.findViewById(R.id.botonCancelarReserva);
            textoNombre.setText(clase.getNombre());
            textoClase.setText(getString(R.string.fecha_hora_reserva,
                    clase.getFecha(), clase.getHora()));
            // La reserva de una clase pasada se conserva como historial: se marca como finalizada
            // y no ofrece el botón de cancelar (la lógica también lo impide al confirmar).
            long ahora = System.currentTimeMillis();
            textoFinalizada.setVisibility(ValidacionesClase.estaFinalizada(clase.getFecha(),
                    clase.getHora(), ahora) ? View.VISIBLE : View.GONE);
            botonCancelar.setVisibility(ValidacionesClase.admiteCambios(clase.getFecha(),
                    clase.getHora(), ahora) ? View.VISIBLE : View.GONE);
            botonCancelar.setOnClickListener(v -> confirmarCancelacion(reserva, botonCancelar));
            listaReservas.addView(fila);
        }

        textoReservas.setText("No tienes reservas");
        textoReservas.setVisibility(listaReservas.getChildCount() == 0 ? View.VISIBLE : View.GONE);
    }

    // La reserva solo se cancela si el usuario pulsa "Sí, cancelar".
    private void confirmarCancelacion(Reserva reserva, Button botonCancelar) {
        new AlertDialog.Builder(requireActivity())
                .setMessage(R.string.confirmar_cancelar_reserva)
                .setNegativeButton(R.string.volver_dialogo, null)
                .setPositiveButton(R.string.si_cancelar,
                        (dialogo, boton) -> cancelarReserva(reserva, botonCancelar))
                .show();
    }

    private void cancelarReserva(Reserva reserva, Button botonCancelar) {
        // Solo se permite eliminar una reserva cargada para este usuario.
        FragmentActivity actividad = requireActivity();
        if (reserva.getIdUsuario() != idUsuario) {
            Toast.makeText(actividad, "No puedes cancelar esta reserva", Toast.LENGTH_SHORT).show();
            return;
        }
        botonCancelar.setEnabled(false);
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        actividad.getApplicationContext());
                // La lógica comprueba la fecha y hora al confirmar: una reserva de una clase
                // que ya ha comenzado se conserva como historial.
                String mensaje = GestorReservas.cancelar(baseDatos, ((InicioClienteActivity) actividad).getTokenSesion(), idUsuario, reserva.getIdReserva());
                RecordatoriosClase.actualizar(actividad);
                actividad.runOnUiThread(() -> {
                    if (!isAdded()) {
                        return;
                    }
                    if (GestorReservas.MENSAJE_SESION_NO_VALIDA.equals(mensaje)) {
                        ((ActividadProtegida) actividad).volverAlLogin();
                        return;
                    }
                    Toast.makeText(actividad, mensaje, Toast.LENGTH_SHORT).show();
                    cargarReservas();
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cancelar la reserva", error);
                actividad.runOnUiThread(() -> {
                    if (!isAdded()) {
                        return;
                    }
                    botonCancelar.setEnabled(true);
                    Toast.makeText(actividad, "No se ha podido cancelar la reserva. Inténtalo de nuevo.",
                            Toast.LENGTH_SHORT).show();
                });
            }
        });
    }

    @Override
    public void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
