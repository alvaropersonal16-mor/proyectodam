package com.example.gymmanager.datos;

import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;

import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import java.util.List;

@Dao
public interface ReservaDao {

    @Insert
    long insertar(Reserva reserva);

    @Delete
    void eliminar(Reserva reserva);

    @Query("SELECT * FROM reservas WHERE idUsuario = :idUsuario")
    List<Reserva> obtenerPorUsuario(int idUsuario);

    @Query("SELECT usuarios.* FROM usuarios "
            + "INNER JOIN reservas ON usuarios.idUsuario = reservas.idUsuario "
            + "WHERE reservas.idClase = :idClase ORDER BY usuarios.nombre")
    List<Usuario> obtenerUsuariosInscritos(int idClase);

    @Query("SELECT COUNT(*) FROM reservas WHERE idClase = :idClase")
    int contarPorClase(int idClase);

    @Query("SELECT EXISTS(SELECT 1 FROM reservas "
            + "WHERE idUsuario = :idUsuario AND idClase = :idClase)")
    boolean existeReserva(int idUsuario, int idClase);
}
