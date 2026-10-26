package com.example.gymmanager.logica;

import com.example.gymmanager.R;
import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Usuario;

// Reglas para crear, editar y eliminar clases. No usa vistas ni crea hilos:
// las Activities deben llamar a estos métodos desde un hilo secundario.
// Devuelven el mensaje (R.string) que la Activity mostrará.
public final class GestorClases {

    private GestorClases() {
    }

    // Si idClase es mayor que 0 edita esa clase; si no, crea una nueva.
    public static int guardarClase(GymManagerDatabase baseDatos, String tokenSesion, int idUsuario, int idClase,
                                   String nombre, String fecha, String hora, int capacidad) {
        return baseDatos.runInTransaction(() -> {
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
            if (usuario == null || !SesionActual.esValida(usuario, tokenSesion) || !usuario.getEsAdministrador()) {
                return R.string.acceso_solo_administrador;
            }
            // El gestor también valida cuando se llama sin pasar por el formulario.
            if (!ValidacionesClase.nombreValido(nombre)) {
                return R.string.nombre_clase_obligatorio;
            }
            if (!ValidacionesClase.fechaValida(fecha)) {
                return R.string.fecha_clase_invalida;
            }
            if (!ValidacionesClase.horaValida(hora)) {
                return R.string.hora_clase_invalida;
            }
            if (!ValidacionesClase.capacidadValida(capacidad)) {
                return R.string.capacidad_clase_invalida;
            }
            Clase clase;
            if (idClase > 0) {
                clase = baseDatos.claseDao().buscarPorId(idClase);
                if (clase == null) {
                    return R.string.clase_no_disponible;
                }
                if (capacidad < baseDatos.reservaDao().contarPorClase(idClase)) {
                    return R.string.capacidad_inferior_inscritos;
                }
            } else {
                clase = new Clase();
            }
            clase.setNombre(nombre.trim());
            clase.setFecha(fecha);
            clase.setHora(hora);
            clase.setCapacidad(capacidad);
            if (idClase > 0) {
                // Conserva el ID y las reservas; no sustituye ni elimina el registro.
                baseDatos.claseDao().actualizar(clase);
                return R.string.clase_actualizada;
            }
            baseDatos.claseDao().insertar(clase);
            return R.string.clase_creada;
        });
    }

    // Solo elimina la clase si no tiene reservas.
    public static int eliminarClase(GymManagerDatabase baseDatos, String tokenSesion, int idUsuario, int idClase) {
        Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
        if (usuario == null || !SesionActual.esValida(usuario, tokenSesion) || !usuario.getEsAdministrador()) {
            return R.string.acceso_solo_administrador;
        }
        if (baseDatos.reservaDao().contarPorClase(idClase) > 0) {
            return R.string.clase_con_reservas_no_eliminable;
        }

        // Repite las comprobaciones y borra dentro de la misma transacción.
        return baseDatos.runInTransaction(() -> {
            Usuario administrador = baseDatos.usuarioDao().buscarPorId(idUsuario);
            if (administrador == null || !SesionActual.esValida(administrador, tokenSesion) || !administrador.getEsAdministrador()) {
                return R.string.acceso_solo_administrador;
            }
            Clase clase = baseDatos.claseDao().buscarPorId(idClase);
            if (clase == null) {
                return R.string.clase_no_disponible;
            }
            if (baseDatos.reservaDao().contarPorClase(idClase) > 0) {
                return R.string.clase_con_reservas_no_eliminable;
            }
            baseDatos.claseDao().eliminar(clase);
            return R.string.clase_eliminada;
        });
    }
}
