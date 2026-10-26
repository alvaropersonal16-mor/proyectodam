package com.example.gymmanager.seguridad;

// Solo se usa desde el hilo de interfaz. No guarda contraseñas ni resultados.
// Cada pausa invalida las operaciones anteriores, aunque después se vuelva a la ficha.
public final class ControlResultadoTemporal {
    private int revision;
    private boolean visible;

    public void reanudar() {
        visible = true;
    }

    public void pausar() {
        visible = false;
        revision++;
    }

    public int iniciarOperacion() {
        return ++revision;
    }

    public boolean puedeMostrar(int operacion, boolean pantallaYSesionValidas) {
        return visible && operacion == revision && pantallaYSesionValidas;
    }
}
