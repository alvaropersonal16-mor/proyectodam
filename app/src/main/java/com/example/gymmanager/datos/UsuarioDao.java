package com.example.gymmanager.datos;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.gymmanager.modelo.Usuario;

import java.util.List;

@Dao
public interface UsuarioDao {

    @Insert
    long insertar(Usuario usuario);

    // Solo se normalizan para comparar en el registro; no se cambian los correos guardados.
    @Query("SELECT email FROM usuarios")
    List<String> obtenerEmails();

    @Query("SELECT * FROM usuarios WHERE esAdministrador = 0 AND estadoCuenta = 'PENDIENTE' "
            + "ORDER BY nombre, idUsuario")
    List<Usuario> obtenerSolicitudesPendientes();

    // Solo cambia el estado; conserva los demás campos y no permite resolver dos veces.
    @Query("UPDATE usuarios SET estadoCuenta = :estado WHERE idUsuario = :idUsuario "
            + "AND esAdministrador = 0 AND estadoCuenta = 'PENDIENTE'")
    int resolverSolicitudPendiente(int idUsuario, String estado);

    // Solo clientes activos. La versión esperada evita pisar un cambio hecho a la vez por otro.
    // Incrementar versionCredenciales invalida sus sesiones y la temporal anterior.
    @Query("UPDATE usuarios SET contrasenaHash = :hash, salContrasena = :sal, "
            + "debeCambiarContrasena = 1, contrasenaTemporalHasta = :caducidad, "
            + "versionCredenciales = versionCredenciales + 1 "
            + "WHERE idUsuario = :idUsuario AND esAdministrador = 0 AND estadoCuenta = 'ACTIVA' "
            + "AND versionCredenciales = :versionEsperada")
    int emitirContrasenaTemporal(int idUsuario, String hash, String sal, long caducidad,
                                 int versionEsperada);

    // Solo funciona una vez por temporal: tras el cambio la versión ya no coincide.
    @Query("UPDATE usuarios SET contrasenaHash = :hash, salContrasena = :sal, "
            + "debeCambiarContrasena = 0, contrasenaTemporalHasta = 0, "
            + "versionCredenciales = versionCredenciales + 1 "
            + "WHERE idUsuario = :idUsuario AND estadoCuenta = 'ACTIVA' "
            + "AND debeCambiarContrasena = 1 AND contrasenaTemporalHasta > :ahora "
            + "AND versionCredenciales = :versionEsperada")
    int completarCambioContrasena(int idUsuario, String hash, String sal, long ahora,
                                  int versionEsperada);

    @Nullable
    @Query("SELECT * FROM usuarios WHERE email = :email")
    Usuario buscarPorEmail(String email);

    @Nullable
    @Query("SELECT * FROM usuarios WHERE idUsuario = :idUsuario")
    Usuario buscarPorId(int idUsuario);

    // Punto de entrada para un futuro lector de QR: identifica al usuario por su código.
    @Nullable
    @Query("SELECT * FROM usuarios WHERE codigoQr = :codigoQr")
    Usuario buscarPorCodigoQr(String codigoQr);

    @Query("SELECT * FROM usuarios WHERE esAdministrador = 0 ORDER BY nombre")
    List<Usuario> obtenerClientes();

    @Query("SELECT * FROM usuarios WHERE esAdministrador = 0 "
            + "AND (nombre LIKE '%' || :texto || '%' OR email LIKE '%' || :texto || '%') "
            + "ORDER BY nombre")
    List<Usuario> buscarClientes(String texto);
}
