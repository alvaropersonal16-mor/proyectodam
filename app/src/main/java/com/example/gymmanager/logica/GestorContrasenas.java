package com.example.gymmanager.logica;

import com.example.gymmanager.R;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;
import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.seguridad.PermisoRestablecimiento;

// Restablecimiento por el administrador y cambio obligatorio por el cliente.
// Las pantallas llaman desde un hilo secundario. El gestor vuelve a comprobar los permisos.
public final class GestorContrasenas {

    public static final long DURACION_TEMPORAL = 30 * 60 * 1000L;

    private GestorContrasenas() {
    }

    // contrasenaTemporal solo tiene valor si la operación ha ido bien. No se guarda en ningún sitio.
    public static final class Resultado {
        public final int mensaje;
        public final String contrasenaTemporal;

        Resultado(int mensaje, String contrasenaTemporal) {
            this.mensaje = mensaje;
            this.contrasenaTemporal = contrasenaTemporal;
        }
    }

    public static Resultado restablecer(GymManagerDatabase baseDatos, String tokenSesion, int idAdministrador,
                                        String contrasenaAdministrador, int idCliente) {
        return restablecer(baseDatos, tokenSesion, idAdministrador, contrasenaAdministrador, idCliente,
                System.currentTimeMillis());
    }

    public static Resultado restablecer(GymManagerDatabase baseDatos, String tokenSesion, int idAdministrador,
                                        String contrasenaAdministrador, int idCliente, long ahora) {
        return restablecer(baseDatos, tokenSesion, idAdministrador, contrasenaAdministrador,
                idCliente, ahora, new PermisoRestablecimiento());
    }

    public static Resultado restablecer(GymManagerDatabase baseDatos, String tokenSesion, int idAdministrador,
                                        String contrasenaAdministrador, int idCliente,
                                        PermisoRestablecimiento permiso) {
        return restablecer(baseDatos, tokenSesion, idAdministrador, contrasenaAdministrador,
                idCliente, System.currentTimeMillis(), permiso);
    }

    public static Resultado restablecer(GymManagerDatabase baseDatos, String tokenSesion, int idAdministrador,
                                        String contrasenaAdministrador, int idCliente, long ahora,
                                        PermisoRestablecimiento permiso) {
        if (!permiso.estaVigente()) {
            return new Resultado(R.string.restablecer_cancelado, null);
        }
        Usuario administrador = baseDatos.usuarioDao().buscarPorId(idAdministrador);
        if (!esAdministradorValido(administrador, tokenSesion)) {
            return new Resultado(R.string.acceso_solo_administrador, null);
        }
        if (idAdministrador == idCliente) {
            return new Resultado(R.string.restablecer_propia_no_permitido, null);
        }
        Usuario cliente = baseDatos.usuarioDao().buscarPorId(idCliente);
        if (cliente == null || cliente.getEsAdministrador()) {
            return new Resultado(R.string.cliente_no_disponible, null);
        }
        if (!cliente.estaActiva()) {
            return new Resultado(R.string.restablecer_solo_activas, null);
        }
        // Se vuelve a comprobar aquí aunque la pantalla ya la haya pedido.
        if (!SeguridadContrasenas.comprobarContrasena(contrasenaAdministrador,
                administrador.getContrasenaHash(), administrador.getSalContrasena())) {
            return new Resultado(R.string.contrasena_administrador_incorrecta, null);
        }

        // PBKDF2 es lento: se calcula antes de la transacción para no bloquear la base.
        String temporal = SeguridadContrasenas.generarContrasenaTemporal();
        String sal = SeguridadContrasenas.generarSal();
        String hash = SeguridadContrasenas.generarHash(temporal, sal);
        int versionLeida = cliente.getVersionCredenciales();

        // PBKDF2 queda fuera del bloqueo. La pausa puede cancelar mientras se calcula.
        int cambios = permiso.confirmar(() -> baseDatos.runInTransaction(() -> {
            // La sesión del administrador puede haberse invalidado mientras se calculaba el hash.
            if (!esAdministradorValido(baseDatos.usuarioDao().buscarPorId(idAdministrador), tokenSesion)) {
                return -1;
            }
            // Se comprueba justo antes del UPDATE. Cancelar usa el mismo bloqueo
            // que confirmar, que no se libera hasta que Room termina el commit.
            if (!permiso.estaVigente()) {
                return PermisoRestablecimiento.CANCELADA;
            }
            return baseDatos.usuarioDao().emitirContrasenaTemporal(idCliente, hash, sal,
                    ahora + DURACION_TEMPORAL, versionLeida);
        }));
        int mensaje;
        if (cambios == PermisoRestablecimiento.CANCELADA) {
            mensaje = R.string.restablecer_cancelado;
        } else if (cambios == -1) {
            mensaje = R.string.acceso_solo_administrador;
        } else {
            mensaje = cambios == 1 ? R.string.restablecer_correcto : R.string.restablecer_datos_cambiados;
        }
        return new Resultado(mensaje, mensaje == R.string.restablecer_correcto ? temporal : null);
    }

