package com.example.gymmanager.seguridad;

import java.util.function.IntSupplier;

// Un permiso por operación. Solo guarda estado, nunca la contraseña temporal.
public final class PermisoRestablecimiento {
    public static final int CANCELADA = -2;
    private boolean cancelado;
    private boolean terminado;

    public synchronized void cancelar() {
        cancelado = true;
    }

    public synchronized boolean estaVigente() {
        return !cancelado && !terminado;
    }

    // El bloqueo abarca la transacción completa, incluido el commit de Room.
    // Si cancelar gana, no se ejecuta; si la transacción gana, cancelar espera
    // a que termine. Nunca se intenta deshacer un cambio ya confirmado.
    public synchronized int confirmar(IntSupplier transaccion) {
        if (!estaVigente()) {
            return CANCELADA;
        }
        try {
            return transaccion.getAsInt();
        } finally {
            terminado = true; // No permite repetir una operación, aunque falle.
        }
    }
}
