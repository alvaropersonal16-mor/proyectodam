package com.example.gymmanager;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

public class InicioAdminActivity extends AppCompatActivity {

    private int idUsuario;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_inicio_admin);

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        if (idUsuario <= 0) {
            Toast.makeText(this, R.string.usuario_login_no_recibido, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        Button botonGestionarClases = findViewById(R.id.botonGestionarClases);
        Button botonClientes = findViewById(R.id.botonClientes);

        botonGestionarClases.setOnClickListener(v -> {
            Intent intent = new Intent(InicioAdminActivity.this, GestionClasesActivity.class);
            intent.putExtra("idUsuario", idUsuario);
            startActivity(intent);
        });
        botonClientes.setOnClickListener(v -> {
            Intent intent = new Intent(InicioAdminActivity.this, GestionClientesActivity.class);
            intent.putExtra("idUsuario", idUsuario);
            startActivity(intent);
        });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets barrasSistema = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(barrasSistema.left, barrasSistema.top,
                    barrasSistema.right, barrasSistema.bottom);
            return insets;
        });
    }
}
