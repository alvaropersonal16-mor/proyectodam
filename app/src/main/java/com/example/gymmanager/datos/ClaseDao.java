package com.example.gymmanager.datos;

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

    @Query("SELECT * FROM clases ORDER BY fecha, hora")
    List<Clase> obtenerTodas();

    @Update
    void actualizar(Clase clase);

    @Delete
    void eliminar(Clase clase);
}
