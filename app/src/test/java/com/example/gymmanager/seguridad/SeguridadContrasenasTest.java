package com.example.gymmanager.seguridad;

import org.bouncycastle.util.encoders.Base64;
import org.junit.Test;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class SeguridadContrasenasTest {

    @Test
    public void hashCoincideConPbkdf2DeJava() throws Exception {
        String contrasena = "Contraseña de prueba 🔒";
        byte[] salBytes = new byte[16];
        for (int indice = 0; indice < salBytes.length; indice++) {
            salBytes[indice] = (byte) indice;
        }

        PBEKeySpec especificacion = new PBEKeySpec(contrasena.toCharArray(), salBytes,
                600_000, 256);
        try {
            byte[] esperado = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(especificacion).getEncoded();
            String obtenido = SeguridadContrasenas.generarHash(contrasena,
                    Base64.toBase64String(salBytes));
            assertArrayEquals(esperado, Base64.decode(obtenido));
        } finally {
            especificacion.clearPassword();
        }
    }

    @Test
    public void verificaLaContrasenaYRechazaDatosInvalidos() {
        String sal = SeguridadContrasenas.generarSal();
        String hash = SeguridadContrasenas.generarHash("Admin123!", sal);

        assertTrue(SeguridadContrasenas.comprobarContrasena("Admin123!", hash, sal));
        assertFalse(SeguridadContrasenas.comprobarContrasena("incorrecta", hash, sal));
        assertFalse(SeguridadContrasenas.comprobarContrasena("Admin123!", "***", sal));
        assertFalse(SeguridadContrasenas.comprobarContrasena("Admin123!", hash, "***"));
        assertFalse(SeguridadContrasenas.comprobarContrasena("Admin123!", hash, ""));
        assertFalse(SeguridadContrasenas.comprobarContrasena("Admin123!", "", sal));
        assertFalse(SeguridadContrasenas.comprobarContrasena(null, hash, sal));
        assertFalse(SeguridadContrasenas.comprobarContrasena("Admin123!", null, sal));
        assertFalse(SeguridadContrasenas.comprobarContrasena("Admin123!", hash, null));
    }

    @Test
    public void salesDiferentesProducenHashesDiferentes() {
        String primeraSal = SeguridadContrasenas.generarSal();
        String segundaSal = SeguridadContrasenas.generarSal();
        assertEquals(16, Base64.decode(primeraSal).length);
        assertEquals(16, Base64.decode(segundaSal).length);
        assertNotEquals(primeraSal, segundaSal);

        String primerHash = SeguridadContrasenas.generarHash("Cliente123!", primeraSal);
        String segundoHash = SeguridadContrasenas.generarHash("Cliente123!", segundaSal);
        assertNotEquals(primerHash, segundoHash);
        assertFalse(SeguridadContrasenas.comprobarContrasena("Cliente123!", primerHash,
                segundaSal));
    }

    @Test
    public void contrasenaTemporalTiene20CaracteresSinAmbiguosYNoSeRepite() {
        java.util.Set<String> generadas = new java.util.HashSet<>();
        for (int i = 0; i < 200; i++) {
            String temporal = SeguridadContrasenas.generarContrasenaTemporal();
            assertEquals(20, temporal.length());
            assertTrue(temporal.matches("[A-HJ-NP-Za-km-np-z2-9]{20}"));
            assertTrue(generadas.add(temporal));
        }
    }
}
