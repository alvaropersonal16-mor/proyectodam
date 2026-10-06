package com.example.gymmanager.datos;

import androidx.room.Database;
import androidx.room.RoomDatabase;

import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

@Database(
        entities = {Usuario.class, Clase.class, Reserva.class},
        version = 1,
        exportSchema = false
)
public abstract class GymManagerDatabase extends RoomDatabase {

    public abstract UsuarioDao usuarioDao();

    public abstract ClaseDao claseDao();

    public abstract ReservaDao reservaDao();
}
