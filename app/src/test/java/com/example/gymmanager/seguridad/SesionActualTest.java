package com.example.gymmanager.seguridad;

import com.example.gymmanager.modelo.Usuario;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import static org.junit.Assert.*;

public class SesionActualTest {
    private static final String CLAVE = "Clave segura de prueba!";
    private static final String SAL = SeguridadContrasenas.generarSal();
    private static final String HASH = SeguridadContrasenas.generarHash(CLAVE, SAL);
    private Usuario usuario;

    @Before public void preparar() {
        SesionActual.cerrar();
        usuario = new Usuario();
        usuario.setIdUsuario(42);
        usuario.setSalContrasena(SAL);
        usuario.setContrasenaHash(HASH);
    }
    @After public void cerrar() { SesionActual.cerrar(); }

    @Test public void identificadorSoloTokenFalsoYOtroUsuarioNoAutorizan() {
        assertFalse(SesionActual.esValida(usuario, null));
        assertEquals(SesionActual.Acceso.NORMAL, SesionActual.autenticar(usuario, CLAVE));
        String token = SesionActual.getToken();
        assertTrue(SesionActual.esValida(usuario, token));
        assertFalse(SesionActual.esValida(usuario, "inventado"));
        usuario.setIdUsuario(43);
        assertFalse(SesionActual.esValida(usuario, token));
        assertFalse(SesionActual.esValida(null, token));
    }
    @Test public void versionAnteriorNoRecobraAccesoAlTerminarCambioObligatorio() {
        SesionActual.autenticar(usuario, CLAVE);
        String anterior = SesionActual.getToken();
        usuario.setVersionCredenciales(1);
        usuario.setDebeCambiarContrasena(true);
        assertFalse(SesionActual.esValida(usuario, anterior));
        usuario.setDebeCambiarContrasena(false);
        assertFalse(SesionActual.esValida(usuario, anterior));
        SesionActual.autenticar(usuario, CLAVE);
        assertTrue(SesionActual.esValida(usuario, SesionActual.getToken()));
        assertFalse(SesionActual.esValida(usuario, anterior));
    }
    @Test public void cierreOMuerteDeProcesoSimuladaImpidenReutilizarToken() {
        SesionActual.autenticar(usuario, CLAVE);
        String token = SesionActual.getToken();
        SesionActual.cerrar();
        assertFalse(SesionActual.esValida(usuario, token));
        assertNull(SesionActual.getToken());
    }
    @Test public void cambioObligatorioSoloDevuelveResultadoRestringidoSinSesion() {
        usuario.setDebeCambiarContrasena(true);
        usuario.setContrasenaTemporalHasta(1_000L);
        usuario.setVersionCredenciales(3);
        assertEquals(SesionActual.Acceso.CAMBIO_OBLIGATORIO, SesionActual.autenticar(usuario, CLAVE, 999L));
        assertNull(SesionActual.getToken());
        String cambio = SesionActual.getTokenCambio();
        assertNotNull(cambio);
        assertEquals(3, SesionActual.versionCambio(42, cambio));
        // El permiso de cambio no sirve como sesión normal ni para los recordatorios.
        assertFalse(SesionActual.coincide(42, cambio));
        assertFalse(SesionActual.esValida(usuario, cambio));
        assertEquals(-1, SesionActual.versionAutenticada(42, cambio));
        assertFalse(SesionActual.permiteAcceso(usuario, 3));
        assertEquals(-1, SesionActual.versionCambio(43, cambio));
        assertEquals(-1, SesionActual.versionCambio(42, "inventado"));
        SesionActual.cerrar();
        assertEquals(-1, SesionActual.versionCambio(42, cambio));
    }
    @Test public void temporalCaducadaNoConcedeNiElCambio() {
        usuario.setDebeCambiarContrasena(true);
        usuario.setContrasenaTemporalHasta(1_000L);
        assertEquals(SesionActual.Acceso.TEMPORAL_CADUCADA, SesionActual.autenticar(usuario, CLAVE, 1_000L));
        assertNull(SesionActual.getToken());
        assertNull(SesionActual.getTokenCambio());
        assertEquals(SesionActual.Acceso.CREDENCIALES_INCORRECTAS,
                SesionActual.autenticar(usuario, "incorrecta", 999L));
        assertNull(SesionActual.getTokenCambio());
    }
    @Test public void loginNormalNoDejaPermisoDeCambioAnterior() {
        usuario.setDebeCambiarContrasena(true);
        usuario.setContrasenaTemporalHasta(Long.MAX_VALUE);
        SesionActual.autenticar(usuario, CLAVE);
        String cambio = SesionActual.getTokenCambio();
        usuario.setDebeCambiarContrasena(false);
        usuario.setContrasenaTemporalHasta(0);
        assertEquals(SesionActual.Acceso.NORMAL, SesionActual.autenticar(usuario, CLAVE));
        assertNull(SesionActual.getTokenCambio());
        assertEquals(-1, SesionActual.versionCambio(42, cambio));
    }
    @Test public void claveIncorrectaEstadosNoActivosYMetadatosIncoherentesNoAbrenSesion() {
        assertEquals(SesionActual.Acceso.CREDENCIALES_INCORRECTAS, SesionActual.autenticar(usuario, "incorrecta"));
        for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA, "DESCONOCIDO"}) {
            usuario.setEstadoCuenta(estado);
            assertEquals(SesionActual.Acceso.CUENTA_NO_ACTIVA, SesionActual.autenticar(usuario, CLAVE));
            assertNull(SesionActual.getToken());
        }
        usuario.setEstadoCuenta(Usuario.ACTIVA);
        // Caducidad sin obligación de cambio: datos incoherentes, no se concede nada.
        usuario.setContrasenaTemporalHasta(Long.MAX_VALUE);
        assertEquals(SesionActual.Acceso.TEMPORAL_CADUCADA, SesionActual.autenticar(usuario, CLAVE));
        assertNull(SesionActual.getToken());
        assertNull(SesionActual.getTokenCambio());
    }
    @Test public void recordatoriosNecesitanVersionPeroNoCreanSesion() {
        assertTrue(SesionActual.permiteAcceso(usuario, 0));
        assertFalse(SesionActual.permiteAcceso(usuario, -1));
        usuario.setVersionCredenciales(1);
        assertFalse(SesionActual.permiteAcceso(usuario, 0));
        assertNull(SesionActual.getToken());
    }
}
