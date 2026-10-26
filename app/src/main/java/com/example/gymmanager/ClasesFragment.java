package com.example.gymmanager;

import android.content.Intent;
import android.graphics.Typeface;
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
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.CalendarioSemanal;
import com.example.gymmanager.logica.ValidacionesClase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Usuario;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Sección "Clases": calendario semanal y clases del día seleccionado, con acceso al
// detalle y la reserva.
public class ClasesFragment extends Fragment {

    private static final String CLAVE_DIA_SELECCIONADO = "diaSeleccionado";

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private Calendar diaSeleccionado;
    // Todas las clases leídas de Room y sus plazas libres (por idClase).
    private List<Clase> todasLasClases = new ArrayList<>();
    private Map<Integer, Integer> disponiblesPorClase = new HashMap<>();
    private boolean clasesCargadas;

    private TextView textoMesAnio;
    private TextView textoEstadoClases;
    private LinearLayout filaDias;
    private LinearLayout listaClases;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Al girar el dispositivo se recupera el día elegido; si no, se empieza en hoy.
        diaSeleccionado = CalendarioSemanal.soloDia(Calendar.getInstance());
        if (savedInstanceState != null && savedInstanceState.containsKey(CLAVE_DIA_SELECCIONADO)) {
            Calendar guardado = Calendar.getInstance();
            guardado.setTimeInMillis(savedInstanceState.getLong(CLAVE_DIA_SELECCIONADO));
            diaSeleccionado = CalendarioSemanal.soloDia(guardado);
        }
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putLong(CLAVE_DIA_SELECCIONADO, diaSeleccionado.getTimeInMillis());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_clases, contenedor, false);
    }

    @Override
    public void onViewCreated(@NonNull View vista, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(vista, savedInstanceState);
        textoMesAnio = vista.findViewById(R.id.textoMesAnio);
        textoEstadoClases = vista.findViewById(R.id.textoEstadoClases);
        filaDias = vista.findViewById(R.id.filaDias);
        listaClases = vista.findViewById(R.id.listaClases);

        Button botonSemanaAnterior = vista.findViewById(R.id.botonSemanaAnterior);
        Button botonSemanaSiguiente = vista.findViewById(R.id.botonSemanaSiguiente);
        // Al cambiar de semana se mueve el día elegido 7 días: sigue siendo el mismo día de la semana.
        botonSemanaAnterior.setOnClickListener(v ->
                seleccionarDia(CalendarioSemanal.sumarDias(diaSeleccionado, -7)));
        botonSemanaSiguiente.setOnClickListener(v ->
                seleccionarDia(CalendarioSemanal.sumarDias(diaSeleccionado, 7)));

        dibujarCalendario();
    }

    @Override
    public void onResume() {
        super.onResume();
        dibujarCalendario();
        // También refresca los datos al volver desde el detalle de una clase.
        cargarClases();
    }

    private void cargarClases() {
        FragmentActivity actividad = requireActivity();
        int idUsuario = ((InicioClienteActivity) actividad).getIdUsuario();
        // Al volver a la pestaña se conservan las filas mientras se refrescan los datos,
        // para no vaciar el contenido ni perder su desplazamiento durante la consulta.
        if (!clasesCargadas) {
            textoEstadoClases.setVisibility(View.VISIBLE);
            textoEstadoClases.setText(R.string.cargando_clases);
        }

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
                        Toast.makeText(actividad, R.string.acceso_solo_clientes,
                                Toast.LENGTH_SHORT).show();
                        ((ActividadProtegida) actividad).volverAlLogin();
                    });
                    return;
                }

                List<Clase> clases = baseDatos.claseDao().obtenerTodas();
                Map<Integer, Integer> disponibles = new HashMap<>();
                for (Clase clase : clases) {
                    int inscritos = baseDatos.reservaDao().contarPorClase(clase.getIdClase());
                    disponibles.put(clase.getIdClase(), clase.getCapacidad() - inscritos);
                }
                actividad.runOnUiThread(() -> {
                    if (!isAdded()) {
                        return;
                    }
                    todasLasClases = clases;
                    disponiblesPorClase = disponibles;
                    clasesCargadas = true;
                    mostrarClasesDelDia();
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar las clases del cliente", error);
                actividad.runOnUiThread(() -> {
                    if (!isAdded()) {
                        return;
                    }
                    textoEstadoClases.setVisibility(View.VISIBLE);
                    textoEstadoClases.setText(R.string.error_cargar_clases);
                });
            }
        });
    }

    // Cambia el día elegido y actualiza el calendario y la lista sin volver a leer Room.
    private void seleccionarDia(Calendar dia) {
        diaSeleccionado = dia;
        dibujarCalendario();
        if (clasesCargadas) {
            mostrarClasesDelDia();
        }
    }

    // Muestra el mes y los siete días de la semana del día seleccionado.
    private void dibujarCalendario() {
        textoMesAnio.setText(CalendarioSemanal.mesYAnio(diaSeleccionado));
        filaDias.removeAllViews();
        String[] abreviaturas = getResources().getStringArray(R.array.dias_semana_abreviados);
        List<Calendar> dias = CalendarioSemanal.diasDeLaSemana(diaSeleccionado);
        Calendar hoy = Calendar.getInstance();
        for (int indice = 0; indice < dias.size(); indice++) {
            Calendar dia = dias.get(indice);
            TextView textoDia = (TextView) getLayoutInflater()
                    .inflate(R.layout.item_dia_calendario, filaDias, false);
            boolean esHoy = CalendarioSemanal.mismoDia(dia, hoy);
            boolean seleccionado = CalendarioSemanal.mismoDia(dia, diaSeleccionado);
            String texto = abreviaturas[indice] + "\n" + dia.get(Calendar.DAY_OF_MONTH);
            textoDia.setText(esHoy ? texto + "\n" + getString(R.string.hoy) : texto);
            String descripcion = CalendarioSemanal.descripcionDia(dia);
            textoDia.setContentDescription(esHoy
                    ? getString(R.string.dia_actual_descripcion, descripcion) : descripcion);
            textoDia.setSelected(seleccionado);
            if (seleccionado) {
                marcarComoSeleccionado(textoDia);
            }
            // Hoy conserva su borde incluso cuando también es el día seleccionado.
            if (esHoy) {
                textoDia.setBackgroundResource(R.drawable.fondo_dia_actual);
            }
            textoDia.setOnClickListener(v -> seleccionarDia(dia));
            filaDias.addView(textoDia);
        }
    }

    private void marcarComoSeleccionado(TextView textoDia) {
        textoDia.setBackgroundResource(R.drawable.fondo_dia_seleccionado);
        textoDia.setTextColor(ContextCompat.getColor(requireContext(),
                R.color.cliente_sobre_azul_suave));
        textoDia.setTypeface(null, Typeface.BOLD);
    }

    private void mostrarClasesDelDia() {
        int idUsuario = ((InicioClienteActivity) requireActivity()).getIdUsuario();
        List<Clase> clasesDelDia = CalendarioSemanal.clasesDelDia(todasLasClases, diaSeleccionado);
        long ahora = System.currentTimeMillis();
        listaClases.removeAllViews();
        for (Clase clase : clasesDelDia) {
            int disponibles = disponiblesPorClase.get(clase.getIdClase());
            boolean finalizada = ValidacionesClase.estaFinalizada(
                    clase.getFecha(), clase.getHora(), ahora);

            View fila = getLayoutInflater().inflate(R.layout.item_clase_cliente, listaClases, false);
            TextView textoNombre = fila.findViewById(R.id.textoNombreClaseCliente);
            TextView textoClase = fila.findViewById(R.id.textoDatosClaseCliente);
            TextView textoPlazas = fila.findViewById(R.id.textoPlazasClaseCliente);
            TextView textoCompleta = fila.findViewById(R.id.textoClaseCompleta);
            TextView textoFinalizada = fila.findViewById(R.id.textoClaseFinalizada);
            Button botonVerClase = fila.findViewById(R.id.botonVerClase);

            textoNombre.setText(clase.getNombre());
            textoClase.setText(getString(R.string.datos_clase_cliente, clase.getFecha(),
                    clase.getHora(), clase.getCapacidad()));
            // Una clase finalizada solo muestra "Finalizada"; si no, plazas libres o clase completa.
            textoPlazas.setText(getResources().getQuantityString(
                    R.plurals.plazas_disponibles_cliente, disponibles, disponibles));
            textoFinalizada.setText(finalizada ? R.string.clase_finalizada
                    : ValidacionesClase.fechaHoraValidas(clase.getFecha(), clase.getHora())
                    ? R.string.clase_programada : R.string.fecha_hora_clase_no_validas);
            textoPlazas.setVisibility(!finalizada && disponibles > 0 ? View.VISIBLE : View.GONE);
            textoCompleta.setVisibility(!finalizada && disponibles <= 0 ? View.VISIBLE : View.GONE);
            botonVerClase.setOnClickListener(v -> {
                Intent intent = new Intent(requireActivity(), DetalleClaseActivity.class);
                intent.putExtra("idUsuario", idUsuario);
                intent.putExtra("tokenSesion", ((InicioClienteActivity) requireActivity()).getTokenSesion());
                intent.putExtra("idClase", clase.getIdClase());
                startActivity(intent);
            });
            listaClases.addView(fila);
        }

        textoEstadoClases.setText(R.string.no_hay_clases_dia);
        textoEstadoClases.setVisibility(clasesDelDia.isEmpty() ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
