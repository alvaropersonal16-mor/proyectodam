package com.example.gymmanager;

import android.content.Intent;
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
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Usuario;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Sección "Clases": listado de clases disponibles con acceso al detalle y la reserva.
public class ClasesFragment extends Fragment {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private TextView textoSaludo;
    private TextView textoEstadoClases;
    private LinearLayout listaClases;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_clases, contenedor, false);
    }

    @Override
    public void onViewCreated(@NonNull View vista, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(vista, savedInstanceState);
        textoSaludo = vista.findViewById(R.id.textoSaludo);
        textoEstadoClases = vista.findViewById(R.id.textoEstadoClases);
        listaClases = vista.findViewById(R.id.listaClases);
    }

    @Override
    public void onResume() {
        super.onResume();
        // También refresca el listado al volver desde el detalle de una clase.
        cargarClases();
    }

    private void cargarClases() {
        FragmentActivity actividad = requireActivity();
        int idUsuario = ((InicioClienteActivity) actividad).getIdUsuario();
        listaClases.removeAllViews();
        textoEstadoClases.setVisibility(View.VISIBLE);
        textoEstadoClases.setText(R.string.cargando_clases);

        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        actividad.getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                if (usuario == null || usuario.getEsAdministrador()) {
                    actividad.runOnUiThread(() -> {
                        if (!isAdded()) {
                            return;
                        }
                        Toast.makeText(actividad, R.string.acceso_solo_clientes,
                                Toast.LENGTH_SHORT).show();
                        actividad.finish();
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
                actividad.runOnUiThread(() -> {
                    if (!isAdded()) {
                        return;
                    }
                    textoSaludo.setText(saludo);
                    mostrarClases(clases, disponiblesPorClase, idUsuario);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar las clases del cliente", error);
                actividad.runOnUiThread(() -> {
                    if (!isAdded()) {
                        return;
                    }
                    textoEstadoClases.setText(R.string.error_cargar_clases);
                });
            }
        });
    }

    private void mostrarClases(List<Clase> clases, List<Integer> disponiblesPorClase,
                               int idUsuario) {
        listaClases.removeAllViews();
        for (int indice = 0; indice < clases.size(); indice++) {
            Clase clase = clases.get(indice);
            int disponibles = disponiblesPorClase.get(indice);

            View fila = getLayoutInflater().inflate(R.layout.item_clase_cliente, listaClases, false);
            TextView textoNombre = fila.findViewById(R.id.textoNombreClaseCliente);
            TextView textoClase = fila.findViewById(R.id.textoDatosClaseCliente);
            TextView textoPlazas = fila.findViewById(R.id.textoPlazasClaseCliente);
            TextView textoCompleta = fila.findViewById(R.id.textoClaseCompleta);
            Button botonVerClase = fila.findViewById(R.id.botonVerClase);

            textoNombre.setText(clase.getNombre());
            textoClase.setText(getString(R.string.datos_clase_cliente, clase.getFecha(),
                    clase.getHora(), clase.getCapacidad()));
            // Con plazas se muestra cuántas quedan; sin plazas, el aviso de clase completa.
            textoPlazas.setText(getResources().getQuantityString(
                    R.plurals.plazas_disponibles_cliente, disponibles, disponibles));
            textoPlazas.setVisibility(disponibles > 0 ? View.VISIBLE : View.GONE);
            textoCompleta.setVisibility(disponibles <= 0 ? View.VISIBLE : View.GONE);
            botonVerClase.setOnClickListener(v -> {
                Intent intent = new Intent(requireActivity(), DetalleClaseActivity.class);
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
    public void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
