package com.example.gymmanager.datos;

import com.example.gymmanager.modelo.Usuario;

// Reutiliza los mismos datos y aserciones de conservación, partiendo de una base versión 3.
// JUnit ejecuta también las pruebas heredadas. No utiliza la base original ni sus callbacks.
public class MigracionCredencialesTest extends MigracionEstadoCuentaTest {
    @Override protected int versionInicial() { return 3; }
    @Override protected String estadoClienteAnterior() { return Usuario.RECHAZADA; }
}
