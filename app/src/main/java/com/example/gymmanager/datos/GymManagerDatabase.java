package com.example.gymmanager.datos;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.example.gymmanager.BuildConfig;
import com.example.gymmanager.logica.CodigoQr;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Acceso;
import com.example.gymmanager.modelo.Bono;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SeguridadContrasenas;

import java.util.ArrayList;
import java.util.List;

@Database(
        entities = {Usuario.class, Clase.class, Reserva.class, Bono.class, Acceso.class},
        version = 6,
        exportSchema = false
)
public abstract class GymManagerDatabase extends RoomDatabase {

    private static GymManagerDatabase instancia;

    public static final Migration MIGRACION_5_6 = new Migration(5, 6) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase baseDatos) {
            baseDatos.execSQL("CREATE TABLE IF NOT EXISTS accesos ("
                    + "idAcceso INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "idUsuario INTEGER NOT NULL, tipo TEXT NOT NULL, "
                    + "fechaHoraMillis INTEGER NOT NULL, idLectura TEXT NOT NULL, "
                    + "FOREIGN KEY(idUsuario) REFERENCES usuarios(idUsuario) "
                    + "ON UPDATE NO ACTION ON DELETE NO ACTION)");
            baseDatos.execSQL("CREATE INDEX IF NOT EXISTS index_accesos_idUsuario ON accesos(idUsuario)");
            baseDatos.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_accesos_idLectura ON accesos(idLectura)");
        }
    };

    // Solo añade la tabla de bonos; no altera usuarios, clases ni reservas existentes.
    public static final Migration MIGRACION_4_5 = new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase baseDatos) {
            baseDatos.execSQL("CREATE TABLE IF NOT EXISTS bonos ("
                    + "idBono INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "idUsuario INTEGER NOT NULL, tipo TEXT NOT NULL, "
                    + "fechaInicio TEXT NOT NULL, fechaFin TEXT NOT NULL, "
                    + "importePagadoCentimos INTEGER NOT NULL, "
                    + "FOREIGN KEY(idUsuario) REFERENCES usuarios(idUsuario) "
                    + "ON UPDATE NO ACTION ON DELETE NO ACTION)");
            baseDatos.execSQL("CREATE INDEX IF NOT EXISTS index_bonos_idUsuario ON bonos(idUsuario)");
        }
    };

    // Versión 1 a 2: añade el código del QR personal y se lo asigna a cada usuario que ya existe.
    // No borra nada: solo añade una columna, rellena los códigos y crea el índice único.
    public static final Migration MIGRACION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase baseDatos) {
            baseDatos.execSQL("ALTER TABLE usuarios ADD COLUMN codigoQr TEXT");
            asignarCodigosQrFaltantes(baseDatos);
            baseDatos.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_usuarios_codigoQr` "
                    + "ON `usuarios` (`codigoQr`)");
        }
    };

    // Añade el estado sin sustituir usuarios ni tocar sus contraseñas, QR o reservas.
    public static final Migration MIGRACION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase baseDatos) {
            baseDatos.execSQL("ALTER TABLE usuarios ADD COLUMN estadoCuenta TEXT NOT NULL DEFAULT 'ACTIVA'");
        }
    };

    public static final Migration MIGRACION_3_4 = new Migration(3, 4) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase baseDatos) {
            baseDatos.execSQL("ALTER TABLE usuarios ADD COLUMN debeCambiarContrasena INTEGER NOT NULL DEFAULT 0");
            baseDatos.execSQL("ALTER TABLE usuarios ADD COLUMN contrasenaTemporalHasta INTEGER NOT NULL DEFAULT 0");
            baseDatos.execSQL("ALTER TABLE usuarios ADD COLUMN versionCredenciales INTEGER NOT NULL DEFAULT 0");
        }
    };

    // synchronized evita que dos hilos creen la instancia al mismo tiempo.
    public static synchronized GymManagerDatabase obtenerInstancia(Context contexto) {
        if (instancia == null) {
            instancia = Room.databaseBuilder(
                    contexto.getApplicationContext(),
                    GymManagerDatabase.class,
                    "gymmanager.db"
            ).addMigrations(MIGRACION_1_2, MIGRACION_2_3, MIGRACION_3_4, MIGRACION_4_5, MIGRACION_5_6).addCallback(new RoomDatabase.Callback() {
                @Override
                public void onCreate(@NonNull SupportSQLiteDatabase baseDatos) {
                    super.onCreate(baseDatos);
                    // Solo al crear la BD: una clase editada o eliminada no reaparece.
                    crearClaseDemoSiNoExiste(baseDatos);
                }

                @Override
                public void onOpen(@NonNull SupportSQLiteDatabase baseDatos) {
                    super.onOpen(baseDatos);
                    crearUsuariosDemoSiEsDebug(baseDatos);
                    // Solo rellena los códigos que faltan; los que ya existen no se tocan.
                    asignarCodigosQrFaltantes(baseDatos);
                }
            }).build();
        }
        return instancia;
    }

    // En release no consulta ni inserta usuarios demo. Las cuentas existentes se conservan.
    static void crearUsuariosDemoSiEsDebug(SupportSQLiteDatabase baseDatos) {
        if (!BuildConfig.DEBUG) {
            return;
        }
        crearUsuarioDemoSiNoExiste(baseDatos, "Administrador de demostración",
                "admin@gymmanager.test", "Admin123!", true);
        crearUsuarioDemoSiNoExiste(baseDatos, "Cliente de demostración",
                "cliente@gymmanager.test", "Cliente123!", false);
        // Segundo cliente para probar reservas entre varios usuarios.
        crearUsuarioDemoSiNoExiste(baseDatos, "Cliente Pruebas",
                "cliente2@gymmanager.test", "Cliente123!", false);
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
        valores.put("codigoQr", CodigoQr.generarCodigo());

        // Conserva el usuario existente si otra apertura ya ha insertado el mismo email.
        baseDatos.insert("usuarios", SQLiteDatabase.CONFLICT_IGNORE, valores);
    }

    // Reparación explícita e idempotente: asigna un código solo a los usuarios que no tienen
    // ninguno (codigoQr IS NULL). Nunca cambia un código ya asignado.
    public static void asignarCodigosQrFaltantes(SupportSQLiteDatabase baseDatos) {
        List<Integer> usuariosSinCodigo = new ArrayList<>();
        try (Cursor cursor = baseDatos.query(
                "SELECT idUsuario FROM usuarios WHERE codigoQr IS NULL")) {
            while (cursor.moveToNext()) {
                usuariosSinCodigo.add(cursor.getInt(0));
            }
        }
        for (int idUsuario : usuariosSinCodigo) {
            baseDatos.execSQL("UPDATE usuarios SET codigoQr = ? WHERE idUsuario = ? "
                    + "AND codigoQr IS NULL", new Object[]{CodigoQr.generarCodigo(), idUsuario});
        }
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

    public abstract BonoDao bonoDao();

    public abstract AccesoDao accesoDao();
}
