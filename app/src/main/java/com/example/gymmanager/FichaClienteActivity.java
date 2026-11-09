package com.example.gymmanager;

import android.annotation.SuppressLint;
import android.app.DatePickerDialog;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Spinner;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.Lifecycle;

import com.example.gymmanager.seguridad.ControlResultadoTemporal;
import com.example.gymmanager.seguridad.PermisoRestablecimiento;
import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.GestorContrasenas;
import com.example.gymmanager.logica.GestorBonos;
import com.example.gymmanager.logica.ValidacionesBono;
import com.example.gymmanager.logica.ValidacionesClase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.modelo.Bono;
import com.example.gymmanager.modelo.EstadoBono;
import com.example.gymmanager.modelo.TipoBono;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FichaClienteActivity extends ActividadProtegida {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private int idCliente;
    private TextView textoDatosFicha;
    private TextView textoReservasFicha;
    private Button botonRestablecer;
    private String nombreCliente;
    private String emailCliente;
    // Diálogo visible del restablecimiento. Se cierra al salir de la pantalla.
    private AlertDialog dialogoAbierto;
    private final ControlResultadoTemporal controlTemporal = new ControlResultadoTemporal();
    private boolean restableciendo;
    private PermisoRestablecimiento permisoRestablecimiento;
    private TextView textoAvisoTemporal;
    private TextView textoEstadoBono;
    private TextView textoUltimoBono;
    private Button botonGestionarBono;
    private Bono ultimoBono;
    private boolean guardandoBono;
    private AlertDialog dialogoBono;
    private AlertDialog confirmacionBono;
    private DatePickerDialog selectorFechaBono;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_ficha_cliente);

        Button botonVolver = findViewById(R.id.botonVolver);
        botonVolver.setOnClickListener(v -> {
            cancelarRestablecimiento();
            finish();
        });

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        idCliente = getIntent().getIntExtra("idCliente", -1);
        if (idUsuario <= 0 || idCliente <= 0) {
            Toast.makeText(this, R.string.usuario_cliente_no_recibidos, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        textoDatosFicha = findViewById(R.id.textoDatosFicha);
        textoReservasFicha = findViewById(R.id.textoReservasFicha);
        textoAvisoTemporal = findViewById(R.id.textoAvisoTemporal);
        textoEstadoBono = findViewById(R.id.textoEstadoBono);
        textoUltimoBono = findViewById(R.id.textoUltimoBono);
        botonGestionarBono = findViewById(R.id.botonGestionarBono);
        botonGestionarBono.setOnClickListener(v -> mostrarFormularioBono());
        botonRestablecer = findViewById(R.id.botonRestablecerContrasena);
        botonRestablecer.setOnClickListener(v -> confirmarIdentidad());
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
        controlTemporal.reanudar();
        if (idUsuario > 0 && idCliente > 0 && !isFinishing()) {
            cargarFicha();
        }
    }

    private void cargarFicha() {
        textoDatosFicha.setText(R.string.cargando_ficha);
        textoReservasFicha.setText("");
        textoEstadoBono.setText(R.string.bono_cargando);
        botonGestionarBono.setEnabled(false);
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                Usuario administrador = baseDatos.usuarioDao().buscarPorId(idUsuario);
                if (administrador == null || !SesionActual.esValida(administrador, tokenSesion) || !administrador.getEsAdministrador()) {
                    runOnUiThread(this::volverAlLogin);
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
                boolean puedeRestablecer = cliente.estaActiva();
                Bono bonoConsultado = GestorBonos.obtenerUltimo(baseDatos, idCliente);
                EstadoBono estadoBono = GestorBonos.obtenerEstadoActual(baseDatos, idCliente);

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoDatosFicha.setText(datos);
                    textoReservasFicha.setText(resultadoReservas);
                    nombreCliente = cliente.getNombre();
                    emailCliente = cliente.getEmail();
                    ultimoBono = bonoConsultado;
                    int nombreEstado = estadoBono == EstadoBono.ACTIVO ? R.string.bono_activo
                            : estadoBono == EstadoBono.CADUCADO ? R.string.bono_caducado : R.string.bono_sin_bono;
                    textoEstadoBono.setText(getString(R.string.bono_estado_actual, getString(nombreEstado)));
                    textoUltimoBono.setVisibility(bonoConsultado == null ? View.GONE : View.VISIBLE);
                    if (bonoConsultado != null) {
                        textoUltimoBono.setText(getString(R.string.bono_ultimo_datos,
                                nombreTipoBono(bonoConsultado.getTipo()),
                                ValidacionesBono.formatearFecha(LocalDate.parse(bonoConsultado.getFechaInicio())),
                                ValidacionesBono.formatearFecha(LocalDate.parse(bonoConsultado.getFechaFin())),
                                ValidacionesBono.formatearEuros(bonoConsultado.getImportePagadoCentimos())));
                    }
                    botonGestionarBono.setVisibility(cliente.estaActiva() ? View.VISIBLE : View.GONE);
                    botonGestionarBono.setEnabled(!guardandoBono);
                    botonGestionarBono.setText(guardandoBono ? R.string.bono_guardando
                            : bonoConsultado == null ? R.string.bono_asignar : R.string.bono_renovar);
                    // El gestor vuelve a comprobarlo; ocultar el botón no es la protección.
                    botonRestablecer.setVisibility(puedeRestablecer ? View.VISIBLE : View.GONE);
                    // Solo se consulta el estado persistido; no se recupera la temporal.
                    textoAvisoTemporal.setVisibility(puedeRestablecer && cliente.getDebeCambiarContrasena()
                            ? View.VISIBLE : View.GONE);
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar la ficha del cliente", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoDatosFicha.setText(R.string.error_cargar_ficha);
                    textoEstadoBono.setText(R.string.bono_error_cargar);
                    botonGestionarBono.setVisibility(View.GONE);
                });
            }
        });
    }

    private String nombreTipoBono(TipoBono tipo) {
        // El array XML sigue el mismo orden que los cuatro valores de TipoBono.
        return getResources().getStringArray(R.array.tipos_bono)[tipo.ordinal()];
    }

    @SuppressLint("InflateParams")
    private void mostrarFormularioBono() {
        if (guardandoBono || !pantallaVisible() || !botonGestionarBono.isEnabled()
                || (dialogoBono != null && dialogoBono.isShowing())) return;
        View formulario = getLayoutInflater().inflate(R.layout.dialogo_bono, null);
        Spinner selectorTipo = formulario.findViewById(R.id.selectorTipoBono);
        EditText campoFecha = formulario.findViewById(R.id.campoFechaInicioBono);
        EditText campoImporte = formulario.findViewById(R.id.campoImporteBono);
        limpiarErrorAlEditar(campoFecha);
        limpiarErrorAlEditar(campoImporte);
        campoFecha.setText(ValidacionesBono.formatearFecha(LocalDate.now()));
        Bono bonoConfirmado = ultimoBono;
        if (bonoConfirmado != null) {
            selectorTipo.setSelection(bonoConfirmado.getTipo().ordinal());
            formulario.findViewById(R.id.textoAyudaRenovacionBono).setVisibility(View.VISIBLE);
        }
        formulario.findViewById(R.id.botonElegirFechaBono).setOnClickListener(v -> {
            LocalDate fecha = LocalDate.now();
            try { fecha = ValidacionesBono.leerFecha(campoFecha.getText().toString()); }
            catch (RuntimeException ignorado) { /* El selector parte de hoy si el campo no es válido. */ }
            selectorFechaBono = new DatePickerDialog(this, (selector, anio, mes, dia) -> {
                campoFecha.setText(ValidacionesBono.formatearFecha(LocalDate.of(anio, mes + 1, dia)));
                campoFecha.setError(null);
            }, fecha.getYear(), fecha.getMonthValue() - 1, fecha.getDayOfMonth());
            selectorFechaBono.show();
        });
        dialogoBono = new AlertDialog.Builder(this)
                .setTitle(bonoConfirmado == null ? R.string.bono_asignar : R.string.bono_renovar)
                .setView(formulario)
                .setPositiveButton(R.string.continuar, null)
                .setNegativeButton(R.string.cancelar, null)
                .create();
        dialogoBono.show();
        // Un campo incorrecto no cierra el formulario.
        dialogoBono.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (guardandoBono || (confirmacionBono != null && confirmacionBono.isShowing())) return;
            LocalDate fecha;
            long importe;
            try {
                fecha = ValidacionesBono.leerFecha(campoFecha.getText().toString());
                campoFecha.setError(null);
            } catch (RuntimeException error) {
                campoFecha.setError(getString(R.string.bono_fecha_invalida));
                campoFecha.requestFocus();
                return;
            }
            try {
                importe = ValidacionesBono.convertirEurosACentimos(campoImporte.getText().toString());
                campoImporte.setError(null);
            } catch (IllegalArgumentException error) {
                campoImporte.setError(getString(R.string.bono_importe_invalido));
                campoImporte.requestFocus();
                return;
            }
            TipoBono tipo = TipoBono.values()[selectorTipo.getSelectedItemPosition()];
            try {
                // Solo previsualiza con las mismas funciones del gestor; no escribe en Room.
                LocalDate inicioEfectivo = bonoConfirmado == null ? fecha
                        : GestorBonos.calcularInicioRenovacion(bonoConfirmado, fecha);
                Bono previsto = GestorBonos.crearBono(idCliente, tipo, inicioEfectivo, importe);
                String mensaje = getString(R.string.bono_confirmacion, nombreCliente, nombreTipoBono(tipo),
                        ValidacionesBono.formatearFecha(LocalDate.parse(previsto.getFechaInicio())),
                        ValidacionesBono.formatearFecha(LocalDate.parse(previsto.getFechaFin())),
                        ValidacionesBono.formatearEuros(importe));
                long idUltimoConfirmado = bonoConfirmado == null ? 0 : bonoConfirmado.getIdBono();
                confirmacionBono = new AlertDialog.Builder(this)
                        .setTitle(R.string.bono_confirmar)
                        .setMessage(mensaje)
                        .setPositiveButton(R.string.bono_guardar,
                                (d, w) -> guardarBono(tipo, fecha, importe, idUltimoConfirmado))
                        .setNegativeButton(R.string.cancelar, null)
                        .show();
            } catch (RuntimeException error) {
                campoFecha.setError(getString(R.string.bono_datos_cambiados));
            }
        });
    }

    private void limpiarErrorAlEditar(EditText campo) {
        campo.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence texto, int inicio, int cantidad, int despues) { }
            @Override public void onTextChanged(CharSequence texto, int inicio, int antes, int cantidad) { }
            @Override public void afterTextChanged(Editable texto) { campo.setError(null); }
        });
    }

    private void guardarBono(TipoBono tipo, LocalDate fecha, long importe, long idUltimoConfirmado) {
        if (guardandoBono || !pantallaVisible()) return;
        guardandoBono = true;
        botonGestionarBono.setEnabled(false);
        botonGestionarBono.setText(R.string.bono_guardando);
        dialogoBono.dismiss();
        ejecutorDatos.execute(() -> {
            int mensaje = R.string.bono_guardado;
            boolean accesoDenegado = false;
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(getApplicationContext());
                GestorBonos.guardarDesdeFicha(baseDatos, tokenSesion, idUsuario, idCliente,
                        idUltimoConfirmado, tipo, fecha, importe);
            } catch (SecurityException error) {
                accesoDenegado = true;
            } catch (IllegalArgumentException error) {
                mensaje = R.string.bono_datos_cambiados;
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al guardar el bono", error);
                mensaje = R.string.bono_error_guardar;
            }
            final int resultado = mensaje;
            final boolean sinPermiso = accesoDenegado;
            runOnUiThread(() -> {
                guardandoBono = false;
                if (isFinishing() || isDestroyed()) return;
                if (sinPermiso) {
                    volverAlLogin();
                    return;
                }
                if (pantallaVisible()) Toast.makeText(this, resultado, Toast.LENGTH_LONG).show();
                cargarFicha();
            });
        });
    }

    // Paso 1: el administrador confirma que ha comprobado la identidad en persona.
    private void confirmarIdentidad() {
        dialogoAbierto = new AlertDialog.Builder(this)
                .setTitle(R.string.restablecer_contrasena)
                .setMessage(getString(R.string.restablecer_confirmar_identidad, nombreCliente, emailCliente))
                .setPositiveButton(R.string.restablecer_identidad_comprobada, (d, w) -> pedirContrasenaAdministrador())
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    // Paso 2: el administrador escribe su propia contraseña.
    // La vista de un AlertDialog se infla sin padre: el diálogo la coloca al mostrarse.
    @SuppressLint("InflateParams")
    private void pedirContrasenaAdministrador() {
        View vista = getLayoutInflater().inflate(R.layout.dialogo_contrasena_administrador, null);
        EditText campo = vista.findViewById(R.id.campoContrasenaAdministrador);
        dialogoAbierto = new AlertDialog.Builder(this)
                .setTitle(R.string.restablecer_contrasena)
                .setMessage(R.string.restablecer_pedir_contrasena)
                .setView(vista)
                .setPositiveButton(R.string.continuar, (d, w) -> restablecer(campo.getText().toString()))
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    // Paso 3: el gestor comprueba permisos y contraseña, y genera la temporal.
    private void restablecer(String contrasenaAdministrador) {
        if (restableciendo || !pantallaVisible()) {
            return;
        }
        restableciendo = true;
        int operacion = controlTemporal.iniciarOperacion();
        PermisoRestablecimiento permiso = new PermisoRestablecimiento();
        permisoRestablecimiento = permiso;
        botonRestablecer.setEnabled(false);
        botonRestablecer.setText(R.string.restablecer_comprobando);
        ejecutorDatos.execute(() -> {
            GestorContrasenas.Resultado resultado;
            Usuario administrador;
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                resultado = GestorContrasenas.restablecer(
                        baseDatos, tokenSesion, idUsuario, contrasenaAdministrador, idCliente, permiso);
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al restablecer la contraseña", error);
                resultado = null;
            }
            try {
                // Vuelve a leer el estado y la versión tras la operación lenta, también
                // si falló: permite informar del error cuando la sesión sigue siendo válida.
                administrador = GymManagerDatabase.obtenerInstancia(getApplicationContext())
                        .usuarioDao().buscarPorId(idUsuario);
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al comprobar la sesión del restablecimiento", error);
                administrador = null;
            }
            final GestorContrasenas.Resultado respuesta = resultado;
            final Usuario administradorResultado = administrador;
            runOnUiThread(() -> {
                restableciendo = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                botonRestablecer.setEnabled(true);
                botonRestablecer.setText(R.string.restablecer_contrasena);
                if (respuesta != null && respuesta.contrasenaTemporal != null) {
                    // Si se pierde la entrega, este aviso permite repetir el proceso
                    // manualmente. También se reconstruye desde Room al volver a la ficha.
                    textoAvisoTemporal.setVisibility(View.VISIBLE);
                }
                boolean sesionValida = SesionActual.esValida(administradorResultado, tokenSesion)
                        && administradorResultado.getEsAdministrador();
                // Si hubo una pausa, se descarta el resultado: no se conserva para onResume
                // ni se repite el restablecimiento. Tampoco se muestran avisos fuera de la ficha.
                if (!controlTemporal.puedeMostrar(operacion, pantallaVisible() && sesionValida)) {
                    return;
                }
                if (respuesta == null) {
                    Toast.makeText(this, R.string.error_restablecer, Toast.LENGTH_LONG).show();
                } else if (respuesta.mensaje == R.string.acceso_solo_administrador) {
                    volverAlLogin();
                } else if (respuesta.contrasenaTemporal == null) {
                    Toast.makeText(this, respuesta.mensaje, Toast.LENGTH_LONG).show();
                } else {
                    mostrarContrasenaTemporal(respuesta.contrasenaTemporal);
                }
            });
        });
    }

    // Se muestra una sola vez. No se copia, no se registra y se oculta en capturas y recientes.
    private void mostrarContrasenaTemporal(String temporal) {
        dialogoAbierto = new AlertDialog.Builder(this)
                .setTitle(R.string.restablecer_temporal_titulo)
                .setMessage(getString(R.string.restablecer_temporal_mensaje, temporal))
                .setPositiveButton(R.string.entendido, null)
                .setCancelable(false)
                .create();
        dialogoAbierto.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialogoAbierto.show();
    }

    private boolean pantallaVisible() {
        return !isFinishing() && !isDestroyed()
                && getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)
                && findViewById(android.R.id.content).isShown();
    }

    @Override
    protected void onPause() {
        if (selectorFechaBono != null) selectorFechaBono.dismiss();
        if (confirmacionBono != null) confirmacionBono.dismiss();
        if (dialogoBono != null) dialogoBono.dismiss();
        cancelarRestablecimiento();
        // Invalida también un resultado que todavía esté calculándose o esperando en la cola.
        controlTemporal.pausar();
        // Al salir de la pantalla la temporal deja de verse. Nunca se recupera automáticamente.
        if (dialogoAbierto != null) {
            dialogoAbierto.dismiss();
            dialogoAbierto = null;
        }
        super.onPause();
    }

    private void cancelarRestablecimiento() {
        if (permisoRestablecimiento != null) {
            permisoRestablecimiento.cancelar();
        }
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
