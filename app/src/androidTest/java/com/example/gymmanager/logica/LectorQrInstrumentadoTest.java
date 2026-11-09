package com.example.gymmanager.logica;

import android.graphics.Bitmap;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import androidx.room.Room;
import com.example.gymmanager.SesionPrueba;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Acceso;
import com.example.gymmanager.modelo.TipoBono;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.vision.barcode.BarcodeScanner;
import com.google.mlkit.vision.barcode.BarcodeScannerOptions;
import com.google.mlkit.vision.barcode.BarcodeScanning;
import com.google.mlkit.vision.barcode.common.Barcode;
import com.google.mlkit.vision.common.InputImage;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.time.LocalDate;
import java.util.UUID;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class LectorQrInstrumentadoTest {
    @Test public void modeloIncluidoLeeQrExistenteYNoRepiteSinRetirada() throws Exception {
        String codigo = CodigoQr.generarCodigo();
        int tamano = 720;
        Bitmap imagen = Bitmap.createBitmap(CodigoQr.crearPixeles(CodigoQr.crearMatriz(codigo), tamano),
                tamano, tamano, Bitmap.Config.ARGB_8888);
        Bitmap vacia = Bitmap.createBitmap(tamano, tamano, Bitmap.Config.ARGB_8888);
        vacia.eraseColor(android.graphics.Color.WHITE);
        BarcodeScanner lector = BarcodeScanning.getClient(new BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE).enableAllPotentialBarcodes().build());
        GymManagerDatabase bd = Room.inMemoryDatabaseBuilder(
                InstrumentationRegistry.getInstrumentation().getTargetContext(), GymManagerDatabase.class).build();
        try {
            Usuario admin = new Usuario();
            SesionPrueba.preparar(admin);
            admin.setEmail("admin@lector.test");
            admin.setEsAdministrador(true);
            int idAdmin = (int) bd.usuarioDao().insertar(admin);
            Usuario cliente = new Usuario();
            cliente.setEmail("cliente@lector.test");
            cliente.setCodigoQr(codigo);
            int idCliente = (int) bd.usuarioDao().insertar(cliente);
            bd.bonoDao().insertar(GestorBonos.crearBono(idCliente, TipoBono.MENSUAL, LocalDate.now(), 0));
            String token = SesionPrueba.token(bd, idAdmin);
            List<Barcode> blanco = Tasks.await(lector.process(InputImage.fromBitmap(vacia, 0)), 20, TimeUnit.SECONDS);
            assertTrue(blanco.isEmpty());
            List<Barcode> codigos = Tasks.await(lector.process(InputImage.fromBitmap(imagen, 0)), 20, TimeUnit.SECONDS);
            assertEquals(1, codigos.size());
            assertEquals(codigo, codigos.get(0).getRawValue());
            ControlLecturasQr control = new ControlLecturasQr();
            for (int i = 0; i < 5; i++) control.aceptar(!blanco.isEmpty(), null, i * 300);
            assertTrue(control.aceptar(true, codigos.get(0).getRawValue(), 1300));
            assertEquals(Acceso.ENTRADA, GestorAccesos.registrar(bd, idAdmin, token,
                    codigos.get(0).getRawValue(), UUID.randomUUID().toString()).movimiento.tipo);
            assertFalse(control.aceptar(true, codigos.get(0).getRawValue(), 60000));
            assertEquals(1, bd.accesoDao().obtenerPorUsuario(idCliente).size());
            for (int i = 0; i < 5; i++) control.aceptar(!blanco.isEmpty(), null, 61000 + i * 300);
            assertTrue(control.aceptar(true, codigos.get(0).getRawValue(), 63000));
            assertEquals(Acceso.SALIDA, GestorAccesos.registrar(bd, idAdmin, token,
                    codigos.get(0).getRawValue(), UUID.randomUUID().toString()).movimiento.tipo);
            assertEquals(2, bd.accesoDao().obtenerPorUsuario(idCliente).size());
        } finally { lector.close(); imagen.recycle(); vacia.recycle(); bd.close(); SesionActual.cerrar(); }
    }
}
