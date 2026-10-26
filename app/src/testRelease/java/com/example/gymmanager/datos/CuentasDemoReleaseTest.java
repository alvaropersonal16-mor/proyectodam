package com.example.gymmanager.datos;

import com.example.gymmanager.BuildConfig;

import org.junit.Test;

import static org.junit.Assert.assertFalse;

// Solo se compila y ejecuta con testReleaseUnitTest: usa el BuildConfig real de release.
public class CuentasDemoReleaseTest {
    @Test
    public void releaseNoEsUnaCompilacionDeDesarrollo() {
        assertFalse(BuildConfig.DEBUG);
    }

    @Test
    public void inicializarCuentasDemoEnReleaseNoNecesitaAccederALaBase() {
        // Sin una base, cualquier intento de consultar o insertar fallaría.
        // El método real debe terminar antes de acceder a Room/SQLite.
        GymManagerDatabase.crearUsuariosDemoSiEsDebug(null);
    }
}
