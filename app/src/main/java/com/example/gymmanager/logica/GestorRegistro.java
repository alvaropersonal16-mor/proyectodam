package com.example.gymmanager.logica;

import com.example.gymmanager.R;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;

// Se llama desde un hilo secundario, igual que los gestores de clases y reservas.
public final class GestorRegistro {

    private GestorRegistro() {
    }

    public static int registrar(GymManagerDatabase baseDatos, String nombre, String email,
                                String telefono, String contrasena, String confirmacion) {
        int error = ValidacionesRegistro.validar(nombre, email, telefono, contrasena, confirmacion);
        if (error != 0) {
            return error;
        }
        String correo = ValidacionesRegistro.normalizarEmail(email);
        return baseDatos.runInTransaction(() -> {
            // Java compara también correos antiguos con mayúsculas o espacios sin modificarlos.
            for (String existente : baseDatos.usuarioDao().obtenerEmails()) {
                if (correo.equals(ValidacionesRegistro.normalizarEmail(existente))) {
                    return R.string.registro_email_existente;
                }
            }
            Usuario usuario = new Usuario();
            usuario.setNombre(nombre.trim());
            usuario.setEmail(correo);
            usuario.setTelefono(telefono.trim());
            String sal = SeguridadContrasenas.generarSal();
            usuario.setSalContrasena(sal);
            usuario.setContrasenaHash(SeguridadContrasenas.generarHash(contrasena, sal));
            usuario.setCodigoQr(CodigoQr.generarCodigo());
            // El formulario no recibe ni decide estos valores.
            usuario.setEsAdministrador(false);
            usuario.setEstadoCuenta(Usuario.PENDIENTE);
            baseDatos.usuarioDao().insertar(usuario);
            return R.string.registro_correcto;
        });
    }
}
