package com.example.gymmanager.logica;

import android.content.Context;
import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.example.gymmanager.R;
import com.example.gymmanager.SesionPrueba;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;
import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public class SeguridadSesionTest {
    private GymManagerDatabase db;
    private int cliente, admin, solicitud, clase, reserva;
    @Before public void preparar() {
        SesionActual.cerrar();
        Context context = InstrumentationRegistry.getInstrumentation().getTargetContext();
        db = Room.inMemoryDatabaseBuilder(context, GymManagerDatabase.class).build();
        cliente = usuario(false, Usuario.ACTIVA, "cliente");
        admin = usuario(true, Usuario.ACTIVA, "admin");
        solicitud = usuario(false, Usuario.PENDIENTE, "pendiente");
        Clase nueva = new Clase(); nueva.setNombre("Conservada"); nueva.setFecha("21/10/2035");
        nueva.setHora("19:00"); nueva.setCapacidad(5);
        clase = (int) db.claseDao().insertar(nueva);
        Reserva existente = new Reserva(); existente.setIdUsuario(cliente); existente.setIdClase(clase);
        reserva = (int) db.reservaDao().insertar(existente);
    }
    @After public void cerrar() { SesionActual.cerrar(); db.close(); }
    private int usuario(boolean administrador, String estado, String email) {
        Usuario u = new Usuario(); u.setNombre(email); u.setEmail(email+"@example.test");
        u.setEsAdministrador(administrador); u.setEstadoCuenta(estado);
        u.setCodigoQr(CodigoQr.generarCodigo()); SesionPrueba.preparar(u);
        return (int) db.usuarioDao().insertar(u);
    }
    private void denegado(String token, int actor) {
        assertEquals(GestorReservas.MENSAJE_SESION_NO_VALIDA, GestorReservas.reservar(db, token, actor, clase));
        assertEquals(GestorReservas.MENSAJE_SESION_NO_VALIDA, GestorReservas.cancelar(db, token, actor, reserva));
        assertEquals(R.string.acceso_solo_administrador, GestorClases.guardarClase(db, token, actor, clase,
                "No guardar", "22/10/2035", "20:00", 5));
        assertEquals(R.string.acceso_solo_administrador, GestorClases.eliminarClase(db, token, actor, clase));
        assertNull(GestorSolicitudes.obtenerPendientes(db, token, actor));
        assertEquals(R.string.acceso_solo_administrador, GestorSolicitudes.aprobar(db, token, actor, solicitud));
        assertEquals(R.string.acceso_solo_administrador, GestorSolicitudes.rechazar(db, token, actor, solicitud));
        assertEquals("Conservada", db.claseDao().buscarPorId(clase).getNombre());
        assertEquals(reserva, db.reservaDao().obtenerPorUsuario(cliente).get(0).getIdReserva());
        assertEquals(Usuario.PENDIENTE, db.usuarioDao().buscarPorId(solicitud).getEstadoCuenta());
    }
    @Test public void idSoloYTokenInventadoNoPermitenOperaciones() {
        for (int actor : new int[]{cliente, admin}) { denegado(null, actor); denegado("inventado", actor); }
    }
    @Test public void versionInvalidadaSigueDenegadaAlRetirarObligacionDeCambio() {
        for (int actor : new int[]{cliente, admin}) {
            String token = SesionPrueba.token(db, actor);
            db.getOpenHelper().getWritableDatabase().execSQL(
                    "UPDATE usuarios SET versionCredenciales = versionCredenciales + 1, debeCambiarContrasena = 1 WHERE idUsuario = ?", new Object[]{actor});
            denegado(token, actor);
            db.getOpenHelper().getWritableDatabase().execSQL(
                    "UPDATE usuarios SET debeCambiarContrasena = 0 WHERE idUsuario = ?", new Object[]{actor});
            denegado(token, actor);
        }
    }
    @Test public void cambioObligatorioBloqueaAunqueNoSeIncrementeVersion() {
        String token = SesionPrueba.token(db, admin);
        db.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET debeCambiarContrasena = 1 WHERE idUsuario = ?", new Object[]{admin});
        denegado(token, admin);
    }
    @Test public void tokenDeOtroUsuarioOCerradoNoSirveYReautenticarRecuperaPermisos() {
        String token = SesionPrueba.token(db, cliente);
        denegado(token, admin);
        SesionActual.cerrar(); denegado(token, cliente);
        String nuevo = SesionPrueba.token(db, admin);
        assertNotEquals(token, nuevo);
        assertEquals(1, GestorSolicitudes.obtenerPendientes(db, nuevo, admin).size());
        assertEquals(R.string.solicitud_aprobada, GestorSolicitudes.aprobar(db, nuevo, admin, solicitud));
        assertEquals(Usuario.ACTIVA, db.usuarioDao().buscarPorId(solicitud).getEstadoCuenta());
    }
}
