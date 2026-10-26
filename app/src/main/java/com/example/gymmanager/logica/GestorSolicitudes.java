package com.example.gymmanager.logica;

import androidx.annotation.Nullable;

import com.example.gymmanager.R;
import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;

import java.util.List;

// Las pantallas llaman desde un hilo secundario. El gestor vuelve a comprobar los permisos.
public final class GestorSolicitudes {

    private GestorSolicitudes() {
    }

    // null significa acceso denegado; una lista vacía significa que no hay solicitudes.
    @Nullable
    public static List<Usuario> obtenerPendientes(GymManagerDatabase baseDatos, String tokenSesion, int idAdministrador) {
        return baseDatos.runInTransaction(() -> {
            Usuario administrador = baseDatos.usuarioDao().buscarPorId(idAdministrador);
            if (administrador == null || !SesionActual.esValida(administrador, tokenSesion) || !administrador.getEsAdministrador()) {
                return null;
            }
            return baseDatos.usuarioDao().obtenerSolicitudesPendientes();
        });
    }

    public static int aprobar(GymManagerDatabase baseDatos, String tokenSesion, int idAdministrador, int idCliente) {
        return resolver(baseDatos, tokenSesion, idAdministrador, idCliente, Usuario.ACTIVA);
    }

    public static int rechazar(GymManagerDatabase baseDatos, String tokenSesion, int idAdministrador, int idCliente) {
        return resolver(baseDatos, tokenSesion, idAdministrador, idCliente, Usuario.RECHAZADA);
    }

    private static int resolver(GymManagerDatabase baseDatos, String tokenSesion, int idAdministrador, int idCliente,
                                String estado) {
        return baseDatos.runInTransaction(() -> {
            Usuario administrador = baseDatos.usuarioDao().buscarPorId(idAdministrador);
            if (administrador == null || !SesionActual.esValida(administrador, tokenSesion) || !administrador.getEsAdministrador()) {
                return R.string.acceso_solo_administrador;
            }
            if (idAdministrador == idCliente) {
                return R.string.solicitud_propia_no_permitida;
            }
            Usuario cliente = baseDatos.usuarioDao().buscarPorId(idCliente);
            if (cliente == null || cliente.getEsAdministrador()) {
                return R.string.solicitud_no_disponible;
            }
            if (!Usuario.PENDIENTE.equals(cliente.getEstadoCuenta())) {
                return R.string.solicitud_ya_resuelta;
            }
            int cambios = baseDatos.usuarioDao().resolverSolicitudPendiente(idCliente, estado);
            if (cambios != 1) {
                return R.string.solicitud_ya_resuelta;
            }
            return Usuario.ACTIVA.equals(estado)
                    ? R.string.solicitud_aprobada : R.string.solicitud_rechazada;
        });
    }
}
