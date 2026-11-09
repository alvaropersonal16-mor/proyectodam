package com.example.gymmanager.recordatorios;

import android.app.AlarmManager;
import android.app.Activity;
import android.app.Instrumentation;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.room.Room;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import com.example.gymmanager.R;
import com.example.gymmanager.MainActivity;
import com.example.gymmanager.SesionPrueba;
import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.GestorClases;
import com.example.gymmanager.logica.GestorReservas;
import com.example.gymmanager.logica.ValidacionesClase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.TimeZone;

import static org.junit.Assert.*;

// Solo Room en memoria y preferencias de prueba. No abre gymmanager.db ni cambia el reloj Android.
@RunWith(AndroidJUnit4.class)
public class RecordatoriosClaseTest {

    private Context contexto;
    private SharedPreferences datos;
    private GymManagerDatabase baseDatos;
    private int cliente;
    private int otro;
    private int administrador;
    private long ahora;

    @Before
    public void preparar() {
        Context destino = InstrumentationRegistry.getInstrumentation().getTargetContext();
        contexto = new ContextWrapper(destino) {
            @Override
            public SharedPreferences getSharedPreferences(String nombre, int modo) {
                return super.getSharedPreferences(nombre + "_prueba", modo);
            }
        };
        datos = contexto.getSharedPreferences(RecordatoriosClase.PREFERENCIAS, Context.MODE_PRIVATE);
        datos.edit().clear().commit();
        NotificacionesClase.crearCanal(contexto);
        assertTrue("Ejecutar con notificaciones permitidas en el usuario temporal",
                NotificacionesClase.permitidas(contexto));
        baseDatos = Room.inMemoryDatabaseBuilder(contexto, GymManagerDatabase.class).build();
        cliente = usuario(false, "cliente@test.com");
        otro = usuario(false, "otro@test.com");
        administrador = usuario(true, "admin@test.com");
        baseDatos.bonoDao().insertar(com.example.gymmanager.logica.GestorBonos.crearBono(
                cliente, com.example.gymmanager.modelo.TipoBono.MENSUAL,
                java.time.LocalDate.of(2035, 10, 1), 0));
        ahora = instante("21/10/2035", "12:00");
        RecordatoriosClase.activarCliente(contexto, cliente, SesionPrueba.token(baseDatos, cliente));
        esperarNumeroAvisos(0);
    }

    @After
    public void cerrar() {
        RecordatoriosClase.desactivar(contexto);
        esperarNumeroAvisos(0);
        datos.edit().clear().commit();
        if (baseDatos != null) {
            baseDatos.close();
        }
    }

