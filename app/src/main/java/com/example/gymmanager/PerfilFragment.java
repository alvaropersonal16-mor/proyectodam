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
import com.example.gymmanager.recordatorios.RecordatoriosClase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.modelo.Bono;
import com.example.gymmanager.modelo.EstadoBono;
import com.example.gymmanager.logica.GestorBonos;
import com.example.gymmanager.logica.ValidacionesBono;

import java.time.LocalDate;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Perfil y bono del propio cliente. No ofrece ninguna acción para cambiar bonos.
public class PerfilFragment extends Fragment {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private TextView textoNombre;
    private TextView textoEmail;
    private TextView textoEstadoBono;
    private TextView textoDatosBono;
    private TextView textoAyudaBono;
    // Una carga antigua no puede rellenar una vista nueva ni una sección oculta.
    private int revisionCarga;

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
        textoEstadoBono = vista.findViewById(R.id.textoEstadoMiBono);
        textoDatosBono = vista.findViewById(R.id.textoDatosMiBono);
        textoAyudaBono = vista.findViewById(R.id.textoAyudaMiBono);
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
        InicioClienteActivity actividad = (InicioClienteActivity) requireActivity();
        int idUsuario = actividad.getIdUsuario();
        String token = actividad.getTokenSesion();
        View vistaCarga = getView();
        int revision = ++revisionCarga;
        // No conservar datos anteriores si el usuario deja de tener acceso.
        limpiarDatos();
        textoEstadoBono.setText(R.string.bono_cargando);
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        actividad.getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                GestorBonos.ConsultaCliente consulta = GestorBonos.consultarMiBono(
                        baseDatos, token, idUsuario, LocalDate.now());
                actividad.runOnUiThread(() -> {
                    if (!cargaVigente(actividad, vistaCarga, revision)) return;
                    if (!SesionActual.esValida(usuario, token) || usuario.getEsAdministrador()) {
                        rechazarAcceso(actividad, idUsuario, token);
                        return;
                    }
                    textoNombre.setText(usuario.getNombre());
                    textoEmail.setText(getString(R.string.email_cliente, usuario.getEmail()));
                    mostrarBono(consulta);
                });
            } catch (SecurityException error) {
                actividad.runOnUiThread(() -> {
                    if (cargaVigente(actividad, vistaCarga, revision)) rechazarAcceso(actividad, idUsuario, token);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar el perfil", error);
                actividad.runOnUiThread(() -> {
                    if (!cargaVigente(actividad, vistaCarga, revision)) return;
                    limpiarDatos();
                    if (!SesionActual.coincide(idUsuario, token)) {
                        rechazarAcceso(actividad, idUsuario, token);
                    } else {
                        textoEstadoBono.setText(R.string.mi_bono_error);
                    }
                });
            }
        });
    }

    private boolean cargaVigente(InicioClienteActivity actividad, View vista, int revision) {
        return isAdded() && isResumed() && getView() == vista && revisionCarga == revision
                && !actividad.isFinishing() && !actividad.isDestroyed();
    }

    private void rechazarAcceso(InicioClienteActivity actividad, int idUsuario, String token) {
        limpiarDatos();
        if (SesionActual.coincide(idUsuario, token)) {
            Toast.makeText(actividad, R.string.acceso_solo_clientes, Toast.LENGTH_SHORT).show();
            actividad.volverAlLogin();
        } else {
            // No cerrar la sesión nueva si esta carga pertenecía a otro usuario o token.
            actividad.finish();
        }
    }

    private void mostrarBono(GestorBonos.ConsultaCliente consulta) {
        int estado = consulta.estado == EstadoBono.ACTIVO ? R.string.bono_activo
                : consulta.estado == EstadoBono.CADUCADO ? R.string.bono_caducado : R.string.bono_sin_bono;
        textoEstadoBono.setText(getString(R.string.bono_estado_actual, getString(estado)));
        Bono bono = consulta.bono;
        if (bono != null) {
            textoDatosBono.setText(getString(R.string.mi_bono_datos,
                    getResources().getStringArray(R.array.tipos_bono)[bono.getTipo().ordinal()],
                    ValidacionesBono.formatearFecha(LocalDate.parse(bono.getFechaInicio())),
                    ValidacionesBono.formatearFecha(GestorBonos.calcularUltimoDiaValido(bono)),
                    ValidacionesBono.formatearEuros(bono.getImportePagadoCentimos())));
            textoDatosBono.setVisibility(View.VISIBLE);
        }
        if (consulta.estado == EstadoBono.CADUCADO) {
            textoAyudaBono.setText(R.string.mi_bono_caducado);
        } else if (consulta.estado == EstadoBono.SIN_BONO) {
            textoAyudaBono.setText(bono == null ? getString(R.string.mi_bono_sin_bono)
                    : getString(R.string.mi_bono_futuro,
                    ValidacionesBono.formatearFecha(LocalDate.parse(bono.getFechaInicio()))));
        } else {
            return;
        }
        textoAyudaBono.setVisibility(View.VISIBLE);
    }

    private void limpiarDatos() {
        if (textoNombre == null) return;
        textoNombre.setText("");
        textoEmail.setText("");
        textoEstadoBono.setText("");
        textoDatosBono.setText("");
        textoDatosBono.setVisibility(View.GONE);
        textoAyudaBono.setText("");
        textoAyudaBono.setVisibility(View.GONE);
    }

    // Vuelve al login y borra las pantallas anteriores, así "Atrás" no regresa al perfil.
    private void cerrarSesion() {
        ++revisionCarga;
        limpiarDatos();
        SesionActual.cerrar();
        RecordatoriosClase.desactivar(requireContext());
        Intent intent = new Intent(requireActivity(), MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    @Override
    public void onPause() {
        ++revisionCarga;
        limpiarDatos();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        ++revisionCarga;
        limpiarDatos();
        textoNombre = null;
        textoEmail = null;
        textoEstadoBono = null;
        textoDatosBono = null;
        textoAyudaBono = null;
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
