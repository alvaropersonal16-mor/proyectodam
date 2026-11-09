package com.example.gymmanager.datos;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;
import com.example.gymmanager.modelo.Acceso;
import java.util.List;

@Dao
public interface AccesoDao {
    @Insert long insertar(Acceso acceso);

    @Nullable
    @Query("SELECT * FROM accesos WHERE idUsuario = :idUsuario ORDER BY idAcceso DESC LIMIT 1")
    Acceso obtenerUltimo(int idUsuario);

    @Nullable
    @Query("SELECT * FROM accesos WHERE idLectura = :idLectura LIMIT 1")
    Acceso buscarPorLectura(String idLectura);

    @Query("SELECT * FROM accesos WHERE idUsuario = :idUsuario ORDER BY idAcceso")
    List<Acceso> obtenerPorUsuario(int idUsuario);
}
