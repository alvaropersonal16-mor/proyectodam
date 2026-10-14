package com.example.gymmanager.logica;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

// Reglas para reservar una clase. No usa vistas ni crea hilos:
// la Activity debe llamar a este método desde un hilo secundario.
public final class GestorReservas {

    private GestorReservas() {
    }

    // Devuelve el mensaje que la Activity mostrará al usuario.
    public static String reservar(GymManagerDatabase baseDatos, int idUsuario, int idClase) {
        // Las comprobaciones y la inserción forman una única operación de Room.
        return baseDatos.runInTransaction(() -> {
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
            Clase clase = baseDatos.claseDao().buscarPorId(idClase);
            if (usuario == null) {
                return "El usuario ya no existe";
            }
            if (clase == null) {
                return "La clase ya no está disponible";
            }
            if (usuario.getEsAdministrador()) {
                return "Solo clientes pueden reservar";
            }
            if (baseDatos.reservaDao().existeReserva(idUsuario, idClase)) {
                return "Ya tienes una reserva";
            }

            int numeroReservas = baseDatos.reservaDao().contarPorClase(idClase);
            if (numeroReservas >= clase.getCapacidad()) {
                return "Clase completa";
            }

            Reserva reserva = new Reserva();
            reserva.setIdUsuario(idUsuario);
            reserva.setIdClase(idClase);
            baseDatos.reservaDao().insertar(reserva);
            return "Reserva realizada correctamente";
        });
    }
}
