package com.example.gymmanager.datos;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.gymmanager.modelo.Bono;
import java.util.List;

@Dao
public interface BonoDao {
    @Insert
    long insertar(Bono bono);

    @Nullable
    @Query("SELECT * FROM bonos WHERE idUsuario = :idUsuario ORDER BY fechaFin DESC, idBono DESC LIMIT 1")
    Bono obtenerUltimo(int idUsuario);

    @Query("SELECT * FROM bonos WHERE idUsuario = :idUsuario ORDER BY fechaInicio DESC, idBono DESC")
    List<Bono> obtenerHistorial(int idUsuario);

    @Nullable
    @Query("SELECT * FROM bonos WHERE idUsuario = :idUsuario AND fechaInicio <= :fecha "
            + "AND fechaFin > :fecha ORDER BY fechaInicio DESC, idBono DESC LIMIT 1")
    Bono obtenerActivo(int idUsuario, String fecha);

    @Query("SELECT EXISTS(SELECT 1 FROM bonos WHERE idUsuario = :idUsuario AND fechaFin <= :fecha)")
    boolean tieneBonosCaducados(int idUsuario, String fecha);

    @Nullable
    @Query("SELECT * FROM bonos WHERE idUsuario = :idUsuario AND fechaFin <= :fecha "
            + "ORDER BY fechaFin DESC, idBono DESC LIMIT 1")
    Bono obtenerUltimoCaducado(int idUsuario, String fecha);

    @Nullable
    @Query("SELECT * FROM bonos WHERE idUsuario = :idUsuario AND fechaInicio > :fecha "
            + "ORDER BY fechaInicio, idBono LIMIT 1")
    Bono obtenerProximo(int idUsuario, String fecha);
}
