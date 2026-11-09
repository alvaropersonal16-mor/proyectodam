package com.example.gymmanager.datos;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteConstraintException;
import android.database.sqlite.SQLiteDatabase;

import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.logica.CodigoQr;
import com.example.gymmanager.modelo.Usuario;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

// Prueba la cadena 1 -> 2 -> 3 con una base de datos TEMPORAL que reproduce el esquema real
// de la versión 1 (copiado de gymmanager.db). No abre ni modifica gymmanager.db:
// usa su propio archivo, "migracion_prueba.db", que se borra antes y después.
@RunWith(AndroidJUnit4.class)
public class MigracionCodigoQrTest {

    private static final String NOMBRE_BD = "migracion_prueba.db";

    private Context contexto;
    private GymManagerDatabase baseDatos;

    @Before
    public void crearBaseDatosVersion1() {
        contexto = InstrumentationRegistry.getInstrumentation().getTargetContext();
        borrarArchivosDePrueba();

        SQLiteDatabase v1 = SQLiteDatabase.openOrCreateDatabase(
                contexto.getDatabasePath(NOMBRE_BD), null);
        // Esquema exacto de la versión 1 (tal y como lo creó Room).
        v1.execSQL("CREATE TABLE `usuarios` (`idUsuario` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                + "`nombre` TEXT, `email` TEXT, `telefono` TEXT, `contrasenaHash` TEXT, "
                + "`salContrasena` TEXT, `esAdministrador` INTEGER NOT NULL)");
        v1.execSQL("CREATE UNIQUE INDEX `index_usuarios_email` ON `usuarios` (`email`)");
        v1.execSQL("CREATE TABLE `clases` (`idClase` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                + "`nombre` TEXT, `fecha` TEXT, `hora` TEXT, `capacidad` INTEGER NOT NULL)");
        v1.execSQL("CREATE TABLE `reservas` (`idReserva` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, "
                + "`idUsuario` INTEGER NOT NULL, `idClase` INTEGER NOT NULL, "
                + "FOREIGN KEY(`idUsuario`) REFERENCES `usuarios`(`idUsuario`) ON UPDATE NO ACTION ON DELETE NO ACTION , "
                + "FOREIGN KEY(`idClase`) REFERENCES `clases`(`idClase`) ON UPDATE NO ACTION ON DELETE CASCADE )");
        v1.execSQL("CREATE UNIQUE INDEX `index_reservas_idUsuario_idClase` ON `reservas` (`idUsuario`, `idClase`)");
        v1.execSQL("CREATE INDEX `index_reservas_idClase` ON `reservas` (`idClase`)");
        v1.execSQL("CREATE TABLE room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        v1.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) "
                + "VALUES(42, '943b62cf335706b0fb038fa56580fb5b')");

        insertarUsuario(v1, "Administrador de demostración", "admin@gymmanager.test", 1);
        insertarUsuario(v1, "Cliente de demostración", "cliente@gymmanager.test", 0);
        insertarUsuario(v1, "Cliente Pruebas", "cliente2@gymmanager.test", 0);
        v1.execSQL("INSERT INTO clases (nombre, fecha, hora, capacidad) VALUES "
                + "('Yoga','12/10/2026','18:00',15), ('SPINNING','28/10/2026','23:20',25), "
                + "('Cross training','14/10/2026','21:15',10)");
        v1.execSQL("INSERT INTO reservas (idUsuario, idClase) VALUES (2, 2), (3, 3)");
        v1.setVersion(1);
        v1.close();
    }

    private void insertarUsuario(SQLiteDatabase v1, String nombre, String email, int admin) {
        ContentValues valores = new ContentValues();
        valores.put("nombre", nombre);
        valores.put("email", email);
        valores.put("telefono", "");
        valores.put("contrasenaHash", "hash-de-" + email);
        valores.put("salContrasena", "sal-de-" + email);
        valores.put("esAdministrador", admin);
        v1.insert("usuarios", null, valores);
    }

