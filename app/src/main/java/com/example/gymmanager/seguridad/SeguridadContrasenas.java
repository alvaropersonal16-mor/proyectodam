package com.example.gymmanager.seguridad;

import org.bouncycastle.crypto.digests.SHA256Digest;
import org.bouncycastle.crypto.generators.PKCS5S2ParametersGenerator;
import org.bouncycastle.crypto.params.KeyParameter;
import org.bouncycastle.util.encoders.Base64;
import org.bouncycastle.util.encoders.DecoderException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;

public final class SeguridadContrasenas {

    private static final int ITERACIONES = 600_000;
    private static final int BITS_HASH = 256;
    private static final int BYTES_SAL = 16;
    public static final int LONGITUD_TEMPORAL = 20;
    // Sin caracteres que se confunden al dictarla o leerla (0/O, 1/l/I).
    private static final String CARACTERES_TEMPORAL =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";

    private SeguridadContrasenas() {
    }

    // Contraseña temporal de 20 caracteres. SecureRandom elige cada carácter sin sesgo.
    public static String generarContrasenaTemporal() {
        SecureRandom aleatorio = new SecureRandom();
        StringBuilder contrasena = new StringBuilder(LONGITUD_TEMPORAL);
        for (int i = 0; i < LONGITUD_TEMPORAL; i++) {
            contrasena.append(CARACTERES_TEMPORAL.charAt(
                    aleatorio.nextInt(CARACTERES_TEMPORAL.length())));
        }
        return contrasena.toString();
    }

    public static String generarSal() {
        byte[] sal = new byte[BYTES_SAL];
        new SecureRandom().nextBytes(sal);
        return Base64.toBase64String(sal);
    }

    public static String generarHash(String contrasena, String sal) {
        if (contrasena == null || sal == null) {
            throw new IllegalArgumentException("La contraseña y la sal son necesarias.");
        }

        byte[] salBytes = Base64.decode(sal);
        if (salBytes.length != BYTES_SAL) {
            throw new IllegalArgumentException("La sal debe contener 16 bytes.");
        }

        byte[] contrasenaBytes = contrasena.getBytes(StandardCharsets.UTF_8);
        try {
            // PBKDF2 con HMAC-SHA256, disponible también en Android 7 mediante la biblioteca.
            PKCS5S2ParametersGenerator generador =
                    new PKCS5S2ParametersGenerator(new SHA256Digest());
            generador.init(contrasenaBytes, salBytes, ITERACIONES);
            KeyParameter resultado = (KeyParameter) generador.generateDerivedParameters(BITS_HASH);
            return Base64.toBase64String(resultado.getKey());
        } finally {
            Arrays.fill(contrasenaBytes, (byte) 0);
        }
    }

    public static boolean comprobarContrasena(String contrasena, String hashGuardado,
                                              String salGuardada) {
        if (contrasena == null || hashGuardado == null || salGuardada == null) {
            return false;
        }

        try {
            byte[] hashEsperado = Base64.decode(hashGuardado);
            if (hashEsperado.length != BITS_HASH / 8) {
                return false;
            }
            byte[] hashCalculado = Base64.decode(generarHash(contrasena, salGuardada));
            return MessageDigest.isEqual(hashEsperado, hashCalculado);
        } catch (DecoderException | IllegalArgumentException error) {
            return false;
        }
    }
}
