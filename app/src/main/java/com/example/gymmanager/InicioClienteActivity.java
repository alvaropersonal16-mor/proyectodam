package com.example.gymmanager;

import android.os.Bundle;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;

// Pantalla principal del cliente: muestra una sección (fragment) y la barra inferior.
// La barra pertenece a esta Activity, por eso no desaparece al cambiar de pestaña.
public class InicioClienteActivity extends AppCompatActivity {

    private int idUsuario;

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
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            // Abajo no se añade margen: la barra de pestañas ya respeta la barra del sistema.
            view.setPadding(systemBars.left, systemBars.top, systemBars.right, 0);
            return insets;
        });

        BottomNavigationView barra = findViewById(R.id.barraNavegacionCliente);
        barra.setOnItemSelectedListener(item -> {
            mostrarSeccion(item.getItemId());
            return true;
        });
        // Al girar la pantalla Android restaura solo la sección y la pestaña elegidas.
        if (savedInstanceState == null) {
            barra.setSelectedItemId(R.id.pestanaClases);
        }
    }

    private void mostrarSeccion(int idPestana) {
        Fragment seccion;
        if (idPestana == R.id.pestanaMiQr) {
            seccion = new MiQrFragment();
        } else if (idPestana == R.id.pestanaMisClases) {
            seccion = new MisClasesFragment();
        } else if (idPestana == R.id.pestanaPerfil) {
            seccion = new PerfilFragment();
        } else {
            seccion = new ClasesFragment();
        }
        getSupportFragmentManager().beginTransaction()
                .replace(R.id.contenedorSeccion, seccion)
                .commit();
    }

    public int getIdUsuario() {
        return idUsuario;
    }
}
