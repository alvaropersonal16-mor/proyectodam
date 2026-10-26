package com.example.gymmanager.recordatorios;

import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.SesionPrueba;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.ValidacionesClase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import org.junit.Assume;
import org.junit.Test;
import org.junit.runner.RunWith;

import static org.junit.Assert.*;

// Ejecutar por separado con el permiso denegado, sin revocar permisos durante el test.
@RunWith(AndroidJUnit4.class)
public class PermisoRecordatoriosTest {

    @Test
    public void sinPermisoNoProgramaNiMuestraYConservaLaReserva() {
        Context destino = InstrumentationRegistry.getInstrumentation().getTargetContext();
        Context contexto = new ContextWrapper(destino) {
            @Override
            public SharedPreferences getSharedPreferences(String nombre, int modo) {
                return super.getSharedPreferences(nombre + "_prueba_denegado", modo);
            }
        };
        NotificacionesClase.crearCanal(contexto);
        Assume.assumeFalse("Esta prueba requiere las notificaciones denegadas",
                NotificacionesClase.permitidas(contexto));
        SharedPreferences datos = contexto.getSharedPreferences(
                RecordatoriosClase.PREFERENCIAS, Context.MODE_PRIVATE);
        GymManagerDatabase baseDatos = Room.inMemoryDatabaseBuilder(
                contexto, GymManagerDatabase.class).build();
        try {
            Usuario usuario = new Usuario();
        SesionPrueba.preparar(usuario);
            usuario.setNombre("Prueba");
            usuario.setEmail("permiso@test.com");
            int cliente = (int) baseDatos.usuarioDao().insertar(usuario);
            Clase clase = new Clase();
            clase.setNombre("Pilates");
            clase.setFecha("21/10/2035");
            clase.setHora("19:00");
            clase.setCapacidad(5);
            int idClase = (int) baseDatos.claseDao().insertar(clase);
            Reserva reserva = new Reserva();
            reserva.setIdUsuario(cliente);
            reserva.setIdClase(idClase);
            int idReserva = (int) baseDatos.reservaDao().insertar(reserva);
            RecordatoriosClase.activarCliente(contexto, cliente, SesionPrueba.token(baseDatos, cliente));
            long inicio = ValidacionesClase.inicioEnMillis(clase.getFecha(), clase.getHora());
            RecordatoriosClase.reprogramar(contexto, baseDatos,
                    inicio - 3 * 3600000L, false);
            assertFalse(datos.contains("pendiente_" + idReserva));
            // Representa una alarma registrada antes de que el usuario denegara el permiso.
            datos.edit().putLong("pendiente_" + idReserva, inicio).commit();
            assertFalse(RecordatoriosClase.mostrarSiCorresponde(contexto, baseDatos, idReserva,
                    datos.getString("turno", ""), inicio, inicio - HorarioRecordatorio.DOS_HORAS));
            assertFalse(datos.contains("avisada_" + idReserva));
            assertFalse(datos.contains("pendiente_" + idReserva));
            assertTrue(baseDatos.reservaDao().existeReserva(cliente, idClase));
        } finally {
            RecordatoriosClase.desactivar(contexto);
            datos.edit().clear().commit();
            baseDatos.close();
        }
    }
}