    @After
    public void limpiar() {
        if (baseDatos != null && baseDatos.isOpen()) {
            baseDatos.close();
        }
        borrarArchivosDePrueba();
    }

    private void borrarArchivosDePrueba() {
        File archivo = contexto.getDatabasePath(NOMBRE_BD);
        contexto.deleteDatabase(archivo.getName());
    }

    // Abre la base con Room y la migración, igual que la app (sin los usuarios de demostración).
    private GymManagerDatabase abrirConMigracion() {
        return Room.databaseBuilder(contexto, GymManagerDatabase.class, NOMBRE_BD)
                .addMigrations(GymManagerDatabase.MIGRACION_1_2, GymManagerDatabase.MIGRACION_2_3, GymManagerDatabase.MIGRACION_3_4, GymManagerDatabase.MIGRACION_4_5, GymManagerDatabase.MIGRACION_5_6)
                .build();
    }

    private int contar(SupportSQLiteDatabase bd, String tabla) {
        try (Cursor cursor = bd.query("SELECT COUNT(*) FROM " + tabla)) {
            cursor.moveToFirst();
            return cursor.getInt(0);
        }
    }

    @Test
    public void migracionAsignaUnCodigoDistintoACadaUsuarioYConservaLosDatos() {
        baseDatos = abrirConMigracion();
        SupportSQLiteDatabase bd = baseDatos.getOpenHelper().getWritableDatabase();

        // Se conservan usuarios, clases y reservas.
        assertEquals(3, contar(bd, "usuarios"));
        assertEquals(3, contar(bd, "clases"));
        assertEquals(2, contar(bd, "reservas"));

        // Cada usuario tiene un código válido y distinto.
        Set<String> codigos = new HashSet<>();
        for (int idUsuario = 1; idUsuario <= 3; idUsuario++) {
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
            assertNotNull(usuario.getCodigoQr());
            assertTrue(CodigoQr.esCodigoValido(usuario.getCodigoQr()));
            codigos.add(usuario.getCodigoQr());
        }
        assertEquals(3, codigos.size());

        // Datos y contraseñas intactos.
        Usuario cliente = baseDatos.usuarioDao().buscarPorEmail("cliente@gymmanager.test");
        assertEquals("Cliente de demostración", cliente.getNombre());
        assertEquals("hash-de-cliente@gymmanager.test", cliente.getContrasenaHash());
        assertEquals("sal-de-cliente@gymmanager.test", cliente.getSalContrasena());
        assertEquals(false, cliente.getEsAdministrador());
        assertEquals(true, baseDatos.usuarioDao().buscarPorId(1).getEsAdministrador());

        // La reserva del cliente sigue siendo la misma.
        assertTrue(baseDatos.reservaDao().existeReserva(2, 2));
        assertTrue(baseDatos.reservaDao().existeReserva(3, 3));
        assertEquals(15, baseDatos.claseDao().buscarPorId(1).getCapacidad());
    }

    @Test
    public void esquemaTrasMigrarTieneColumnaYUnicoIndice() {
        baseDatos = abrirConMigracion();
        SupportSQLiteDatabase bd = baseDatos.getOpenHelper().getWritableDatabase();

        // Columna codigoQr: TEXT y admite nulos (igual que la entidad).
        boolean columnaEncontrada = false;
        try (Cursor cursor = bd.query("PRAGMA table_info(usuarios)")) {
            while (cursor.moveToNext()) {
                if ("codigoQr".equals(cursor.getString(cursor.getColumnIndexOrThrow("name")))) {
                    columnaEncontrada = true;
                    assertEquals("TEXT", cursor.getString(cursor.getColumnIndexOrThrow("type")));
                    assertEquals(0, cursor.getInt(cursor.getColumnIndexOrThrow("notnull")));
                }
            }
        }
        assertTrue(columnaEncontrada);

        // Índice único con el nombre que espera Room.
        boolean indiceUnico = false;
        try (Cursor cursor = bd.query("PRAGMA index_list(usuarios)")) {
            while (cursor.moveToNext()) {
                if ("index_usuarios_codigoQr".equals(
                        cursor.getString(cursor.getColumnIndexOrThrow("name")))) {
                    indiceUnico = cursor.getInt(cursor.getColumnIndexOrThrow("unique")) == 1;
                }
            }
        }
        assertTrue(indiceUnico);
        // Si el esquema no coincidiera con la entidad, Room habría lanzado una excepción al abrir.
        try (Cursor cursor = bd.query("PRAGMA integrity_check")) {
            cursor.moveToFirst();
            assertEquals("ok", cursor.getString(0));
        }
        assertEquals(6, bd.getVersion());
    }

