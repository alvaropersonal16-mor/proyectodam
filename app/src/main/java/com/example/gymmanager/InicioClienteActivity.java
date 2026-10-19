package com.example.gymmanager;

import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;
import androidx.lifecycle.Lifecycle;

import com.google.android.material.bottomnavigation.BottomNavigationView;

// Pantalla principal del cliente: muestra una sección (fragment) y la barra inferior.
// La barra pertenece a esta Activity, por eso no desaparece al cambiar de pestaña.
public class InicioClienteActivity extends AppCompatActivity {

    private int idUsuario;
    private int idPestanaActual = R.id.pestanaClases;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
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

        BottomNavigationView barra = findViewById(R.id.barraNavegacionCliente);
        barra.setOnItemSelectedListener(item -> {
            mostrarSeccion(item.getItemId());
            return true;
        });
        if (savedInstanceState != null) {
            idPestanaActual = savedInstanceState.getInt("pestanaActual", R.id.pestanaClases);
        }
        barra.setSelectedItemId(idPestanaActual);
    }

    private void mostrarSeccion(int idPestana) {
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
            } else if (idPestana == R.id.pestanaMisClases) {
                seccion = new MisClasesFragment();
            } else if (idPestana == R.id.pestanaPerfil) {
                seccion = new PerfilFragment();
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
        super.onSaveInstanceState(estado);
    }

    public int getIdUsuario() {
        return idUsuario;
    }
}
