package com.example.gymmanager.datos;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.seguridad.SeguridadContrasenas;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

// Archivo exclusivo de prueba. Nunca abre gymmanager.db ni utiliza los callbacks de demostración.
@RunWith(AndroidJUnit4.class)
public class MigracionEstadoCuentaTest {

    private static final String ARCHIVO = "migracion_estado_cuenta_prueba.db";
    private Context contexto;
    private GymManagerDatabase baseDatos;
    private String sal;
    private String hash;
    private static final String QR = "gymmanager:qr:12345678-1234-1234-1234-123456789abc";

    protected int versionInicial() { return 2; }
    protected String estadoClienteAnterior() { return Usuario.ACTIVA; }

    @Before
    public void crearVersion2() {
        contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        contexto.deleteDatabase(ARCHIVO);
        sal = SeguridadContrasenas.generarSal();
        hash = SeguridadContrasenas.generarHash("Clave anterior 34!", sal);
        // Reproduce las tres tablas y todos sus índices en la versión 2.
        try (SQLiteDatabase anterior = SQLiteDatabase.openOrCreateDatabase(
                contexto.getDatabasePath(ARCHIVO), null)) {
            anterior.execSQL("CREATE TABLE usuarios (idUsuario INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                    + "nombre TEXT, email TEXT, telefono TEXT, contrasenaHash TEXT, salContrasena TEXT, "
                    + "esAdministrador INTEGER NOT NULL, codigoQr TEXT)");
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
            anterior.execSQL("INSERT INTO usuarios VALUES (7, 'Admin anterior', 'admin@prueba.test', '600000007', ?, ?, 1, 'qr-admin-anterior')",
                    new Object[]{hash, sal});
            anterior.execSQL("INSERT INTO usuarios VALUES (42, 'Cliente anterior', 'cliente@prueba.test', '600000042', ?, ?, 0, ?)",
                    new Object[]{hash, sal, QR});
            anterior.execSQL("INSERT INTO clases VALUES (11, 'Yoga anterior', '25/10/2035', '19:00', 5)");
            anterior.execSQL("INSERT INTO reservas VALUES (31, 42, 11)");
            if (versionInicial() == 3) {
                anterior.execSQL("ALTER TABLE usuarios ADD COLUMN estadoCuenta TEXT NOT NULL DEFAULT 'ACTIVA'");
                anterior.execSQL("UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = 42",
                        new Object[]{estadoClienteAnterior()});
            }
            anterior.setVersion(versionInicial());
        }
    }

    private GymManagerDatabase abrir() {
        return Room.databaseBuilder(contexto, GymManagerDatabase.class, ARCHIVO)
                .addMigrations(GymManagerDatabase.MIGRACION_1_2, GymManagerDatabase.MIGRACION_2_3, GymManagerDatabase.MIGRACION_3_4, GymManagerDatabase.MIGRACION_4_5, GymManagerDatabase.MIGRACION_5_6)
                .build();
    }

    @After
    public void cerrar() {
        if (baseDatos != null) {
            baseDatos.close();
        }
        contexto.deleteDatabase(ARCHIVO);
    }

    @Test
    public void migraVersion2RealConservaIdentidadCredencialesQrClasesYReservas() {
        baseDatos = abrir();
        comprobarDatos();
        // La segunda apertura no debe volver a transformar datos ni credenciales.
        baseDatos.close();
        baseDatos = abrir();
        comprobarDatos();
    }