    @Test
    public void elIndiceUnicoImpideRepetirUnCodigo() {
        baseDatos = abrirConMigracion();
        String codigoDelAdmin = baseDatos.usuarioDao().buscarPorId(1).getCodigoQr();
        SupportSQLiteDatabase bd = baseDatos.getOpenHelper().getWritableDatabase();

        try {
            bd.execSQL("UPDATE usuarios SET codigoQr = ? WHERE idUsuario = 2",
                    new Object[]{codigoDelAdmin});
            fail("Debería rechazar un código repetido");
        } catch (SQLiteConstraintException esperado) {
            // Correcto: dos usuarios no pueden compartir el mismo QR.
        }
    }

    @Test
    public void elCodigoNoCambiaAlCerrarYVolverAAbrirLaBase() {
        baseDatos = abrirConMigracion();
        String primero = baseDatos.usuarioDao().buscarPorId(2).getCodigoQr();
        baseDatos.close();

        // Segunda apertura: ya está en la versión 3, no se vuelve a migrar ni a asignar nada.
        baseDatos = abrirConMigracion();
        String segundo = baseDatos.usuarioDao().buscarPorId(2).getCodigoQr();
        assertEquals(primero, segundo);

        // Se puede identificar al usuario a partir del código (futuro lector).
        Usuario encontrado = baseDatos.usuarioDao().buscarPorCodigoQr(primero);
        assertEquals("cliente@gymmanager.test", encontrado.getEmail());
        assertNull(baseDatos.usuarioDao().buscarPorCodigoQr(CodigoQr.generarCodigo()));
    }

    @Test
    public void reparacionSoloRellenaLosCodigosVaciosYEsIdempotente() {
        baseDatos = abrirConMigracion();
        String codigoCliente = baseDatos.usuarioDao().buscarPorId(2).getCodigoQr();

        // Un usuario nuevo sin código (por ejemplo, insertado sin asignarlo).
        Usuario nuevo = new Usuario();
        nuevo.setNombre("Nuevo");
        nuevo.setEmail("nuevo@gymmanager.test");
        nuevo.setContrasenaHash("hash");
        nuevo.setSalContrasena("sal");
        int idNuevo = (int) baseDatos.usuarioDao().insertar(nuevo);
        assertNull(baseDatos.usuarioDao().buscarPorId(idNuevo).getCodigoQr());

        SupportSQLiteDatabase bd = baseDatos.getOpenHelper().getWritableDatabase();
        GymManagerDatabase.asignarCodigosQrFaltantes(bd);
        String codigoNuevo = baseDatos.usuarioDao().buscarPorId(idNuevo).getCodigoQr();
        assertTrue(CodigoQr.esCodigoValido(codigoNuevo));

        // Segunda ejecución: no cambia ningún código, ni el nuevo ni los antiguos.
        GymManagerDatabase.asignarCodigosQrFaltantes(bd);
        assertEquals(codigoNuevo, baseDatos.usuarioDao().buscarPorId(idNuevo).getCodigoQr());
        assertEquals(codigoCliente, baseDatos.usuarioDao().buscarPorId(2).getCodigoQr());
        assertNotEquals(codigoNuevo, codigoCliente);
    }
}
