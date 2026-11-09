package com.example.gymmanager.datos;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.gymmanager.modelo.Acceso;
import org.junit.*;
import org.junit.runner.RunWith;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import static org.junit.Assert.*;

// Archivo exclusivo: esquema v5 anterior con datos en sus cuatro tablas.
@RunWith(AndroidJUnit4.class)
public class MigracionAccesosTest {
    private static final String ARCHIVO = "migracion_accesos_35_5.db";
    private static final String[] TABLAS = {"usuarios", "clases", "reservas", "bonos"};
    private Context contexto;
    private GymManagerDatabase bd;
    private List<String> originales;

    @Before public void crearVersion5() {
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
            anterior.execSQL("CREATE TABLE bonos (idBono INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "idUsuario INTEGER NOT NULL, tipo TEXT NOT NULL, fechaInicio TEXT NOT NULL, fechaFin TEXT NOT NULL, "
                    + "importePagadoCentimos INTEGER NOT NULL, FOREIGN KEY(idUsuario) REFERENCES usuarios(idUsuario) "
                    + "ON UPDATE NO ACTION ON DELETE NO ACTION)");
            anterior.execSQL("CREATE INDEX index_bonos_idUsuario ON bonos(idUsuario)");
            anterior.execSQL("INSERT INTO usuarios VALUES (7, 'Admin anterior', 'admin@acceso.test', NULL, 'hash-a', 'sal-a', "
                    + "1, 'gymmanager:qr:12345678-1234-4234-8234-123456789abc', 'ACTIVA', 0, 0, 3)");
            anterior.execSQL("INSERT INTO usuarios VALUES (42, 'Cliente anterior', 'cliente@acceso.test', '600000042', 'hash-c', 'sal-c', "
                    + "0, 'gymmanager:qr:22345678-1234-4234-8234-123456789abc', 'RECHAZADA', 1, 2000000000000, 8)");
            anterior.execSQL("INSERT INTO clases VALUES (11, 'Yoga anterior', '25/10/2035', '19:00', 5)");
            anterior.execSQL("INSERT INTO reservas VALUES (31, 42, 11)");
            anterior.execSQL("INSERT INTO bonos VALUES (17, 42, 'MENSUAL', '2026-10-01', '2026-11-01', 3050)");
            anterior.execSQL("INSERT INTO bonos VALUES (18, 42, 'ANUAL', '2026-11-01', '2027-11-01', 3000000000)");
            anterior.setVersion(5);
            originales = new ArrayList<>();
            for (String tabla : TABLAS) {
                try (Cursor filas = anterior.rawQuery("SELECT * FROM " + tabla + " ORDER BY 1", null)) {
                    copiar(filas, originales);
                }
            }
        }
    }

    private void abrir() {
        bd = Room.databaseBuilder(contexto, GymManagerDatabase.class, ARCHIVO)
                .addMigrations(GymManagerDatabase.MIGRACION_5_6).build();
        bd.getOpenHelper().getWritableDatabase(); // Room valida el esquema real completo.
    }

    @After public void limpiar() {
        if (bd != null) bd.close();
        contexto.deleteDatabase(ARCHIVO);
    }

    @Test public void migraYReabreSinPerderNingunCampoNiHistorial() {
        abrir();
        comprobar();
        assertTrue(bd.accesoDao().obtenerPorUsuario(42).isEmpty());
        bd.close();
        abrir();
        comprobar();
    }

    @Test public void movimientosPersistenConFechaLongYNoPermitenLecturaDuplicadaNiUsuarioInexistente() {
        abrir();
        Acceso acceso = new Acceso();
        acceso.idUsuario = 42;
        acceso.tipo = Acceso.SALIDA;
        acceso.fechaHoraMillis = 2200000000000L;
        acceso.idLectura = UUID.randomUUID().toString();
        long id = bd.accesoDao().insertar(acceso);
        bd.close();
        abrir();
        Acceso guardado = bd.accesoDao().obtenerUltimo(42);
        assertEquals(id, guardado.idAcceso);
        assertEquals(Acceso.SALIDA, guardado.tipo);
        assertEquals(2200000000000L, guardado.fechaHoraMillis);
        assertEquals(acceso.idLectura, guardado.idLectura);
        assertThrows(RuntimeException.class, () -> bd.accesoDao().insertar(acceso));
        acceso.idLectura = UUID.randomUUID().toString();
        acceso.idUsuario = 999;
        assertThrows(RuntimeException.class, () -> bd.accesoDao().insertar(acceso));
        comprobar();
    }

    private void comprobar() {
        SupportSQLiteDatabase sqlite = bd.getOpenHelper().getWritableDatabase();
        assertEquals(6, sqlite.getVersion());
        List<String> posteriores = new ArrayList<>();
        for (String tabla : TABLAS) {
            try (Cursor filas = sqlite.query("SELECT * FROM " + tabla + " ORDER BY 1")) { copiar(filas, posteriores); }
        }
        assertEquals(originales, posteriores);
        assertTrue(bd.reservaDao().existeReserva(42, 11));
        assertEquals(2, bd.bonoDao().obtenerHistorial(42).size());
        try (Cursor resultado = sqlite.query("PRAGMA foreign_key_check")) { assertFalse(resultado.moveToFirst()); }
        try (Cursor resultado = sqlite.query("PRAGMA integrity_check")) {
            assertTrue(resultado.moveToFirst());
            assertEquals("ok", resultado.getString(0));
        }
    }

    private static void copiar(Cursor filas, List<String> destino) {
        while (filas.moveToNext()) {
            for (int i = 0; i < filas.getColumnCount(); i++) destino.add(filas.isNull(i) ? null : filas.getString(i));
        }
    }
}
