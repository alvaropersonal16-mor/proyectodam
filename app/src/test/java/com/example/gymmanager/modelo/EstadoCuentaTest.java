package com.example.gymmanager.modelo;

import org.junit.Test;

import static org.junit.Assert.*;

public class EstadoCuentaTest {

    @Test
    public void valorInicialConservaElComportamientoAnterior() {
        Usuario usuario = new Usuario();
        assertEquals(Usuario.ACTIVA, usuario.getEstadoCuenta());
        assertTrue(usuario.estaActiva());
    }

    @Test
    public void pendienteYRechazadaNoPermitenAccesoAunqueSeaAdministrador() {
        for (boolean admin : new boolean[]{false, true}) {
            Usuario usuario = new Usuario();
            usuario.setEsAdministrador(admin);
            for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
                usuario.setEstadoCuenta(estado);
                assertFalse(usuario.estaActiva());
                assertEquals(admin, usuario.getEsAdministrador());
            }
        }
    }

    @Test
    public void soloActivaPermiteAccesoYNoSeNormalizanEstadosDesconocidos() {
        Usuario usuario = new Usuario();
        usuario.setEstadoCuenta("activa");
        assertFalse(usuario.estaActiva());
        usuario.setEstadoCuenta("DESCONOCIDO");
        assertFalse(usuario.estaActiva());
        usuario.setEstadoCuenta(Usuario.ACTIVA);
        assertTrue(usuario.estaActiva());
    }
}