    public static int establecerContrasenaNueva(GymManagerDatabase baseDatos, String tokenCambio, int idUsuario,
                                                String nueva, String confirmacion) {
        return establecerContrasenaNueva(baseDatos, tokenCambio, idUsuario, nueva, confirmacion,
                System.currentTimeMillis());
    }

    // Si devuelve cambio_correcto o un error de sesión, el permiso de cambio queda cerrado.
    public static int establecerContrasenaNueva(GymManagerDatabase baseDatos, String tokenCambio, int idUsuario,
                                                String nueva, String confirmacion, long ahora) {
        int version = SesionActual.versionCambio(idUsuario, tokenCambio);
        if (version < 0) {
            SesionActual.cerrar();
            return R.string.cambio_sesion_no_valida;
        }
        if (!ValidacionesRegistro.contrasenaValida(nueva)) {
            return R.string.registro_contrasena_invalida;
        }
        if (!nueva.equals(confirmacion)) {
            return R.string.registro_confirmacion_invalida;
        }
        Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
        if (usuario == null || !usuario.estaActiva() || !usuario.getDebeCambiarContrasena()
                || usuario.getVersionCredenciales() != version) {
            SesionActual.cerrar();
            return R.string.cambio_sesion_no_valida;
        }
        if (ahora >= usuario.getContrasenaTemporalHasta()) {
            SesionActual.cerrar();
            return R.string.contrasena_temporal_caducada;
        }
        // El hash guardado todavía es el de la temporal.
        if (SeguridadContrasenas.comprobarContrasena(nueva, usuario.getContrasenaHash(),
                usuario.getSalContrasena())) {
            return R.string.cambio_igual_temporal;
        }

        String sal = SeguridadContrasenas.generarSal();
        String hash = SeguridadContrasenas.generarHash(nueva, sal);
        // Un único UPDATE condicionado dentro de una transacción: si dos intentos llegan
        // a la vez, solo el primero encuentra la versión esperada.
        // Cancelar o Atrás pueden haber cerrado el permiso durante PBKDF2.
        // La comprobación final y el UPDATE comparten el bloqueo con ese cierre.
        int cambios = baseDatos.runInTransaction(() -> SesionActual.completarCambioSiVigente(
                idUsuario, tokenCambio, version, () -> baseDatos.usuarioDao()
                        .completarCambioContrasena(idUsuario, hash, sal, ahora, version)));
        return cambios == 1 ? R.string.cambio_contrasena_correcto : R.string.cambio_sesion_no_valida;
    }

    private static boolean esAdministradorValido(Usuario administrador, String tokenSesion) {
        return administrador != null && administrador.getEsAdministrador()
                && SesionActual.esValida(administrador, tokenSesion);
    }
}
