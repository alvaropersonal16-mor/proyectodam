package com.example.gymmanager.logica;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import org.junit.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class CodigoQrTest {

    // Lee el QR a partir de los píxeles de la imagen. PURE_BARCODE indica que la imagen es un
    // QR limpio y exacto (como el generado aquí): comprueba que el QR es válido y es
    // determinista. El detector general de ZXing, pensado para fotos con cámara, falla en
    // ~0,5 % de las imágenes perfectas con cualquier tamaño, margen o máscara (comprobado con
    // 20 000 códigos): es una limitación del detector, no del QR, y haría el test intermitente.
    private String leerQr(int[] pixeles, int tamano) throws Exception {
        RGBLuminanceSource imagen = new RGBLuminanceSource(tamano, tamano, pixeles);
        Map<DecodeHintType, Object> opciones = new EnumMap<>(DecodeHintType.class);
        opciones.put(DecodeHintType.PURE_BARCODE, Boolean.TRUE);
        return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(imagen)),
                opciones).getText();
    }

    // Lectura con el detector general (el de una cámara), con códigos fijos para que no sea aleatoria.
    @Test
    public void qrConCodigosFijosSeLeeConElDetectorGeneral() throws Exception {
        String[] codigos = {
                "gymmanager:qr:11111111-2222-4333-8444-555555555555",
                "gymmanager:qr:aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee",
                "gymmanager:qr:12345678-9abc-4def-8012-3456789abcde"
        };
        for (String codigo : codigos) {
            BitMatrix matriz = CodigoQr.crearMatriz(codigo);
            int[] pixeles = CodigoQr.crearPixeles(matriz, 720);
            RGBLuminanceSource imagen = new RGBLuminanceSource(720, 720, pixeles);
            String leido = new QRCodeReader()
                    .decode(new BinaryBitmap(new HybridBinarizer(imagen))).getText();

            assertEquals(codigo, leido);
        }
    }

    @Test
    public void codigoGeneradoTienePrefijoYUuidValido() {
        String codigo = CodigoQr.generarCodigo();

        assertTrue(codigo.startsWith("gymmanager:qr:"));
        assertEquals("gymmanager:qr:".length() + 36, codigo.length());
        assertTrue(CodigoQr.esCodigoValido(codigo));
    }

    @Test
    public void codigoNoContieneDatosPersonales() {
        String codigo = CodigoQr.generarCodigo();

        assertFalse(codigo.contains("@"));
        assertTrue(codigo.matches("gymmanager:qr:[0-9a-f-]{36}"));
    }

    @Test
    public void milCodigosGeneradosSonTodosDistintos() {
        Set<String> codigos = new HashSet<>();
        for (int numero = 0; numero < 1000; numero++) {
            codigos.add(CodigoQr.generarCodigo());
        }

        assertEquals(1000, codigos.size());
    }

    @Test
    public void esCodigoValidoRechazaTextosIncorrectos() {
        assertFalse(CodigoQr.esCodigoValido(null));
        assertFalse(CodigoQr.esCodigoValido(""));
        assertFalse(CodigoQr.esCodigoValido("gymmanager:qr:"));
        assertFalse(CodigoQr.esCodigoValido("gymmanager:qr:no-es-un-uuid"));
        assertFalse(CodigoQr.esCodigoValido("otraapp:qr:" + java.util.UUID.randomUUID()));
        assertFalse(CodigoQr.esCodigoValido("cliente@gymmanager.test"));
    }

    @Test
    public void qrGeneradoSeDecodificaConElMismoContenido() throws Exception {
        String codigo = CodigoQr.generarCodigo();
        BitMatrix matriz = CodigoQr.crearMatriz(codigo);
        int tamano = 720; // el mismo tamaño que se dibuja en la pantalla Mi QR

        String leido = leerQr(CodigoQr.crearPixeles(matriz, tamano), tamano);

        assertEquals(codigo, leido);
    }

    @Test
    public void variosQrDistintosSeDecodificanCadaUnoConSuContenido() throws Exception {
        for (int numero = 0; numero < 300; numero++) {
            String codigo = CodigoQr.generarCodigo();
            int tamano = 720;

            String leido = leerQr(CodigoQr.crearPixeles(CodigoQr.crearMatriz(codigo), tamano), tamano);

            assertEquals(codigo, leido);
        }
    }

    @Test
    public void qrConMargenBlancoYSoloDosColores() throws Exception {
        BitMatrix matriz = CodigoQr.crearMatriz(CodigoQr.generarCodigo());
        int tamano = 720;
        int[] pixeles = CodigoQr.crearPixeles(matriz, tamano);

        // La esquina es margen: debe ser blanca. Y solo existen negro y blanco.
        assertEquals(CodigoQr.COLOR_BLANCO, pixeles[0]);
        for (int pixel : pixeles) {
            assertTrue(pixel == CodigoQr.COLOR_NEGRO || pixel == CodigoQr.COLOR_BLANCO);
        }
        // Debe haber un margen de 4 módulos sin ningún módulo negro.
        for (int fila = 0; fila < 4; fila++) {
            for (int columna = 0; columna < matriz.getWidth(); columna++) {
                assertFalse(matriz.get(columna, fila));
                assertFalse(matriz.get(fila, columna));
            }
        }
    }

    @Test
    public void dosCodigosDistintosDanQrDistintos() throws Exception {
        BitMatrix primera = CodigoQr.crearMatriz(CodigoQr.generarCodigo());
        BitMatrix segunda = CodigoQr.crearMatriz(CodigoQr.generarCodigo());

        assertNotEquals(primera, segunda);
    }
}
