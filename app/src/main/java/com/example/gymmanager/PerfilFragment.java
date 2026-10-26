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
import androidx.fragment.app.FragmentActivity;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.recordatorios.RecordatoriosClase;
import com.example.gymmanager.modelo.Usuario;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Sección "Perfil": nombre y correo del cliente y botón para cerrar sesión.
public class PerfilFragment extends Fragment {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private TextView textoNombre;
    private TextView textoEmail;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_perfil, contenedor, false);
    }

    @Override
    public void onViewCreated(@NonNull View vista, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(vista, savedInstanceState);
        textoNombre = vista.findViewById(R.id.textoNombrePerfil);
        textoEmail = vista.findViewById(R.id.textoEmailPerfil);
        Button botonCerrarSesion = vista.findViewById(R.id.botonCerrarSesion);
        botonCerrarSesion.setOnClickListener(v -> cerrarSesion());
        vista.findViewById(R.id.botonMisClasesPerfil).setOnClickListener(v ->
                ((InicioClienteActivity) requireActivity()).abrirMisClases());
    }

    @Override
    public void onResume() {
        super.onResume();
        cargarPerfil();
    }

    private void cargarPerfil() {
        FragmentActivity actividad = requireActivity();
        int idUsuario = ((InicioClienteActivity) actividad).getIdUsuario();
        // No conservar datos anteriores si el usuario deja de tener acceso.
        textoNombre.setText("");
        textoEmail.setText("");
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        actividad.getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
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
                    textoNombre.setText(usuario.getNombre());
                    textoEmail.setText(getString(R.string.email_cliente, usuario.getEmail()));
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar el perfil", error);
            }
        });
    }

    // Vuelve al login y borra las pantallas anteriores, así "Atrás" no regresa al perfil.
    private void cerrarSesion() {
        RecordatoriosClase.desactivar(requireContext());
        Intent intent = new Intent(requireActivity(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    @Override
    public void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
