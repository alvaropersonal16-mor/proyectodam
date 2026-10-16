package com.example.gymmanager.logica;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

// Código QR personal de cada usuario. No usa vistas ni Android, por lo que se puede
// probar con JUnit. El texto del QR no contiene datos personales: solo un UUID aleatorio.
public final class CodigoQr {

    public static final String PREFIJO = "gymmanager:qr:";
    // Módulos blancos alrededor del QR; un lector los necesita para encontrarlo.
    private static final int MARGEN_MODULOS = 4;
    public static final int COLOR_NEGRO = 0xFF000000;
    public static final int COLOR_BLANCO = 0xFFFFFFFF;

    private CodigoQr() {
    }

    // Texto nuevo y aleatorio, por ejemplo gymmanager:qr:3f2b8c1e-... (se genera una sola vez por usuario).
    public static String generarCodigo() {
        return PREFIJO + UUID.randomUUID();
    }

    // Comprueba el formato completo: prefijo y UUID con sus 36 caracteres.
    public static boolean esCodigoValido(String codigo) {
        if (codigo == null || !codigo.startsWith(PREFIJO)) {
            return false;
        }
        try {
            String uuid = codigo.substring(PREFIJO.length());
            return UUID.fromString(uuid).toString().equals(uuid);
        } catch (IllegalArgumentException error) {
            return false;
        }
    }

    // Matriz de módulos del QR (true = negro) con su margen blanco.
    public static BitMatrix crearMatriz(String codigo) throws WriterException {
        Map<EncodeHintType, Object> opciones = new EnumMap<>(EncodeHintType.class);
        opciones.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
        opciones.put(EncodeHintType.MARGIN, MARGEN_MODULOS);
        // Con ancho y alto 0, ZXing devuelve la matriz del tamaño mínimo (un píxel por módulo).
        return new QRCodeWriter().encode(codigo, BarcodeFormat.QR_CODE, 0, 0, opciones);
    }

    // Píxeles ARGB cuadrados de tamano x tamano: módulos negros sobre fondo blanco.
    // Se usan siempre estos dos colores, también en modo oscuro, para que el QR sea legible.
    public static int[] crearPixeles(BitMatrix matriz, int tamano) {
        int modulos = matriz.getWidth();
        int[] pixeles = new int[tamano * tamano];
        for (int y = 0; y < tamano; y++) {
            for (int x = 0; x < tamano; x++) {
                boolean negro = matriz.get(x * modulos / tamano, y * modulos / tamano);
                pixeles[y * tamano + x] = negro ? COLOR_NEGRO : COLOR_BLANCO;
            }
        }
        return pixeles;
    }
}