    private void comprobarDatos() {
        SupportSQLiteDatabase sqlite = baseDatos.getOpenHelper().getWritableDatabase();
        assertEquals(6, sqlite.getVersion()); // Room valida el esquema al abrir.
        for (int id : new int[]{7, 42}) {
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(id);
            assertEquals(id, usuario.getIdUsuario());
            assertEquals(id == 42 ? estadoClienteAnterior() : Usuario.ACTIVA, usuario.getEstadoCuenta());
            assertFalse(usuario.getDebeCambiarContrasena());
            assertEquals(0L, usuario.getContrasenaTemporalHasta());
            assertEquals(0, usuario.getVersionCredenciales());
            assertEquals(id == 7, usuario.getEsAdministrador());
            assertEquals(hash, usuario.getContrasenaHash());
            assertEquals(sal, usuario.getSalContrasena());
            assertTrue(SeguridadContrasenas.comprobarContrasena("Clave anterior 34!",
                    usuario.getContrasenaHash(), usuario.getSalContrasena()));
            assertFalse(SeguridadContrasenas.comprobarContrasena("Incorrecta",
                    usuario.getContrasenaHash(), usuario.getSalContrasena()));
        }
        Usuario cliente = baseDatos.usuarioDao().buscarPorId(42);
        assertEquals("Cliente anterior", cliente.getNombre());
        assertEquals("cliente@prueba.test", cliente.getEmail());
        assertEquals("600000042", cliente.getTelefono());
        assertEquals(QR, cliente.getCodigoQr());
        Usuario admin = baseDatos.usuarioDao().buscarPorId(7);
        assertEquals("Admin anterior", admin.getNombre());
        assertEquals("admin@prueba.test", admin.getEmail());
        assertEquals("600000007", admin.getTelefono());
        assertEquals("qr-admin-anterior", admin.getCodigoQr());
        assertEquals(42, baseDatos.usuarioDao().buscarPorCodigoQr(QR).getIdUsuario());
        Reserva reserva = baseDatos.reservaDao().obtenerPorUsuario(42).get(0);
        assertEquals(31, reserva.getIdReserva());
        assertEquals(42, reserva.getIdUsuario());
        assertEquals(11, reserva.getIdClase());
        assertEquals("Yoga anterior", baseDatos.claseDao().buscarPorId(11).getNombre());
        assertEquals("25/10/2035", baseDatos.claseDao().buscarPorId(11).getFecha());
        assertEquals("19:00", baseDatos.claseDao().buscarPorId(11).getHora());
        assertEquals(5, baseDatos.claseDao().buscarPorId(11).getCapacidad());
        for (String tabla : new String[]{"usuarios", "clases", "reservas"}) {
            try (Cursor cursor = sqlite.query("SELECT COUNT(*) FROM " + tabla)) {
                assertTrue(cursor.moveToFirst());
                assertEquals("usuarios".equals(tabla) ? 2 : 1, cursor.getInt(0));
            }
        }
        try (Cursor cursor = sqlite.query("PRAGMA foreign_key_check")) {
            assertFalse(cursor.moveToFirst());
        }
        try (Cursor cursor = sqlite.query("PRAGMA integrity_check")) {
            assertTrue(cursor.moveToFirst());
            assertEquals("ok", cursor.getString(0));
        }
    }

    @Test
    public void estadoNoNuloConDefaultActivaYPermiteInsertarPendientes() {
        baseDatos = abrir();
        SupportSQLiteDatabase sqlite = baseDatos.getOpenHelper().getWritableDatabase();
        boolean encontrada = false;
        try (Cursor cursor = sqlite.query("PRAGMA table_info(usuarios)")) {
            while (cursor.moveToNext()) {
                if ("estadoCuenta".equals(cursor.getString(cursor.getColumnIndexOrThrow("name")))) {
                    encontrada = true;
                    assertEquals("TEXT", cursor.getString(cursor.getColumnIndexOrThrow("type")));
                    assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow("notnull")));
                    assertEquals("'ACTIVA'", cursor.getString(cursor.getColumnIndexOrThrow("dflt_value")));
                }
            }
        }
        assertTrue(encontrada);
        Usuario nuevo = new Usuario();
        nuevo.setEmail("pendiente@prueba.test");
        nuevo.setEstadoCuenta(Usuario.PENDIENTE);
        int id = (int) baseDatos.usuarioDao().insertar(nuevo);
        assertTrue(id > 42);
        Usuario guardado = baseDatos.usuarioDao().buscarPorId(id);
        assertEquals(Usuario.PENDIENTE, guardado.getEstadoCuenta());
        assertFalse(guardado.estaActiva());
        sqlite.execSQL("INSERT INTO usuarios (email, esAdministrador) VALUES ('default@prueba.test', 0)");
        assertTrue(baseDatos.usuarioDao().buscarPorEmail("default@prueba.test").estaActiva());
        Usuario porDefecto = baseDatos.usuarioDao().buscarPorEmail("default@prueba.test");
        assertFalse(porDefecto.getDebeCambiarContrasena());
        assertEquals(0L, porDefecto.getContrasenaTemporalHasta());
        assertEquals(0, porDefecto.getVersionCredenciales());
        int columnas = 0;
        try (Cursor cursor = sqlite.query("PRAGMA table_info(usuarios)")) {
            while (cursor.moveToNext()) {
                String nombre = cursor.getString(cursor.getColumnIndexOrThrow("name"));
                if (nombre.equals("debeCambiarContrasena") || nombre.equals("contrasenaTemporalHasta")
                        || nombre.equals("versionCredenciales")) {
                    columnas++;
                    assertEquals("INTEGER", cursor.getString(cursor.getColumnIndexOrThrow("type")));
                    assertEquals(1, cursor.getInt(cursor.getColumnIndexOrThrow("notnull")));
                    assertEquals("0", cursor.getString(cursor.getColumnIndexOrThrow("dflt_value")));
                }
            }
        }
        assertEquals(3, columnas);
    }
}
