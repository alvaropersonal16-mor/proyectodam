package com.example.gymmanager;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.widget.TextView;
import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageAnalysis;
import androidx.camera.core.ImageProxy;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.camera.view.PreviewView;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.ControlLecturasQr;
import com.example.gymmanager.logica.GestorAccesos;
import com.example.gymmanager.modelo.Acceso;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;
import com.google.common.util.concurrent.ListenableFuture;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;
import java.text.DateFormat;
import java.util.Date;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Solo administración. Las imágenes se analizan en memoria, sin guardarlas.
public class TornoActivity extends ActividadProtegida {
    private final ExecutorService camara = Executors.newSingleThreadExecutor();
    private final ExecutorService datos = Executors.newSingleThreadExecutor();
    private final Handler relojVisual = new Handler(Looper.getMainLooper());
    private final ControlLecturasQr lecturas = new ControlLecturasQr();
    private BarcodeScanner lector;
    private ProcessCameraProvider proveedor;
    private ImageAnalysis analisis;
    private PreviewView vistaCamara;
    private TextView estado;
    private TextView detalle;
    private int administrador;
    private int revision;
    private boolean visible;
    private boolean registrando;
    private boolean permisoSolicitado;

    private final ActivityResultLauncher<String> permisoCamara = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), concedido -> {
                if (!visible) return;
                if (concedido) comprobarAdministrador();
                else mostrarCerrado(R.string.torno_permiso);
            });

    @Override protected void onCreate(Bundle guardado) {
        super.onCreate(guardado);
        if (isFinishing()) return;
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_torno);
        administrador = getIntent().getIntExtra("idUsuario", -1);
        vistaCamara = findViewById(R.id.vistaCamaraTorno);
        // Compatible también con cámaras emuladas y vistas superpuestas.
        vistaCamara.setImplementationMode(PreviewView.ImplementationMode.COMPATIBLE);
        estado = findViewById(R.id.textoEstadoTorno);
        detalle = findViewById(R.id.textoDetalleTorno);
        findViewById(R.id.botonVolverTorno).setOnClickListener(v -> finish());
        lector = BarcodeScanning.getClient(new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAllPotentialBarcodes().build());
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets barras = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            int margen = (int) (16 * getResources().getDisplayMetrics().density);
            v.setPadding(barras.left + margen, barras.top + margen,
                    barras.right + margen, barras.bottom + margen);
            return insets;
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (isFinishing() || estado == null) return;
        visible = true;
        revision++;
        lecturas.bloquear();
        mostrarCerrado(R.string.torno_retirar);
        comprobarAdministrador();
    }

    private void comprobarAdministrador() {
        final int turno = revision;
        datos.execute(() -> {
            boolean valido;
            try {
                Usuario admin = GymManagerDatabase.obtenerInstancia(getApplicationContext())
                        .usuarioDao().buscarPorId(administrador);
                valido = SesionActual.esValida(admin, tokenSesion) && admin.getEsAdministrador();
            } catch (RuntimeException error) { valido = false; }
            final boolean autorizado = valido;
            runOnUiThread(() -> {
                if (!vigente(turno)) return;
                if (!autorizado) { volverAlLogin(); return; }
                if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
                        != PackageManager.PERMISSION_GRANTED) {
                    if (!permisoSolicitado) {
                        permisoSolicitado = true;
                        permisoCamara.launch(Manifest.permission.CAMERA);
                    } else mostrarCerrado(R.string.torno_permiso);
                } else iniciarCamara(turno);
            });
        });
    }

    private void iniciarCamara(int turno) {
        if (analisis != null) return;
        ListenableFuture<ProcessCameraProvider> pendiente = ProcessCameraProvider.getInstance(this);
        pendiente.addListener(() -> {
            if (!vigente(turno)) return;
            try {
                proveedor = pendiente.get();
                Preview previsualizacion = new Preview.Builder().build();
                previsualizacion.setSurfaceProvider(vistaCamara.getSurfaceProvider());
                analisis = new ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build();
                analisis.setAnalyzer(camara, imagen -> analizar(imagen, turno));
                CameraSelector selector = proveedor.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)
                        ? CameraSelector.DEFAULT_BACK_CAMERA : CameraSelector.DEFAULT_FRONT_CAMERA;
                proveedor.bindToLifecycle(this, selector, previsualizacion, analisis);
            } catch (Exception error) {
                detenerCamara();
                lecturas.bloquear();
                mostrarCerrado(R.string.torno_sin_camara);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    @SuppressLint("UnsafeOptInUsageError")
    private void analizar(ImageProxy imagen, int turno) {
        if (imagen.getImage() == null) { imagen.close(); return; }
        try {
            InputImage entrada = InputImage.fromMediaImage(imagen.getImage(),
                    imagen.getImageInfo().getRotationDegrees());
            lector.process(entrada)
                    .addOnSuccessListener(ContextCompat.getMainExecutor(this), codigos -> {
                        if (vigente(turno)) recibirImagen(codigos, turno);
                    })
                    .addOnFailureListener(ContextCompat.getMainExecutor(this), error -> {
                        if (vigente(turno)) {
                            lecturas.bloquear();
                            mostrarCerrado(R.string.torno_error_lectura);
                        }
                    })
                    .addOnCompleteListener(tarea -> imagen.close());
        } catch (RuntimeException error) {
            imagen.close();
            runOnUiThread(() -> {
                if (vigente(turno)) {
                    lecturas.bloquear();
                    mostrarCerrado(R.string.torno_error_lectura);
                }
            });
        }
    }

    private void recibirImagen(List<Barcode> codigos, int turno) {
        // No se rearma mientras Room está resolviendo un movimiento.
        if (registrando) return;
        String codigo = codigos.size() == 1 ? codigos.get(0).getRawValue() : null;
        boolean preparadoAntes = lecturas.estaPreparado();
        if (lecturas.aceptar(!codigos.isEmpty(), codigo, SystemClock.elapsedRealtime())) {
            registrar(codigo, turno);
        } else if (!preparadoAntes && lecturas.estaPreparado()) {
            mostrarCerrado(R.string.torno_preparado);
        }
    }

    private void registrar(String codigo, int turno) {
        registrando = true;
        relojVisual.removeCallbacksAndMessages(null);
        mostrarCerrado(R.string.torno_comprobando);
        String idLectura = UUID.randomUUID().toString();
        datos.execute(() -> {
            GestorAccesos.Resultado resultado;
            try {
                resultado = GestorAccesos.registrar(GymManagerDatabase.obtenerInstancia(
                        getApplicationContext()), administrador, tokenSesion, codigo, idLectura);
            } catch (RuntimeException error) { resultado = null; }
            final GestorAccesos.Resultado respuesta = resultado;
            runOnUiThread(() -> {
                registrando = false;
                if (!vigente(turno)) return;
                if (respuesta == null) {
                    mostrarCerrado(R.string.torno_error_datos);
                    return;
                }
                if (!respuesta.sesionValida) { volverAlLogin(); return; }
                if (!respuesta.permitido) {
                    estado.setText(R.string.torno_denegado);
                    estado.setBackgroundColor(Color.rgb(153, 27, 27));
                    detalle.setText(getString(R.string.torno_detalle_con_retirada,
                            respuesta.motivo, getString(R.string.torno_retirar)));
                    return;
                }
                estado.setText(R.string.torno_permitido);
                estado.setBackgroundColor(Color.rgb(22, 101, 52));
                String tipo = getString(Acceso.ENTRADA.equals(respuesta.movimiento.tipo)
                        ? R.string.torno_entrada : R.string.torno_salida);
                String fecha = DateFormat.getDateTimeInstance().format(new Date(respuesta.movimiento.fechaHoraMillis));
                detalle.setText(getString(R.string.torno_detalle_con_retirada,
                        getString(R.string.torno_movimiento, tipo, fecha), getString(R.string.torno_retirar)));
                // Cierra visualmente aunque el QR siga delante; no vuelve a leerlo por tiempo.
                relojVisual.postDelayed(() -> {
                    if (vigente(turno)) {
                        estado.setText(R.string.torno_cerrado);
                        estado.setBackgroundColor(Color.DKGRAY);
                    }
                }, 1500);
            });
        });
    }

    private boolean vigente(int turno) {
        return visible && revision == turno && !isFinishing() && !isDestroyed()
                && SesionActual.coincide(administrador, tokenSesion);
    }

    private void mostrarCerrado(int mensaje) {
        estado.setText(R.string.torno_cerrado);
        estado.setBackgroundColor(Color.DKGRAY);
        detalle.setText(mensaje);
    }

    private void detenerCamara() {
        if (analisis != null) { analisis.clearAnalyzer(); analisis = null; }
        if (proveedor != null) proveedor.unbindAll();
    }

    @Override protected void onPause() {
        visible = false;
        revision++;
        lecturas.bloquear();
        relojVisual.removeCallbacksAndMessages(null);
        detenerCamara();
        if (estado != null) mostrarCerrado(R.string.torno_retirar);
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (lector != null) lector.close();
        camara.shutdown();
        datos.shutdown();
        super.onDestroy();
    }
}
