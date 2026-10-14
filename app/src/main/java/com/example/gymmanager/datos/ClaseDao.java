package com.example.gymmanager.datos;

import androidx.annotation.Nullable;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.example.gymmanager.modelo.Clase;

import java.util.List;

@Dao
public interface ClaseDao {

    @Insert
    long insertar(Clase clase);

    // La fecha se guarda como texto dd/MM/yyyy; se ordena por año, mes, día y hora.
    @Query("SELECT * FROM clases ORDER BY substr(fecha, 7, 4), substr(fecha, 4, 2), "
            + "substr(fecha, 1, 2), hora")
    List<Clase> obtenerTodas();

    @Nullable
    @Query("SELECT * FROM clases WHERE idClase = :idClase")
    Clase buscarPorId(int idClase);

    @Nullable
    @Query("SELECT * FROM clases WHERE nombre = :nombre AND fecha = :fecha AND hora = :hora "
            + "ORDER BY idClase LIMIT 1")
    Clase buscarPorNombreFechaHora(String nombre, String fecha, String hora);

    @Update
    void actualizar(Clase clase);

    @Delete
    void eliminar(Clase clase);
}
