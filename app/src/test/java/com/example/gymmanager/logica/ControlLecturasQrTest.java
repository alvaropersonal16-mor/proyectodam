package com.example.gymmanager.logica;

import org.junit.Test;
import static org.junit.Assert.*;

public class ControlLecturasQrTest {
    private final ControlLecturasQr control = new ControlLecturasQr();

    private void retirar(long inicio) {
        for (int i = 0; i < 5; i++) control.aceptar(false, null, inicio + i * 300);
    }

    @Test public void alAbrirExigeCamaraSinQrAntesDeLeer() {
        assertFalse(control.aceptar(true, "A", 0));
        retirar(100);
        assertTrue(control.aceptar(true, "A", 1400));
    }

    @Test public void mantenerQrNoAlternaAunqueTranscurraMuchoTiempo() {
        retirar(0);
        assertTrue(control.aceptar(true, "A", 1300));
        for (int i = 1; i < 100; i++) assertFalse(control.aceptar(true, "A", 1300 + i * 1000));
    }

    @Test public void cambiarDeQrSinRetirarloTampocoPermiteOtraLectura() {
        retirar(0);
        assertTrue(control.aceptar(true, "A", 1300));
        assertFalse(control.aceptar(true, "B", 1500));
    }

    @Test public void retirarYVolverAPresentarPermiteUnaSolaLecturaNueva() {
        retirar(0);
        assertTrue(control.aceptar(true, "A", 1300));
        retirar(1500);
        assertTrue(control.aceptar(true, "A", 2800));
        assertFalse(control.aceptar(true, "A", 2900));
    }

    @Test public void perdidaBreveDeDeteccionNoRearma() {
        retirar(0);
        assertTrue(control.aceptar(true, "A", 1300));
        control.aceptar(false, null, 1400);
        control.aceptar(false, null, 1800);
        assertFalse(control.aceptar(true, "A", 1900));
    }

    @Test public void qrPotencialSinTextoInterrumpeRetirada() {
        retirar(0);
        assertTrue(control.aceptar(true, "A", 1300));
        control.aceptar(false, null, 1500);
        assertFalse(control.aceptar(true, null, 2500));
        control.aceptar(false, null, 2800);
        assertFalse(control.aceptar(true, "A", 3000));
    }

    @Test public void hacenFaltaVariasImagenesYTiempoDeRetirada() {
        control.aceptar(false, null, 0);
        control.aceptar(false, null, 3000);
        assertFalse(control.estaPreparado());
        control.aceptar(false, null, 3100);
        control.aceptar(false, null, 3200);
        control.aceptar(false, null, 3300);
        assertTrue(control.estaPreparado());
    }

    @Test public void variasImagenesDemasiadoRapidasNoRearman() {
        for (int i = 0; i < 20; i++) control.aceptar(false, null, i * 10);
        assertFalse(control.estaPreparado());
    }

    @Test public void errorOPausaNoEquivalenARetirar() {
        retirar(0);
        control.bloquear();
        assertFalse(control.aceptar(true, "A", 3000));
        retirar(3500);
        assertTrue(control.aceptar(true, "A", 4800));
    }

    @Test public void variosQrPresentesNoAutorizanNiRearman() {
        retirar(0);
        assertFalse(control.aceptar(true, null, 1300));
        assertTrue(control.aceptar(true, "A", 1500));
        assertFalse(control.aceptar(true, null, 1800));
        assertFalse(control.aceptar(true, "A", 3000));
    }
}
