package com.example.gymmanager.datos;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;
import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.gymmanager.logica.GestorBonos;
import com.example.gymmanager.modelo.Bono;
import com.example.gymmanager.modelo.EstadoBono;
import com.example.gymmanager.modelo.TipoBono;
import org.junit.*;
import org.junit.runner.RunWith;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.*;

// Esquema v4 sintético y archivo exclusivo de prueba. Nunca abre gymmanager.db.
@RunWith(AndroidJUnit4.class)
public class MigracionBonosTest {
    private static final String ARCHIVO = "migracion_bonos_35_1.db";
    private static final String[] TABLAS = {"usuarios", "clases", "reservas"};
    private Context contexto;
    private GymManagerDatabase bd;
    private List<String> datosAnteriores;

    @Before public void crearVersion4() {
        contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        contexto.deleteDatabase(ARCHIVO);
        try (SQLiteDatabase anterior = SQLiteDatabase.openOrCreateDatabase(contexto.getDatabasePath(ARCHIVO), null)) {
            anterior.execSQL("CREATE TABLE usuarios (idUsuario INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "nombre TEXT, email TEXT, telefono TEXT, contrasenaHash TEXT, salContrasena TEXT, "
                    + "esAdministrador INTEGER NOT NULL, codigoQr TEXT, estadoCuenta TEXT NOT NULL DEFAULT 'ACTIVA', "
                    + "debeCambiarContrasena INTEGER NOT NULL DEFAULT 0, contrasenaTemporalHasta INTEGER NOT NULL DEFAULT 0, "
                    + "versionCredenciales INTEGER NOT NULL DEFAULT 0)");
            anterior.execSQL("CREATE UNIQUE INDEX index_usuarios_email ON usuarios(email)");
            anterior.execSQL("CREATE UNIQUE INDEX index_usuarios_codigoQr ON usuarios(codigoQr)");
            anterior.execSQL("CREATE TABLE clases (idClase INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "nombre TEXT, fecha TEXT, hora TEXT, capacidad INTEGER NOT NULL)");
            anterior.execSQL("CREATE TABLE reservas (idReserva INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "idUsuario INTEGER NOT NULL, idClase INTEGER NOT NULL, "
                    + "FOREIGN KEY(idUsuario) REFERENCES usuarios(idUsuario) ON UPDATE NO ACTION ON DELETE NO ACTION, "
                    + "FOREIGN KEY(idClase) REFERENCES clases(idClase) ON UPDATE NO ACTION ON DELETE CASCADE)");
            anterior.execSQL("CREATE UNIQUE INDEX index_reservas_idUsuario_idClase ON reservas(idUsuario,idClase)");
            anterior.execSQL("CREATE INDEX index_reservas_idClase ON reservas(idClase)");
            anterior.execSQL("INSERT INTO usuarios VALUES (7, 'Admin', 'admin@prueba.test', '600000007', "
                    + "'hash-admin', 'sal-admin', 1, 'qr-admin', 'ACTIVA', 0, 0, 3)");
            anterior.execSQL("INSERT INTO usuarios VALUES (42, 'Cliente', 'cliente@prueba.test', '600000042', "
                    + "'hash-cliente', 'sal-cliente', 0, 'qr-cliente', 'RECHAZADA', 1, 2000000000000, 8)");
            anterior.execSQL("INSERT INTO clases VALUES (11, 'Yoga', '25/10/2035', '19:00', 5)");
            anterior.execSQL("INSERT INTO reservas VALUES (31, 42, 11)");
            anterior.setVersion(4);
            datosAnteriores = new ArrayList<>();
            for (String tabla : TABLAS) {
                try (Cursor cursor = anterior.rawQuery("SELECT * FROM " + tabla + " ORDER BY 1", null)) {
                    guardarFilas(cursor, datosAnteriores);
                }
            }
        }
    }

    private void abrir() {
        bd = Room.databaseBuilder(contexto, GymManagerDatabase.class, ARCHIVO)
                .addMigrations(GymManagerDatabase.MIGRACION_4_5, GymManagerDatabase.MIGRACION_5_6).build();
    }

    @After public void limpiar() {
        if (bd != null) bd.close();
        contexto.deleteDatabase(ARCHIVO);
    }

    @Test public void migracionYReaperturaConservanTodosLosCamposYRelaciones() {
        abrir();
        comprobarConservacion();
        assertTrue(bd.bonoDao().obtenerHistorial(42).isEmpty());
        assertEquals(EstadoBono.SIN_BONO, GestorBonos.obtenerEstado(bd, 42, LocalDate.of(2026, 10, 28)));
        bd.close();
        abrir();
        comprobarConservacion();
    }

    @Test public void tablaNuevaPersisteTipoFechasImporteLongYClaveAjena() {
        abrir();
        long importe = (long) Integer.MAX_VALUE + 999;
        Bono bono = GestorBonos.crearBono(42, TipoBono.ANUAL, LocalDate.of(2028, 2, 29), importe);
        long id = bd.bonoDao().insertar(bono);
        bd.close();
        abrir();
        Bono guardado = bd.bonoDao().obtenerUltimo(42);
        assertEquals(id, guardado.getIdBono());
        assertEquals(42, guardado.getIdUsuario());
        assertEquals(TipoBono.ANUAL, guardado.getTipo());
        assertEquals("2028-02-29", guardado.getFechaInicio());
        assertEquals("2029-02-28", guardado.getFechaFin());
        assertEquals(importe, guardado.getImportePagadoCentimos());
        Bono sinUsuario = GestorBonos.crearBono(999, TipoBono.MENSUAL, LocalDate.of(2026, 1, 1), 0);
        assertThrows(SQLiteConstraintException.class, () -> bd.bonoDao().insertar(sinUsuario));
        assertThrows(SQLiteConstraintException.class, () -> bd.getOpenHelper().getWritableDatabase()
                .execSQL("DELETE FROM usuarios WHERE idUsuario = 42"));
        comprobarConservacion();
    }

    private void comprobarConservacion() {
        SupportSQLiteDatabase sqlite = bd.getOpenHelper().getWritableDatabase();
        assertEquals(6, sqlite.getVersion()); // Al abrir, Room valida el esquema completo.
        List<String> posteriores = new ArrayList<>();
        for (String tabla : TABLAS) {
            try (Cursor cursor = sqlite.query("SELECT * FROM " + tabla + " ORDER BY 1")) {
                guardarFilas(cursor, posteriores);
            }
        }
        assertEquals(datosAnteriores, posteriores);
        assertTrue(bd.reservaDao().existeReserva(42, 11));
        try (Cursor cursor = sqlite.query("PRAGMA foreign_key_check")) { assertFalse(cursor.moveToFirst()); }
        try (Cursor cursor = sqlite.query("PRAGMA integrity_check")) {
            assertTrue(cursor.moveToFirst());
            assertEquals("ok", cursor.getString(0));
        }
    }

    private static void guardarFilas(Cursor cursor, List<String> destino) {
        while (cursor.moveToNext()) {
            for (int columna = 0; columna < cursor.getColumnCount(); columna++) {
                destino.add(cursor.isNull(columna) ? null : cursor.getString(columna));
            }
        }
    }
}
