package com.example.gymmanager.logica;

// No depende de Android. Recibe resultados de imágenes analizadas correctamente.
// Un QR presente, aunque no se pueda descifrar, interrumpe la retirada.
public final class ControlLecturasQr {
    public static final long RETIRADA_MILLIS = 1200;
    private boolean bloqueado = true;
    private long inicioSinQr = -1;
    private int imagenesSinQr;

    public synchronized boolean aceptar(boolean hayQr, String codigoUnico, long ahora) {
        if (hayQr) {
            inicioSinQr = -1;
            imagenesSinQr = 0;
            if (bloqueado || codigoUnico == null || codigoUnico.isEmpty()) return false;
            bloqueado = true;
            return true;
        }
        if (inicioSinQr < 0 || ahora < inicioSinQr) {
            inicioSinQr = ahora;
            imagenesSinQr = 0;
        }
        imagenesSinQr++;
        if (ahora - inicioSinQr >= RETIRADA_MILLIS && imagenesSinQr >= 5) bloqueado = false;
        return false;
    }

    // Pausa, rotación o fallo: nunca equivalen a haber retirado físicamente el QR.
    public synchronized void bloquear() {
        bloqueado = true;
        inicioSinQr = -1;
        imagenesSinQr = 0;
    }

    public synchronized boolean estaPreparado() { return !bloqueado; }
}
