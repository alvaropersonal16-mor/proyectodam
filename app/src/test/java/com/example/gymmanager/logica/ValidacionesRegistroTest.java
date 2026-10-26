package com.example.gymmanager.logica;

import org.junit.Test;

import java.util.Locale;

import static org.junit.Assert.*;

public class ValidacionesRegistroTest {

    @Test
    public void normalizaCorreoSinDependerDelIdiomaDelDispositivo() {
        Locale original = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("tr-TR"));
            assertEquals("iris@example.com", ValidacionesRegistro.normalizarEmail("  IRIS@Example.COM  "));
            assertEquals("", ValidacionesRegistro.normalizarEmail(null));
        } finally {
            Locale.setDefault(original);
        }
    }

    @Test
    public void aceptaTelefonosConPrefijoYSeparadores() {
        assertTrue(ValidacionesRegistro.telefonoValido(" +34 600-123-456 "));
        assertTrue(ValidacionesRegistro.telefonoValido("(600) 123 456"));
        assertTrue(ValidacionesRegistro.telefonoValido("1234567"));
        assertTrue(ValidacionesRegistro.telefonoValido("123456789012345"));
    }

    @Test
    public void rechazaTelefonosVaciosConLetrasOFueraDeLimites() {
        for (String telefono : new String[]{null, "", "   ", "123456", "1234567890123456",
                "600ABC456", "++34600123456", "600+123456"}) {
            assertFalse(ValidacionesRegistro.telefonoValido(telefono));
        }
    }

    @Test
    public void contrasenaRespetaLongitudYNoAdmiteSoloEspacios() {
        assertTrue(ValidacionesRegistro.contrasenaValida("123456789012"));
        assertTrue(ValidacionesRegistro.contrasenaValida("x".repeat(128)));
        assertTrue(ValidacionesRegistro.contrasenaValida("  clave larga  "));
        for (String clave : new String[]{null, "", "12345678901", " ".repeat(12), "x".repeat(129)}) {
            assertFalse(ValidacionesRegistro.contrasenaValida(clave));
        }
    }
}
