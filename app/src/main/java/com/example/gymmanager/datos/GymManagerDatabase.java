package com.example.gymmanager.datos;

import android.content.Context;

import androidx.room.Database;
import androidx.room.Room;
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

    private static GymManagerDatabase instancia;

    // synchronized evita que dos hilos creen la instancia al mismo tiempo.
    public static synchronized GymManagerDatabase obtenerInstancia(Context contexto) {
        if (instancia == null) {
            instancia = Room.databaseBuilder(
                    contexto.getApplicationContext(),
                    GymManagerDatabase.class,
                    "gymmanager.db"
            ).build();
        }
        return instancia;
    }

    public abstract UsuarioDao usuarioDao();

    public abstract ClaseDao claseDao();

    public abstract ReservaDao reservaDao();
}
