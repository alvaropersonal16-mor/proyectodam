package com.example.gymmanager;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GestionClientesActivity extends ActividadProtegida {

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private int idUsuario;
    private EditText campoBuscarCliente;
    private TextView textoEstadoClientes;
    private LinearLayout listaClientes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (isFinishing()) return;
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_gestion_clientes);

        Button botonVolver = findViewById(R.id.botonVolver);
        botonVolver.setOnClickListener(v -> finish());

        idUsuario = getIntent().getIntExtra("idUsuario", -1);
        if (idUsuario <= 0) {
            Toast.makeText(this, R.string.usuario_login_no_recibido, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        campoBuscarCliente = findViewById(R.id.campoBuscarCliente);
        textoEstadoClientes = findViewById(R.id.textoEstadoClientes);
        listaClientes = findViewById(R.id.listaClientes);
        Button botonBuscarCliente = findViewById(R.id.botonBuscarCliente);
        botonBuscarCliente.setOnClickListener(v -> cargarClientes());
        // La tecla de buscar del teclado hace lo mismo que el botón BUSCAR.
        campoBuscarCliente.setOnEditorActionListener((vista, accion, evento) -> {
            cargarClientes();
            return true;
        });

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets barrasSistema = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.ime());
            v.setPadding(barrasSistema.left, barrasSistema.top,
                    barrasSistema.right, barrasSistema.bottom);
            return insets;
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (idUsuario > 0 && !isFinishing()) {
            // Refresca la lista al volver desde la ficha, conservando la búsqueda escrita.
            cargarClientes();
        }
    }

    private void cargarClientes() {
        String texto = campoBuscarCliente.getText().toString().trim();
        listaClientes.removeAllViews();
        textoEstadoClientes.setVisibility(View.VISIBLE);
        textoEstadoClientes.setText(R.string.cargando_clientes);

        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        getApplicationContext());
                Usuario administrador = baseDatos.usuarioDao().buscarPorId(idUsuario);
                if (administrador == null || !SesionActual.esValida(administrador, tokenSesion) || !administrador.getEsAdministrador()) {
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        Toast.makeText(this, R.string.acceso_solo_administrador,
                                Toast.LENGTH_SHORT).show();
                        volverAlLogin();
                    });
                    return;
                }

                List<Usuario> clientes;
                if (texto.isEmpty()) {
                    clientes = baseDatos.usuarioDao().obtenerClientes();
                } else {
                    clientes = baseDatos.usuarioDao().buscarClientes(texto);
                }
                runOnUiThread(() -> mostrarClientes(clientes, texto));
            } catch (RuntimeException error) {
                Log.e("GymManager", "Error al cargar los clientes", error);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    textoEstadoClientes.setText(R.string.error_cargar_clientes);
                });
            }
        });
    }

    private void mostrarClientes(List<Usuario> clientes, String textoBuscado) {
        if (isFinishing() || isDestroyed()) {
            return;
        }
        listaClientes.removeAllViews();
        for (Usuario cliente : clientes) {
            View fila = getLayoutInflater().inflate(R.layout.item_cliente, listaClientes, false);
            TextView textoNombre = fila.findViewById(R.id.textoNombreCliente);
            TextView textoCliente = fila.findViewById(R.id.textoDatosCliente);
            Button botonVerFicha = fila.findViewById(R.id.botonVerFicha);

            String datos = getString(R.string.email_cliente, cliente.getEmail());
            String telefono = cliente.getTelefono();
            if (telefono != null && !telefono.trim().isEmpty()) {
                datos += "\n" + getString(R.string.telefono_inscrito, telefono);
            }
            textoNombre.setText(cliente.getNombre());
            textoCliente.setText(datos);
            botonVerFicha.setOnClickListener(v -> {
                Intent intent = new Intent(GestionClientesActivity.this, FichaClienteActivity.class);
                intent.putExtra("idUsuario", idUsuario);
            intent.putExtra("tokenSesion", tokenSesion);
                intent.putExtra("idCliente", cliente.getIdUsuario());
                startActivity(intent);
            });
            listaClientes.addView(fila);
        }

        if (clientes.isEmpty()) {
            textoEstadoClientes.setVisibility(View.VISIBLE);
            textoEstadoClientes.setText(textoBuscado.isEmpty()
                    ? R.string.no_hay_clientes : R.string.no_hay_clientes_busqueda);
        } else {
            textoEstadoClientes.setVisibility(View.GONE);
        }
    }

    @Override
    protected void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
