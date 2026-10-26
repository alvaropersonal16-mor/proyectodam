package com.example.gymmanager;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentActivity;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.CodigoQr;
import com.example.gymmanager.modelo.Usuario;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Sección "Mi QR": dibuja el QR personal del cliente a partir del código guardado en Room.
// El código se genera una sola vez al crear el usuario; aquí solo se lee y se dibuja.
public class MiQrFragment extends Fragment {

    private static final int TAMANO_QR_PIXELES = 720;

    private final ExecutorService ejecutorDatos = Executors.newSingleThreadExecutor();
    private ImageView imagenQr;
    private TextView textoExplicacion;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup contenedor,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_mi_qr, contenedor, false);
    }

    @Override
    public void onViewCreated(@NonNull View vista, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(vista, savedInstanceState);
        imagenQr = vista.findViewById(R.id.imagenQr);
        textoExplicacion = vista.findViewById(R.id.textoExplicacionQr);
    }

    @Override
    public void onResume() {
        super.onResume();
        cargarQr();
    }

    private void cargarQr() {
        FragmentActivity actividad = requireActivity();
        int idUsuario = ((InicioClienteActivity) actividad).getIdUsuario();
        ejecutorDatos.execute(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(
                        actividad.getApplicationContext());
                Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
                // El QR solo se muestra a clientes; el administrador tiene código pero no se enseña.
                if (usuario == null || !SesionActual.esValida(usuario, ((InicioClienteActivity) actividad).getTokenSesion()) || usuario.getEsAdministrador()) {
                    actividad.runOnUiThread(() -> ((ActividadProtegida) actividad).volverAlLogin());
                    return;
                }
                if (!CodigoQr.esCodigoValido(usuario.getCodigoQr())) {
                    actividad.runOnUiThread(() -> mostrarError());
                    return;
                }
                Bitmap qr = dibujarQr(CodigoQr.crearMatriz(usuario.getCodigoQr()));
                actividad.runOnUiThread(() -> {
                    if (!isAdded()) {
                        return;
                    }
                    imagenQr.setImageBitmap(qr);
                    imagenQr.setContentDescription(getString(R.string.mi_qr_descripcion));
                    textoExplicacion.setText(R.string.mi_qr_explicacion);
                });
            } catch (RuntimeException | WriterException error) {
                Log.e("GymManager", "Error al mostrar el QR personal", error);
                actividad.runOnUiThread(() -> mostrarError());
            }
        });
    }

    private void mostrarError() {
        if (!isAdded()) {
            return;
        }
        imagenQr.setImageDrawable(null);
        textoExplicacion.setText(R.string.error_cargar_qr);
    }

    private Bitmap dibujarQr(BitMatrix matriz) {
        int[] pixeles = CodigoQr.crearPixeles(matriz, TAMANO_QR_PIXELES);
        return Bitmap.createBitmap(pixeles, TAMANO_QR_PIXELES, TAMANO_QR_PIXELES,
                Bitmap.Config.ARGB_8888);
    }

    @Override
    public void onDestroy() {
        ejecutorDatos.shutdown();
        super.onDestroy();
    }
}
