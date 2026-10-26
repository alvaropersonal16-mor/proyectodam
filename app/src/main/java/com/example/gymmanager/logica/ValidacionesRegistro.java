package com.example.gymmanager.logica;

import android.util.Patterns;

import com.example.gymmanager.R;

import java.util.Locale;

public final class ValidacionesRegistro {

    private ValidacionesRegistro() {
    }

    public static String normalizarEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    // Devuelve el primer mensaje de error, o 0 si todos los campos son válidos.
    // La pantalla y el gestor usan la misma validación.
    public static int validar(String nombre, String email, String telefono,
                              String contrasena, String confirmacion) {
        if (nombre == null || nombre.trim().isEmpty() || nombre.trim().length() > 100) {
            return R.string.registro_nombre_invalido;
        }
        String correo = normalizarEmail(email);
        if (correo.length() > 254 || !Patterns.EMAIL_ADDRESS.matcher(correo).matches()) {
            return R.string.registro_email_invalido;
        }
        if (!telefonoValido(telefono)) {
            return R.string.registro_telefono_invalido;
        }
        if (!contrasenaValida(contrasena)) {
            return R.string.registro_contrasena_invalida;
        }
        if (!contrasena.equals(confirmacion)) {
            return R.string.registro_confirmacion_invalida;
        }
        return 0;
    }

    public static boolean telefonoValido(String telefono) {
        if (telefono == null || !telefono.trim().matches("\\+?[0-9 ()-]+")) {
            return false;
        }
        int digitos = telefono.replaceAll("[^0-9]", "").length();
        return digitos >= 7 && digitos <= 15 && telefono.trim().length() <= 30;
    }

    public static boolean contrasenaValida(String contrasena) {
        // No se recorta ni transforma la contraseña antes de guardarla.
        return contrasena != null && contrasena.length() >= 12 && contrasena.length() <= 128
                && !contrasena.trim().isEmpty();
    }
}
