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

    @Nullable
    @Query("SELECT * FROM usuarios WHERE email = :email")
    Usuario buscarPorEmail(String email);

    @Nullable
    @Query("SELECT * FROM usuarios WHERE idUsuario = :idUsuario")
    Usuario buscarPorId(int idUsuario);

    @Query("SELECT * FROM usuarios WHERE esAdministrador = 0 ORDER BY nombre")
    List<Usuario> obtenerClientes();

    @Query("SELECT * FROM usuarios WHERE esAdministrador = 0 "
            + "AND (nombre LIKE '%' || :texto || '%' OR email LIKE '%' || :texto || '%') "
            + "ORDER BY nombre")
    List<Usuario> buscarClientes(String texto);
}
