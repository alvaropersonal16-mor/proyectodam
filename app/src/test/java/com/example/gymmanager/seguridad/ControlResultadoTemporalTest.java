package com.example.gymmanager.seguridad;

import org.junit.Test;

import static org.junit.Assert.*;

public class ControlResultadoTemporalTest {
    private final ControlResultadoTemporal control = new ControlResultadoTemporal();

    @Test
    public void fichaVisibleYSesionValidaPermitenMostrarResultadoActual() {
        control.reanudar();
        int operacion = control.iniciarOperacion();
        assertTrue(control.puedeMostrar(operacion, true));
    }

    @Test
    public void resultadoQueLlegaEnSegundoPlanoSeDescarta() {
        control.reanudar();
        int operacion = control.iniciarOperacion();
        control.pausar();
        assertFalse(control.puedeMostrar(operacion, true));
    }

    @Test
    public void volverALaFichaNoRecuperaResultadoDeAntesDeLaPausa() {
        control.reanudar();
        int operacion = control.iniciarOperacion();
        control.pausar();
        control.reanudar();
        assertFalse(control.puedeMostrar(operacion, true));
    }

    @Test
    public void pantallaOSesionInvalidasImpidenMostrarAunqueNoHayaPausa() {
        control.reanudar();
        int operacion = control.iniciarOperacion();
        assertFalse(control.puedeMostrar(operacion, false));
    }

    @Test
    public void otraOperacionInvalidaElResultadoAnterior() {
        control.reanudar();
        int anterior = control.iniciarOperacion();
        int actual = control.iniciarOperacion();
        assertFalse(control.puedeMostrar(anterior, true));
        assertTrue(control.puedeMostrar(actual, true));
    }

    @Test
    public void nuevaPeticionExplicitaTrasVolverPuedeMostrarSuPropioResultado() {
        control.reanudar();
        int anterior = control.iniciarOperacion();
        control.pausar();
        control.reanudar();
        int nueva = control.iniciarOperacion();
        assertFalse(control.puedeMostrar(anterior, true));
        assertTrue(control.puedeMostrar(nueva, true));
    }
}
