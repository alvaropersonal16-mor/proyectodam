package com.example.gymmanager.logica;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import com.google.zxing.BinaryBitmap;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class CodigoQrTest {

    // Lee el QR como lo haría un lector: a partir de los píxeles de la imagen.
    private String leerQr(int[] pixeles, int tamano) throws Exception {
        RGBLuminanceSource imagen = new RGBLuminanceSource(tamano, tamano, pixeles);
        return new QRCodeReader().decode(new BinaryBitmap(new HybridBinarizer(imagen))).getText();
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
        for (int numero = 0; numero < 20; numero++) {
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