    @Test
    public void versionInvalidadaNoMuestraNiRecuperaAvisosAunqueTermineElCambioObligatorio() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        String anterior = turno();
        assertNotNull(alarma(reserva));
        com.example.gymmanager.seguridad.SesionActual.cerrar(); // Equivale a reiniciar el proceso.
        actualizar(true);
        assertNotNull(alarma(reserva)); // Recupera avisos, nunca la sesión de pantallas.
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET versionCredenciales = 1 WHERE idUsuario = ?", new Object[]{cliente});
        assertFalse(RecordatoriosClase.mostrarSiCorresponde(contexto, baseDatos, reserva,
                anterior, inicio(clase), instante("21/10/2035", "17:00")));
        assertNull(alarma(reserva));
        assertFalse(RecordatoriosClase.tieneDestinatario(contexto));
        actualizar(true);
        assertNull(alarma(reserva));
        assertTrue(baseDatos.reservaDao().existeReserva(cliente, clase));
    }

    @Test
    public void cambioObligatorioCancelaAlarmasYVersionAusenteNoSeAcepta() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET debeCambiarContrasena = 1 WHERE idUsuario = ?", new Object[]{cliente});
        actualizar(true);
        assertNull(alarma(reserva));
        assertFalse(RecordatoriosClase.tieneDestinatario(contexto));
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET debeCambiarContrasena = 0 WHERE idUsuario = ?", new Object[]{cliente});
        RecordatoriosClase.activarCliente(contexto, cliente, SesionPrueba.token(baseDatos, cliente));
        datos.edit().remove("version_credenciales").commit();
        actualizar(true);
        assertNull(alarma(reserva));
        assertFalse(RecordatoriosClase.tieneDestinatario(contexto));
    }

    @Test
    public void reservaValidaProgramaDosHorasAntesSinCambiarLaReserva() {
        int clase = clase("21/10/2035", "19:00");
        assertEquals("Reserva realizada correctamente", GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, cliente), cliente, clase, ahora));
        int reserva = baseDatos.reservaDao().obtenerPorUsuario(cliente).get(0).getIdReserva();
        actualizar(false);
        assertNotNull(alarma(reserva));
        assertEquals(instante("21/10/2035", "19:00"), datos.getLong("pendiente_" + reserva, -1));
        assertEquals(1, baseDatos.reservaDao().contarPorClase(clase));
    }

    @Test
    public void menosDeDosHorasPermiteReservarSinAvisoInmediatoNiReintentado() {
        int clase = clase("21/10/2035", "13:00");
        assertEquals("Reserva realizada correctamente", GestorReservas.reservar(baseDatos, SesionPrueba.token(baseDatos, cliente), cliente, clase, ahora));
        int reserva = baseDatos.reservaDao().obtenerPorUsuario(cliente).get(0).getIdReserva();
        actualizar(false);
        assertNull(alarma(reserva));
        assertFalse(mostrar(reserva, clase, ahora));
        actualizar(true);
        assertNull(alarma(reserva));
        assertTrue(baseDatos.reservaDao().existeReserva(cliente, clase));
    }

    @Test
    public void cancelacionRetiraLaAlarmaYUnAvisoAntiguoNoSeMuestra() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        assertNotNull(alarma(reserva));
        assertEquals(GestorReservas.MENSAJE_RESERVA_CANCELADA,
                GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, cliente), cliente, reserva, ahora));
        // Incluso antes de refrescar se comprueba Room al recibir la alarma.
        assertFalse(mostrar(reserva, clase, instante("21/10/2035", "17:00")));
        actualizar(false);
        assertNull(alarma(reserva));
        assertFalse(datos.contains("pendiente_" + reserva));
    }

    @Test
    public void editarFechaYHoraSustituyeAlarmaYRechazaLaEntregaAnterior() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        long anterior = inicio(clase);
        assertEquals(R.string.clase_actualizada, GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, administrador), administrador, clase, "Pilates", "22/10/2035", "20:00", 5));
        actualizar(false);
        assertEquals(inicio(clase), datos.getLong("pendiente_" + reserva, -1));
        assertFalse(RecordatoriosClase.mostrarSiCorresponde(contexto, baseDatos,
                reserva, turno(), anterior, anterior - HorarioRecordatorio.DOS_HORAS));
        assertTrue(mostrar(reserva, clase, instante("22/10/2035", "18:00")));
        assertTrue(baseDatos.reservaDao().existeReserva(cliente, clase));
    }

    @Test
    public void cambioADentroDeDosHorasOAlPasadoRetiraAlarma() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, administrador), administrador, clase,
                "Pilates", "21/10/2035", "13:00", 5);
        actualizar(false);
        assertNull(alarma(reserva));
        GestorClases.guardarClase(baseDatos, SesionPrueba.token(baseDatos, administrador), administrador, clase,
                "Pilates", "20/10/2035", "19:00", 5);
        actualizar(false);
        assertNull(alarma(reserva));
        assertEquals(1, baseDatos.reservaDao().obtenerPorUsuario(cliente).size());
    }

    @Test
    public void borradoValidoNoDejaUnaAlarmaYElBorradoConReservaSigueProhibido() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        assertEquals(R.string.clase_con_reservas_no_eliminable,
                GestorClases.eliminarClase(baseDatos, SesionPrueba.token(baseDatos, administrador), administrador, clase));
        GestorReservas.cancelar(baseDatos, SesionPrueba.token(baseDatos, cliente), cliente, reserva, ahora);
        assertEquals(R.string.clase_eliminada,
                GestorClases.eliminarClase(baseDatos, SesionPrueba.token(baseDatos, administrador), administrador, clase));
        actualizar(false);
        assertNull(alarma(reserva));
        assertFalse(RecordatoriosClase.mostrarSiCorresponde(contexto, baseDatos,
                reserva, turno(), instante("21/10/2035", "19:00"),
                instante("21/10/2035", "17:00")));
    }

    @Test
    public void historialYDatosInvalidosNuncaProgramanNiSeBorran() {
        int pasada = reservar(cliente, clase("20/10/2035", "19:00"));
        int invalida = reservar(cliente, clase("31/02/2035", "19:00"));
        int horaInvalida = reservar(cliente, clase("22/10/2035", "25:00"));
        actualizar(false);
        assertNull(alarma(pasada));
        assertNull(alarma(invalida));
        assertNull(alarma(horaInvalida));
        assertEquals(3, baseDatos.reservaDao().obtenerPorUsuario(cliente).size());
    }

    @Test
    public void reprogramarYRecibirVariasVecesNoDuplicaAvisos() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        PendingIntent primera = alarma(reserva);
        actualizar(false);
        assertEquals(primera, alarma(reserva));
        long aviso = instante("21/10/2035", "17:00");
        assertTrue(mostrar(reserva, clase, aviso));
        assertFalse(mostrar(reserva, clase, aviso));
        esperarNumeroAvisos(1);
        actualizar(true);
        assertNull(alarma(reserva));
        assertFalse(mostrar(reserva, clase, aviso));
    }

    @Test
    public void refrescoNormalConservaAlarmaInexactaMientrasLaClaseNoComienza() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        ahora = instante("21/10/2035", "17:20");
        actualizar(false);
        assertNotNull(alarma(reserva));
        assertTrue(mostrar(reserva, clase, ahora));
    }

    @Test
    public void recuperacionReconstruyeAlarmaPerdidaSinTocarLaReserva() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        // Simula la pérdida de alarmas de Android; preferencias y Room siguen guardados.
        contexto.getSystemService(AlarmManager.class).cancel(alarma(reserva));
        alarma(reserva).cancel();
        assertNull(alarma(reserva));
        actualizar(true);
        assertNotNull(alarma(reserva));
        assertTrue(baseDatos.reservaDao().existeReserva(cliente, clase));
    }

    @Test
    public void recuperacionNoEnviaAvisosPerdidosNiDeClasesComenzadas() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        ahora = instante("21/10/2035", "17:20");
        actualizar(true);
        assertNull(alarma(reserva));
        assertFalse(mostrar(reserva, clase, ahora));
        assertFalse(mostrar(reserva, clase, inicio(clase)));
    }

    @Test
    public void cambioDeZonaReprogramaYUnAvisoEnviadoNoSeRepiteAlAtrasarElReloj() {
        TimeZone original = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            int clase = clase("21/10/2035", "19:00");
            int reserva = reservar(cliente, clase);
            actualizar(false);
            long utc = inicio(clase);
            TimeZone.setDefault(TimeZone.getTimeZone("Europe/Madrid"));
            actualizar(true);
            long madrid = inicio(clase);
            assertEquals(2 * 3600000L, utc - madrid);
            assertEquals(madrid, datos.getLong("pendiente_" + reserva, -1));
            assertFalse(RecordatoriosClase.mostrarSiCorresponde(contexto, baseDatos,
                    reserva, turno(), utc, utc - HorarioRecordatorio.DOS_HORAS));
            assertTrue(mostrar(reserva, clase, madrid - HorarioRecordatorio.DOS_HORAS));
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            actualizar(true);
            assertNull(alarma(reserva));
            assertFalse(mostrar(reserva, clase, utc - HorarioRecordatorio.DOS_HORAS));
        } finally {
            TimeZone.setDefault(original);
        }
    }

    @Test
    public void cambiarCuentaRetiraAvisosYUnaAlarmaAnteriorNoValeAlVolver() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        int reservaOtro = reservar(otro, clase);
        actualizar(false);
        String anterior = turno();
        assertNull(alarma(reservaOtro));
        assertTrue(mostrar(reserva, clase, instante("21/10/2035", "17:00")));
        esperarNumeroAvisos(1);
        RecordatoriosClase.activarCliente(contexto, otro, SesionPrueba.token(baseDatos, otro));
        esperarNumeroAvisos(0);
        actualizar(false);
        assertNull(alarma(reserva));
        assertNotNull(alarma(reservaOtro));
        assertFalse(mostrar(reserva, clase, instante("21/10/2035", "17:00")));
        RecordatoriosClase.activarCliente(contexto, cliente, SesionPrueba.token(baseDatos, cliente));
        actualizar(false);
        assertFalse(RecordatoriosClase.mostrarSiCorresponde(contexto, baseDatos,
                reserva, anterior, inicio(clase), instante("21/10/2035", "17:00")));
        assertFalse(mostrar(reserva, clase, instante("21/10/2035", "17:00")));
    }

    @Test
    public void cerrarSesionCancelaPendientesYNoRecuperaOtraCuenta() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        String anterior = turno();
        RecordatoriosClase.desactivar(contexto);
        actualizar(true);
        assertNull(alarma(reserva));
        assertFalse(RecordatoriosClase.tieneDestinatario(contexto));
        assertFalse(RecordatoriosClase.mostrarSiCorresponde(contexto, baseDatos,
                reserva, anterior, inicio(clase), instante("21/10/2035", "17:00")));
        assertTrue(baseDatos.reservaDao().existeReserva(cliente, clase));
    }

    @Test
    public void usuariosInexistentesAdministradoresYReservasAjenasNoRecibenAviso() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        RecordatoriosClase.activarCliente(contexto, 99999, SesionPrueba.token(baseDatos, 99999));
        actualizar(false);
        assertNull(alarma(reserva));
        RecordatoriosClase.activarCliente(contexto, administrador, SesionPrueba.token(baseDatos, administrador));
        int reservaAdmin = reservar(administrador, clase);
        actualizar(false);
        assertNull(alarma(reservaAdmin));
        assertFalse(mostrar(reservaAdmin, clase, instante("21/10/2035", "17:00")));
        RecordatoriosClase.activarCliente(contexto, otro, SesionPrueba.token(baseDatos, otro));
        actualizar(false);
        assertNull(alarma(reserva));
        assertFalse(mostrar(reserva, clase, instante("21/10/2035", "17:00")));
    }

    @Test
    public void tocarAvisoAbreSoloLoginSinIdentificadoresDeReservaOUsuario()
            throws PendingIntent.CanceledException {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        assertTrue(mostrar(reserva, clase, instante("21/10/2035", "17:00")));
        esperarNumeroAvisos(1);
        android.app.Notification aviso = contexto.getSystemService(NotificationManager.class)
                .getActiveNotifications()[0].getNotification();
        assertNotNull(aviso.contentIntent);
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            assertTrue(aviso.contentIntent.isImmutable());
        }
        assertEquals(contexto.getPackageName(), aviso.contentIntent.getCreatorPackage());
        assertEquals(android.app.Notification.VISIBILITY_PRIVATE, aviso.visibility);
        assertFalse(aviso.publicVersion.extras.getCharSequence("android.text")
                .toString().contains("Pilates"));
        // Ejecutar el PendingIntent reproduce la apertura al tocar el aviso. No pasa un ID de login.
        Instrumentation instrumentacion = InstrumentationRegistry.getInstrumentation();
        Instrumentation.ActivityMonitor monitor = instrumentacion.addMonitor(
                MainActivity.class.getName(), null, false);
        try {
            aviso.contentIntent.send();
            Activity login = instrumentacion.waitForMonitorWithTimeout(monitor, 5000);
            assertNotNull("El aviso debe abrir el login", login);
            assertNull(login.getIntent().getExtras());
            instrumentacion.runOnMainSync(() -> {
                assertNotNull(login.findViewById(R.id.campoEmail));
                assertNull(login.findViewById(R.id.barraNavegacionCliente));
                login.finish();
            });
        } finally {
            instrumentacion.removeMonitor(monitor);
        }
    }

    @Test
    public void cuentaNoActivaNoRecibeAlarmaEnTransitoYElRefrescoCancelaPendientes() {
        for (String estado : new String[]{Usuario.PENDIENTE, Usuario.RECHAZADA}) {
            // El caso anterior retira el destinatario: cada estado parte de una activación válida.
            RecordatoriosClase.activarCliente(contexto, cliente, SesionPrueba.token(baseDatos, cliente));
            int clase = clase("21/10/2035", "19:00");
            int reserva = reservar(cliente, clase);
            actualizar(false);
            assertNotNull(alarma(reserva));
            cambiarEstado(estado);
            assertFalse(mostrar(reserva, clase, instante("21/10/2035", "17:00")));
            actualizar(false);
            assertNull(alarma(reserva));
            assertFalse(datos.contains("pendiente_" + reserva));
            actualizar(true);
            assertNull(alarma(reserva));
            assertTrue(baseDatos.reservaDao().existeReserva(cliente, clase));
            esperarNumeroAvisos(0);
            cambiarEstado(Usuario.ACTIVA);
        }
    }

    @Test
    public void cuentaQueDejaDeEstarActivaRetiraTambienElAvisoYaMostrado() {
        int clase = clase("21/10/2035", "19:00");
        int reserva = reservar(cliente, clase);
        actualizar(false);
        assertTrue(mostrar(reserva, clase, instante("21/10/2035", "17:00")));
        esperarNumeroAvisos(1);
        cambiarEstado(Usuario.RECHAZADA);
        actualizar(false);
        esperarNumeroAvisos(0);
        assertTrue(baseDatos.reservaDao().existeReserva(cliente, clase));
    }

    private void cambiarEstado(String estado) {
        baseDatos.getOpenHelper().getWritableDatabase().execSQL(
                "UPDATE usuarios SET estadoCuenta = ? WHERE idUsuario = ?",
                new Object[]{estado, cliente});
    }

    // NotificationManager completa la publicación y retirada de forma asíncrona.
    // Se espera al resultado observable, con un límite; no se sustituye la aserción por una pausa fija.
    private void esperarNumeroAvisos(int esperado) {
        NotificationManager notificaciones = contexto.getSystemService(NotificationManager.class);
        long limite = android.os.SystemClock.elapsedRealtime() + 2000;
        while (notificaciones.getActiveNotifications().length != esperado
                && android.os.SystemClock.elapsedRealtime() < limite) {
            android.os.SystemClock.sleep(50);
        }
        assertEquals(esperado, notificaciones.getActiveNotifications().length);
    }

    private void actualizar(boolean recuperar) {
        RecordatoriosClase.reprogramar(contexto, baseDatos, ahora, recuperar);
    }

    private boolean mostrar(int reserva, int clase, long instante) {
        return RecordatoriosClase.mostrarSiCorresponde(contexto, baseDatos,
                reserva, turno(), inicio(clase), instante);
    }

    private String turno() {
        return datos.getString("turno", "");
    }

    private PendingIntent alarma(int reserva) {
        Intent intent = new Intent(contexto, RecordatorioReceiver.class)
                .setAction(RecordatoriosClase.ACCION_AVISO);
        return PendingIntent.getBroadcast(contexto, reserva, intent,
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
    }

    private long instante(String fecha, String hora) {
        return ValidacionesClase.inicioEnMillis(fecha, hora);
    }

    private long inicio(int idClase) {
        Clase clase = baseDatos.claseDao().buscarPorId(idClase);
        return instante(clase.getFecha(), clase.getHora());
    }

    private int usuario(boolean admin, String email) {
        Usuario usuario = new Usuario();
        SesionPrueba.preparar(usuario);
        usuario.setNombre("Prueba");
        usuario.setEmail(email);
        usuario.setEsAdministrador(admin);
        return (int) baseDatos.usuarioDao().insertar(usuario);
    }

    private int clase(String fecha, String hora) {
        Clase clase = new Clase();
        clase.setNombre("Pilates");
        clase.setFecha(fecha);
        clase.setHora(hora);
        clase.setCapacidad(5);
        return (int) baseDatos.claseDao().insertar(clase);
    }

    private int reservar(int idUsuario, int idClase) {
        Reserva reserva = new Reserva();
        reserva.setIdUsuario(idUsuario);
        reserva.setIdClase(idClase);
        return (int) baseDatos.reservaDao().insertar(reserva);
    }
}
