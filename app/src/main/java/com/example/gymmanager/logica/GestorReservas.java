package com.example.gymmanager.logica;

import com.example.gymmanager.seguridad.SesionActual;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

// Reglas para reservar una clase. No usa vistas ni crea hilos:
// la Activity debe llamar a este método desde un hilo secundario.
public final class GestorReservas {

    public static final String MENSAJE_SESION_NO_VALIDA = "La sesión no es válida. Inicia sesión de nuevo.";

    public static final String MENSAJE_CLASE_FINALIZADA = "No se puede reservar una clase finalizada";
    public static final String MENSAJE_FECHA_INVALIDA = "La clase tiene una fecha u hora no válidas";
    public static final String MENSAJE_CANCELACION_FINALIZADA =
            "No se puede cancelar la reserva de una clase finalizada";
    public static final String MENSAJE_RESERVA_CANCELADA = "Reserva cancelada";
    public static final String MENSAJE_RESERVA_NO_ENCONTRADA = "La reserva ya no existe";

    private GestorReservas() {
    }

    // Devuelve el mensaje que la Activity mostrará al usuario. Usa la hora actual del dispositivo.
    public static String reservar(GymManagerDatabase baseDatos, String tokenSesion, int idUsuario, int idClase) {
        return reservarConHora(baseDatos, tokenSesion, idUsuario, idClase, null);
    }

    // Igual que el anterior, pero con la hora de referencia indicada (para las pruebas).
    // La hora se comprueba aquí, al confirmar la reserva, y no solo al abrir el detalle.
    public static String reservar(GymManagerDatabase baseDatos, String tokenSesion, int idUsuario, int idClase,
                                  long ahoraMillis) {
        return reservarConHora(baseDatos, tokenSesion, idUsuario, idClase, ahoraMillis);
    }

    private static String reservarConHora(GymManagerDatabase baseDatos, String tokenSesion,
                                          int idUsuario, int idClase, Long horaPrueba) {
        // Las comprobaciones y la inserción forman una única operación de Room.
        return baseDatos.runInTransaction(() -> {
            long ahoraMillis = horaPrueba == null ? System.currentTimeMillis() : horaPrueba;
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
            Clase clase = baseDatos.claseDao().buscarPorId(idClase);
            if (usuario == null) {
                return "El usuario ya no existe";
            }
            if (!SesionActual.esValida(usuario, tokenSesion)) {
                return MENSAJE_SESION_NO_VALIDA;
            }
            if (clase == null) {
                return "La clase ya no está disponible";
            }
            if (usuario.getEsAdministrador()) {
                return "Solo clientes pueden reservar";
            }
            if (!ValidacionesClase.fechaHoraValidas(clase.getFecha(), clase.getHora())) {
                return MENSAJE_FECHA_INVALIDA;
            }
            if (!ValidacionesClase.admiteCambios(clase.getFecha(), clase.getHora(), ahoraMillis)) {
                return MENSAJE_CLASE_FINALIZADA;
            }
            if (baseDatos.reservaDao().existeReserva(idUsuario, idClase)) {
                return "Ya tienes una reserva";
            }

            int numeroReservas = baseDatos.reservaDao().contarPorClase(idClase);
            if (numeroReservas >= clase.getCapacidad()) {
                return "Clase completa";
            }

            ZoneId zona = ZoneId.systemDefault();
            LocalDate hoy = Instant.ofEpochMilli(ahoraMillis).atZone(zona).toLocalDate();
            LocalDate fechaClase = Instant.ofEpochMilli(
                    ValidacionesClase.inicioEnMillis(clase.getFecha(), clase.getHora()))
                    .atZone(zona).toLocalDate();
            String errorBono = GestorBonos.comprobarBonoParaReserva(baseDatos, idUsuario, hoy, fechaClase);
            if (errorBono != null) {
                return errorBono;
            }

            Reserva reserva = new Reserva();
            reserva.setIdUsuario(idUsuario);
            reserva.setIdClase(idClase);
            baseDatos.reservaDao().insertar(reserva);
            return "Reserva realizada correctamente";
        });
    }

    // Cancela una reserva del usuario con la hora actual del dispositivo.
    public static String cancelar(GymManagerDatabase baseDatos, String tokenSesion, int idUsuario, int idReserva) {
        return cancelar(baseDatos, tokenSesion, idUsuario, idReserva, System.currentTimeMillis());
    }

    // Solo se cancela una reserva futura del propio usuario. Las reservas de clases que ya han
    // comenzado (o con fecha inválida) se conservan como historial. La hora se comprueba aquí,
    // al confirmar la cancelación, y no solo cuando la pantalla muestra el botón.
    public static String cancelar(GymManagerDatabase baseDatos, String tokenSesion, int idUsuario, int idReserva,
                                  long ahoraMillis) {
        return baseDatos.runInTransaction(() -> {
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
            if (usuario == null) {
                return "El usuario ya no existe";
            }
            if (!SesionActual.esValida(usuario, tokenSesion)) {
                return MENSAJE_SESION_NO_VALIDA;
            }
            if (usuario.getEsAdministrador()) {
                return "Solo clientes pueden cancelar reservas";
            }
            Reserva reserva = null;
            // Se busca entre las reservas del propio usuario: nadie cancela reservas ajenas.
            for (Reserva candidata : baseDatos.reservaDao().obtenerPorUsuario(idUsuario)) {
                if (candidata.getIdReserva() == idReserva) {
                    reserva = candidata;
                }
            }
            if (reserva == null) {
                return MENSAJE_RESERVA_NO_ENCONTRADA;
            }
            Clase clase = baseDatos.claseDao().buscarPorId(reserva.getIdClase());
            if (clase == null) {
                return "La clase ya no está disponible";
            }
            if (!ValidacionesClase.fechaHoraValidas(clase.getFecha(), clase.getHora())) {
                return MENSAJE_FECHA_INVALIDA;
            }
            if (!ValidacionesClase.admiteCambios(clase.getFecha(), clase.getHora(), ahoraMillis)) {
                return MENSAJE_CANCELACION_FINALIZADA;
            }
            baseDatos.reservaDao().eliminar(reserva);
            return MENSAJE_RESERVA_CANCELADA;
        });
    }
}
