package com.example.gymmanager.seguridad;

import com.example.gymmanager.modelo.Usuario;
import java.util.UUID;
import java.util.function.IntSupplier;

// Una sola sesión local. Al morir el proceso se pierde y hay que volver al login.
// Nunca guarda contraseña, hash ni sal. El token de un Intent no sirve sin esta sesión.
public final class SesionActual {
    public enum Acceso { CREDENCIALES_INCORRECTAS, CUENTA_NO_ACTIVA, CAMBIO_OBLIGATORIO, TEMPORAL_CADUCADA, NORMAL }
    private static String token;
    // Solo permite usar el formulario de contraseña nueva; ninguna otra pantalla lo acepta.
    private static String tokenCambio;
    private static int idUsuario = -1;
    private static int version = -1;
    private static long revision;

    private SesionActual() { }

    // El usuario procede de Room. Solo una contraseña comprobada puede crear la sesión.
    public static Acceso autenticar(Usuario usuario, String contrasena) {
        return autenticar(usuario, contrasena, System.currentTimeMillis());
    }

    public static Acceso autenticar(Usuario usuario, String contrasena, long ahora) {
        final long intento;
        synchronized (SesionActual.class) {
            cerrar();
            intento = revision;
        }
        // PBKDF2 no bloquea las consultas de sesión del hilo de interfaz.
        if (usuario == null || !SeguridadContrasenas.comprobarContrasena(contrasena,
                usuario.getContrasenaHash(), usuario.getSalContrasena())) {
            return Acceso.CREDENCIALES_INCORRECTAS;
        }
        if (!usuario.estaActiva()) return Acceso.CUENTA_NO_ACTIVA;
        if (usuario.getVersionCredenciales() < 0) return Acceso.CREDENCIALES_INCORRECTAS;
        boolean requiereCambio = usuario.getDebeCambiarContrasena()
                || usuario.getContrasenaTemporalHasta() != 0;
        if (requiereCambio && (!usuario.getDebeCambiarContrasena()
                || ahora >= usuario.getContrasenaTemporalHasta())) {
            // Temporal caducada o datos incoherentes: no se concede ni el cambio.
            return Acceso.TEMPORAL_CADUCADA;
        }
        synchronized (SesionActual.class) {
            // No publica un login que terminó después de cerrar o iniciar otra sesión.
            if (revision != intento) return Acceso.CREDENCIALES_INCORRECTAS;
            idUsuario = usuario.getIdUsuario();
            version = usuario.getVersionCredenciales();
            if (requiereCambio) {
                tokenCambio = UUID.randomUUID().toString();
                return Acceso.CAMBIO_OBLIGATORIO;
            }
            token = UUID.randomUUID().toString();
            return Acceso.NORMAL;
        }
    }

    public static synchronized String getToken() { return token; }

    public static synchronized String getTokenCambio() { return tokenCambio; }

    public static synchronized void cerrar() {
        revision++;
        token = null;
        tokenCambio = null;
        idUsuario = -1;
        version = -1;
    }

    public static synchronized boolean coincide(int id, String recibido) {
        return token != null && token.equals(recibido) && idUsuario == id;
    }

    public static synchronized int versionAutenticada(int id, String recibido) {
        return coincide(id, recibido) ? version : -1;
    }

    // Versión de credenciales con la que se entró usando la temporal, o -1 si no coincide.
    public static synchronized int versionCambio(int id, String recibido) {
        return tokenCambio != null && tokenCambio.equals(recibido) && idUsuario == id ? version : -1;
    }

    // Se llama dentro de la transacción de Room, después de calcular el hash.
    // Comparte el bloqueo con cerrar(): cancelar y actualizar no pueden intercalarse.
    // El cálculo lento del hash queda fuera de este bloqueo.
    public static synchronized int completarCambioSiVigente(int id, String recibido,
                                                            int versionEsperada, IntSupplier actualizar) {
        if (versionEsperada < 0 || versionCambio(id, recibido) != versionEsperada) {
            return 0;
        }
        try {
            return actualizar.getAsInt();
        } finally {
            cerrar(); // El permiso solo se puede usar una vez, aunque falle la escritura.
        }
    }

    public static synchronized boolean esValida(Usuario usuario, String recibido) {
        return usuario != null && coincide(usuario.getIdUsuario(), recibido)
                && permiteAcceso(usuario, version);
    }

    // También para recordatorios: esta comprobación NO crea ni recupera una sesión.
    public static boolean permiteAcceso(Usuario usuario, int versionEsperada) {
        return usuario != null && usuario.estaActiva() && !usuario.getDebeCambiarContrasena()
                && usuario.getContrasenaTemporalHasta() == 0 && versionEsperada >= 0
                && usuario.getVersionCredenciales() == versionEsperada;
    }
}
