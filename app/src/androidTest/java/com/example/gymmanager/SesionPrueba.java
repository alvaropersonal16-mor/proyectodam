package com.example.gymmanager;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;
import com.example.gymmanager.seguridad.SesionActual;

// Solo fixtures de pruebas. Las pruebas de seguridad llaman directamente a SesionActual.
public final class SesionPrueba {
    public static final String CLAVE = "Clave de sesion 34!";
    private static final String SAL = SeguridadContrasenas.generarSal();
    private static final String HASH = SeguridadContrasenas.generarHash(CLAVE, SAL);
    private SesionPrueba() { }

    public static void preparar(Usuario usuario) {
        usuario.setSalContrasena(SAL);
        usuario.setContrasenaHash(HASH);
    }

    public static String token(GymManagerDatabase db, int id) { return token(db, id, CLAVE); }

    public static synchronized String token(GymManagerDatabase db, int id, String clave) {
        Usuario usuario = db.usuarioDao().buscarPorId(id);
        if (SesionActual.esValida(usuario, SesionActual.getToken())) return SesionActual.getToken();
        return SesionActual.autenticar(usuario, clave) == SesionActual.Acceso.NORMAL
                ? SesionActual.getToken() : null;
    }
}
