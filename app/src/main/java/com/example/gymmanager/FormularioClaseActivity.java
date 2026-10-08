package com.example.gymmanager;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Usuario;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FormularioClaseActivity extends AppCompatActivity {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private int idClase;
    private EditText campoNombre;
    private EditText campoFecha;
    private EditText campoHora;
    private EditText campoCapacidad;
    private Button botonGuardar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_formulario_clase);

        Button botonVolver = findViewById(R.id.botonVolver);
        botonVolver.setOnClickListener(v -> finish());
        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        idClase = getIntent().getIntExtra("idClase", 0);
        if (idUsuario <= 0 || (getIntent().hasExtra("idClase") && idClase <= 0)) {
            Toast.makeText(this, R.string.usuario_clase_no_recibidos, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        TextView tituloFormulario = findViewById(R.id.tituloFormularioClase);
        tituloFormulario.setText(idClase > 0 ? R.string.editar_clase : R.string.crear_clase);
        campoNombre = findViewById(R.id.campoNombreClase);
        campoFecha = findViewById(R.id.campoFechaClase);
        campoHora = findViewById(R.id.campoHoraClase);
        campoCapacidad = findViewById(R.id.campoCapacidadClase);
        botonGuardar = findViewById(R.id.botonGuardarClase);
        botonGuardar.setEnabled(false);
        campoFecha.setOnClickListener(v -> seleccionarFecha());
        campoHora.setOnClickListener(v -> seleccionarHora());
        botonGuardar.setOnClickListener(v -> guardarClase());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(barras.left, barras.top, barras.right, barras.bottom);
            return insets;
        });
        // Android restaura los campos al recrear la pantalla; no se sobrescriben.
        cargarFormulario(savedInstanceState == null);
    }

    private void cargarFormulario(boolean rellenarCampos) {
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                if (usuario == null || !usuario.getEsAdministrador()) {
                    mostrarErrorYCerrar(R.string.acceso_solo_administrador);
                    return;
                }
                Clase clase = idClase > 0 ? baseDatos.claseDao().buscarPorId(idClase) : null;
                if (idClase > 0 && clase == null) {
                    mostrarErrorYCerrar(R.string.clase_no_disponible);
                    return;
                }
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (clase != null && rellenarCampos) {
                        campoNombre.setText(clase.getNombre());
                        campoFecha.setText(clase.getFecha());
                        campoHora.setText(clase.getHora());
                        campoCapacidad.setText(String.valueOf(clase.getCapacidad()));
                    }
                    botonGuardar.setEnabled(true);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar el formulario de clase", error);
                mostrarErrorYCerrar(R.string.error_cargar_formulario_clase);
            }
        });
    }

    private void seleccionarFecha() {
        Calendar fecha = Calendar.getInstance();
        String actual = campoFecha.getText().toString();
        if (fechaValida(actual)) {
            String[] partes = actual.split("/");
            fecha.set(Integer.parseInt(partes[2]), Integer.parseInt(partes[1]) - 1,
                    Integer.parseInt(partes[0]));
        }
        new DatePickerDialog(this, (vista, anio, mes, dia) -> {
            campoFecha.setText(String.format(Locale.ROOT, "%02d/%02d/%04d", dia, mes + 1, anio));
            campoFecha.setError(null);
        }, fecha.get(Calendar.YEAR), fecha.get(Calendar.MONTH), fecha.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void seleccionarHora() {
        Calendar ahora = Calendar.getInstance();
        int hora = ahora.get(Calendar.HOUR_OF_DAY);
        int minuto = ahora.get(Calendar.MINUTE);
        String actual = campoHora.getText().toString();
        if (horaValida(actual)) {
            String[] partes = actual.split(":");
            hora = Integer.parseInt(partes[0]);
            minuto = Integer.parseInt(partes[1]);
        }
        new TimePickerDialog(this, (vista, horaElegida, minutoElegido) -> {
            campoHora.setText(String.format(Locale.ROOT, "%02d:%02d", horaElegida, minutoElegido));
            campoHora.setError(null);
        }, hora, minuto, true).show();
    }

    private boolean fechaValida(String fecha) {
        if (!fecha.matches("[0-9]{2}/[0-9]{2}/[0-9]{4}")) {
            return false;
        }
        SimpleDateFormat formato = new SimpleDateFormat("dd/MM/yyyy", Locale.ROOT);
        formato.setLenient(false); // Rechaza fechas como 31/02/2026.
        try {
            formato.parse(fecha);
            return true;
        } catch (ParseException error) {
            return false;
        }
    }

    private boolean horaValida(String hora) {
        return hora.matches("([01][0-9]|2[0-3]):[0-5][0-9]");
    }

    private void guardarClase() {
        String nombre = campoNombre.getText().toString().trim();
        String fecha = campoFecha.getText().toString();
        String hora = campoHora.getText().toString();
        if (nombre.isEmpty()) {
            campoNombre.setError(getString(R.string.nombre_clase_obligatorio));
            campoNombre.requestFocus();
            return;
        }
        if (!fechaValida(fecha)) {
            campoFecha.setError(getString(R.string.fecha_clase_invalida));
            Toast.makeText(this, R.string.fecha_clase_invalida, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!horaValida(hora)) {
            campoHora.setError(getString(R.string.hora_clase_invalida));
            Toast.makeText(this, R.string.hora_clase_invalida, Toast.LENGTH_SHORT).show();
            return;
        }
        int capacidad;
        try {
            capacidad = Integer.parseInt(campoCapacidad.getText().toString().trim());
        } catch (NumberFormatException error) {
            campoCapacidad.setError(getString(R.string.capacidad_clase_invalida));
            campoCapacidad.requestFocus();
            return;
        }
        if (capacidad <= 0) {
            campoCapacidad.setError(getString(R.string.capacidad_clase_invalida));
            campoCapacidad.requestFocus();
            return;
        }

        botonGuardar.setEnabled(false);
        botonGuardar.setText(R.string.guardando_clase);
        ejecutorDatos.execute(() -> {
            int mensaje;
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                mensaje = guardarEnRoom(baseDatos, nombre, fecha, hora, capacidad);
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al guardar la clase", error);
                mensaje = R.string.error_guardar_clase;
            }
            final int mensajeResultado = mensaje;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Toast.makeText(this, mensajeResultado, Toast.LENGTH_LONG).show();
                if (mensajeResultado == R.string.clase_creada
                        || mensajeResultado == R.string.clase_actualizada
                        || mensajeResultado == R.string.acceso_solo_administrador
                        || mensajeResultado == R.string.clase_no_disponible) {
                    finish();
                    return;
                }
                botonGuardar.setText(R.string.guardar_clase);
                botonGuardar.setEnabled(true);
            });
        });
    }

    private int guardarEnRoom(GymManagerDatabase baseDatos, String nombre, String fecha,
                              String hora, int capacidad) {
        return baseDatos.runInTransaction(() -> {
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
            if (usuario == null || !usuario.getEsAdministrador()) {
                return R.string.acceso_solo_administrador;
            }
            Clase clase;
            if (idClase > 0) {
                clase = baseDatos.claseDao().buscarPorId(idClase);
                if (clase == null) {
                    return R.string.clase_no_disponible;
                }
                if (capacidad < baseDatos.reservaDao().contarPorClase(idClase)) {
                    return R.string.capacidad_inferior_inscritos;
                }
            } else {
                clase = new Clase();
            }
            clase.setNombre(nombre);
            clase.setFecha(fecha);
            clase.setHora(hora);
            clase.setCapacidad(capacidad);
            if (idClase > 0) {
                // Conserva el ID y las reservas; no sustituye ni elimina el registro.
                baseDatos.claseDao().actualizar(clase);
                return R.string.clase_actualizada;
            }
            baseDatos.claseDao().insertar(clase);
            return R.string.clase_creada;
        });
    }

    private void mostrarErrorYCerrar(int mensaje) {
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            Toast.makeText(this, mensaje, Toast.LENGTH_LONG).show();
            finish();
        });
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
