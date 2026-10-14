package com.example.gymmanager.datos;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;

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
            ).addCallback(new RoomDatabase.Callback() {
                @Override
                public void onCreate(@NonNull SupportSQLiteDatabase baseDatos) {
                    super.onCreate(baseDatos);
                    // Solo al crear la BD: una clase editada o eliminada no reaparece.
                    crearClaseDemoSiNoExiste(baseDatos);
                }

                @Override
                public void onOpen(@NonNull SupportSQLiteDatabase baseDatos) {
                    super.onOpen(baseDatos);
                    crearUsuarioDemoSiNoExiste(baseDatos, "Administrador de demostración",
                            "admin@gymmanager.test", "Admin123!", true);
                    crearUsuarioDemoSiNoExiste(baseDatos, "Cliente de demostración",
                            "cliente@gymmanager.test", "Cliente123!", false);
                    // Segundo cliente para probar reservas entre varios usuarios.
                    crearUsuarioDemoSiNoExiste(baseDatos, "Cliente Pruebas",
                            "cliente2@gymmanager.test", "Cliente123!", false);
                }
            }).build();
        }
        return instancia;
    }

    private static void crearUsuarioDemoSiNoExiste(SupportSQLiteDatabase baseDatos,
                                                    String nombre, String email,
                                                    String contrasena, boolean esAdministrador) {
        try (Cursor cursor = baseDatos.query(
                "SELECT idUsuario FROM usuarios WHERE email = ?", new Object[]{email})) {
            if (cursor.moveToFirst()) {
                return;
            }
        }

        String sal = SeguridadContrasenas.generarSal();
        ContentValues valores = new ContentValues();
        valores.put("nombre", nombre);
        valores.put("email", email);
        valores.put("telefono", "");
        valores.put("contrasenaHash", SeguridadContrasenas.generarHash(contrasena, sal));
        valores.put("salContrasena", sal);
        valores.put("esAdministrador", esAdministrador ? 1 : 0);

        // Conserva el usuario existente si otra apertura ya ha insertado el mismo email.
        baseDatos.insert("usuarios", SQLiteDatabase.CONFLICT_IGNORE, valores);
    }

    private static void crearClaseDemoSiNoExiste(SupportSQLiteDatabase baseDatos) {
        try (Cursor cursor = baseDatos.query(
                "SELECT idClase FROM clases WHERE nombre = ? AND fecha = ? AND hora = ? LIMIT 1",
                new Object[]{"Yoga", "12/10/2026", "18:00"})) {
            if (cursor.moveToFirst()) {
                return;
            }
        }

        ContentValues valores = new ContentValues();
        valores.put("nombre", "Yoga");
        valores.put("fecha", "12/10/2026");
        valores.put("hora", "18:00");
        valores.put("capacidad", 15);
        baseDatos.insert("clases", SQLiteDatabase.CONFLICT_ABORT, valores);
    }

    public abstract UsuarioDao usuarioDao();

    public abstract ClaseDao claseDao();

    public abstract ReservaDao reservaDao();
}
