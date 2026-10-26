package com.example.gymmanager;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.graphics.Insets;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Lifecycle;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.recordatorios.RecordatoriosClase;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Pantalla principal del cliente: muestra una sección (fragment) y la barra inferior.
// La barra pertenece a esta Activity, por eso no desaparece al cambiar de pestaña.
public class InicioClienteActivity extends ActividadProtegida {

    @Override
    protected boolean requiereAdministrador() { return false; }

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private int idPestanaActual = R.id.pestanaInicio;
    private int idOrigenMisClases = R.id.pestanaInicio;
    private boolean clienteValidado;
    private BottomNavigationView barra;
    private OnBackPressedCallback volverMisClases;
    private final ActivityResultLauncher<String> permisoNotificaciones = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), concedido -> {
                if (!concedido) {
                    Toast.makeText(this, R.string.recordatorios_sin_permiso,
                            Toast.LENGTH_LONG).show();
                }
                RecordatoriosClase.actualizar(this);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        EdgeToEdge.enable(this);
        WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                .setAppearanceLightStatusBars(false);
        setContentView(R.layout.activity_inicio_cliente);

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        if (idUsuario <= 0) {
            Toast.makeText(this, R.string.usuario_login_no_recibido, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            // Abajo no se añade margen: la barra de pestañas ya respeta la barra del sistema.
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });

        barra = findViewById(R.id.barraNavegacionCliente);
        barra.setOnItemSelectedListener(item -> {
            if (!clienteValidado) {
                return false;
            }
            mostrarSeccion(item.getItemId());
            return true;
        });
        if (savedInstanceState != null) {
            idPestanaActual = savedInstanceState.getInt("pestanaActual", R.id.pestanaInicio);
            idOrigenMisClases = savedInstanceState.getInt("origenMisClases", R.id.pestanaInicio);
        }
        volverMisClases = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                volverDeMisClases();
            }
        };
        getOnBackPressedDispatcher().addCallback(this, volverMisClases);
        // La primera sección se muestra después de comprobar el usuario en Room.
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (idUsuario <= 0 || isFinishing()) {
            return;
        }
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()
                            || !getLifecycle().getCurrentState().isAtLeast(Lifecycle.State.RESUMED)) {
                        return;
                    }
                    if (usuario == null || !SesionActual.esValida(usuario, tokenSesion) || usuario.getEsAdministrador()) {
                        RecordatoriosClase.actualizar(this);
                        Toast.makeText(this, R.string.acceso_solo_clientes,
                                Toast.LENGTH_SHORT).show();
                        volverAlLogin();
                        return;
                    }
                    clienteValidado = true;
                    mostrarSeccion(idPestanaActual);
                    RecordatoriosClase.actualizar(this);
                    solicitarPermisoNotificaciones();
                });
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al comprobar el acceso del cliente", error);
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        Toast.makeText(this, R.string.error_inicio_sesion,
                                Toast.LENGTH_SHORT).show();
                        finish();
                    }
                });
            }
        });
    }

    @Override
    protected void onPause() {
        clienteValidado = false;
        super.onPause();
    }

    private void solicitarPermisoNotificaciones() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
                && RecordatoriosClase.debePedirPermiso(this)) {
            RecordatoriosClase.registrarSolicitudPermiso(this);
            permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void mostrarSeccion(int idPestana) {
        // Mis clases es una sección auxiliar: la barra conserva Inicio o Perfil como origen.
        int idMenu = idPestana == R.id.seccionMisClases ? idOrigenMisClases : idPestana;
        barra.getMenu().findItem(idMenu).setChecked(true);
        volverMisClases.setEnabled(idPestana == R.id.seccionMisClases);
        FragmentManager gestor = getSupportFragmentManager();
        // Una etiqueta permite recuperar cada sección, también después de un giro.
        String etiqueta = String.valueOf(idPestana);
        Fragment seccion = gestor.findFragmentByTag(etiqueta);
        Fragment actual = gestor.findFragmentByTag(String.valueOf(idPestanaActual));
        if (seccion != null && seccion == actual) {
            return;
        }

        FragmentTransaction cambio = gestor.beginTransaction();
        if (actual != null) {
            cambio.hide(actual).setMaxLifecycle(actual, Lifecycle.State.STARTED);
        }
        if (seccion == null) {
            if (idPestana == R.id.pestanaMiQr) {
                seccion = new MiQrFragment();
            } else if (idPestana == R.id.seccionMisClases) {
                seccion = new MisClasesFragment();
            } else if (idPestana == R.id.pestanaPerfil) {
                seccion = new PerfilFragment();
            } else if (idPestana == R.id.pestanaInicio) {
                seccion = new InicioFragment();
            } else {
                seccion = new ClasesFragment();
            }
            cambio.add(R.id.contenedorSeccion, seccion, etiqueta);
        } else {
            cambio.show(seccion);
        }
        // Solo la visible llega a onResume y refresca sus datos. Las demás conservan su vista.
        cambio.setMaxLifecycle(seccion, Lifecycle.State.RESUMED).commitNow();
        idPestanaActual = idPestana;
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        estado.putInt("pestanaActual", idPestanaActual);
        estado.putInt("origenMisClases", idOrigenMisClases);
        super.onSaveInstanceState(estado);
    }

    public int getIdUsuario() {
        return idUsuario;
    }

    public void seleccionarPestana(int idPestana) {
        if (clienteValidado) {
            barra.setSelectedItemId(idPestana);
        }
    }

    public void abrirMisClases() {
        if (clienteValidado && idPestanaActual != R.id.seccionMisClases) {
            idOrigenMisClases = idPestanaActual;
            mostrarSeccion(R.id.seccionMisClases);
        }
    }

    public void volverDeMisClases() {
        seleccionarPestana(idOrigenMisClases);
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
