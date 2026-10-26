package com.example.gymmanager.recordatorios;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import com.example.gymmanager.datos.GymManagerDatabase;
import com.example.gymmanager.logica.ValidacionesClase;
import com.example.gymmanager.modelo.Clase;
import com.example.gymmanager.modelo.Reserva;
import com.example.gymmanager.modelo.Usuario;
import com.example.gymmanager.seguridad.SesionActual;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Coordina alarmas y destinatario local. Estas preferencias NO autorizan el acceso a pantallas.
// La base de Room sigue siendo la única fuente de clases y reservas.
public final class RecordatoriosClase {

    static final String ACCION_AVISO = "com.example.gymmanager.RECORDAR_CLASE";
    static final String PREFERENCIAS = "recordatorios_clases";
    private static final String PENDIENTE = "pendiente_";
    private static final String AVISADA = "avisada_";
    private static final Object BLOQUEO = new Object();
    private static final ExecutorService EJECUTOR = Executors.newSingleThreadExecutor();

    private RecordatoriosClase() {
    }

    private static SharedPreferences preferencias(Context contexto) {
        return contexto.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE);
    }

    // Se llama exclusivamente después de comprobar las credenciales en MainActivity.
    public static void activarCliente(Context contexto, int idUsuario, String tokenSesion) {
        synchronized (BLOQUEO) {
            desactivar(contexto);
            int version = SesionActual.versionAutenticada(idUsuario, tokenSesion);
            if (version < 0) return;
            preferencias(contexto).edit().putInt("destinatario", idUsuario)
                    .putInt("version_credenciales", version)
                    .putString("turno", UUID.randomUUID().toString()).apply();
        }
    }

    // Invalida también alarmas que ya estuvieran en tránsito al cerrar sesión o cambiar de cuenta.
    public static void desactivar(Context contexto) {
        synchronized (BLOQUEO) {
            SharedPreferences datos = preferencias(contexto);
            datos.edit().remove("destinatario").remove("turno").remove("version_credenciales").apply();
            limpiarPendientes(contexto, datos);
        }
    }

    private static void limpiarPendientes(Context contexto, SharedPreferences datos) {
        SharedPreferences.Editor cambios = datos.edit();
        for (String clave : datos.getAll().keySet()) {
            if (clave.startsWith(PENDIENTE)) {
                cancelarAlarma(contexto, Integer.parseInt(clave.substring(PENDIENTE.length())));
                cambios.remove(clave);
            }
        }
        cambios.apply();
        contexto.getSystemService(NotificationManager.class).cancelAll();
        // Se mantienen las marcas de avisos ya enviados para no repetirlos al iniciar sesión.
    }

    public static boolean debePedirPermiso(Context contexto) {
        return !preferencias(contexto).getBoolean("permiso_solicitado", false);
    }

    public static void registrarSolicitudPermiso(Context contexto) {
        preferencias(contexto).edit().putBoolean("permiso_solicitado", true).apply();
    }

    static boolean tieneDestinatario(Context contexto) {
        return preferencias(contexto).getInt("destinatario", -1) > 0;
    }

    // Los fallos de Android al programar avisos no cambian el resultado de una reserva ya guardada.
    public static void actualizar(Context contexto) {
        Context aplicacion = contexto.getApplicationContext();
        if (!tieneDestinatario(aplicacion)) {
            return;
        }
        EJECUTOR.execute(() -> {
            try {
                if (!tieneDestinatario(aplicacion)) {
                    return;
                }
                reprogramar(aplicacion, GymManagerDatabase.obtenerInstancia(aplicacion),
                        System.currentTimeMillis(), false);
            } catch (RuntimeException error) {
                Log.e("GymManager", "No se pudieron actualizar los recordatorios", error);
            }
        });
    }

    // También se usa al reiniciar y en las pruebas con una base en memoria y hora controlada.
    static void reprogramar(Context contexto, GymManagerDatabase baseDatos, long ahora,
                            boolean recuperar) {
        SharedPreferences datos = preferencias(contexto);
        int idUsuario;
        int version;
        String turno;
        synchronized (BLOQUEO) {
            idUsuario = datos.getInt("destinatario", -1);
            version = datos.getInt("version_credenciales", -1);
            turno = datos.getString("turno", "");
        }
        if (idUsuario <= 0 || turno.isEmpty()) {
            return;
        }
        Map<Integer, Clase> clases = baseDatos.runInTransaction(() -> {
            Map<Integer, Clase> resultado = new HashMap<>();
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
            if (!SesionActual.permiteAcceso(usuario, version) || usuario.getEsAdministrador()) {
                return null;
            }
            if (usuario != null) {
                for (Reserva reserva : baseDatos.reservaDao().obtenerPorUsuario(idUsuario)) {
                    Clase clase = baseDatos.claseDao().buscarPorId(reserva.getIdClase());
                    if (clase != null && ValidacionesClase.admiteCambios(
                            clase.getFecha(), clase.getHora(), ahora)) {
                        resultado.put(reserva.getIdReserva(), clase);
                    }
                }
            }
            return resultado;
        });
        synchronized (BLOQUEO) {
            if (!turno.equals(datos.getString("turno", ""))
                    || idUsuario != datos.getInt("destinatario", -1)) {
                return; // La consulta terminó después de cerrar sesión o cambiar de cuenta.
            }
            NotificacionesClase.crearCanal(contexto);
            if (clases == null) {
                desactivar(contexto);
                return;
            }
            if (!NotificacionesClase.permitidas(contexto)) {
                limpiarPendientes(contexto, datos);
                return;
            }
            SharedPreferences.Editor cambios = datos.edit();
            for (String clave : datos.getAll().keySet()) {
                if (clave.startsWith(PENDIENTE) || clave.startsWith(AVISADA)) {
                    boolean esPendiente = clave.startsWith(PENDIENTE);
                    String prefijo = esPendiente ? PENDIENTE : AVISADA;
                    int idReserva = Integer.parseInt(clave.substring(prefijo.length()));
                    Clase clase = clases.get(idReserva);
                    if (clase == null || (!esPendiente && !huella(idUsuario, clase)
                            .equals(datos.getString(clave, "")))) {
                        NotificacionesClase.cancelar(contexto, idReserva);
                        if (esPendiente) {
                            cancelarAlarma(contexto, idReserva);
                            cambios.remove(clave);
                        }
                    }
                }
            }
            for (Map.Entry<Integer, Clase> entrada : clases.entrySet()) {
                int idReserva = entrada.getKey();
                Clase clase = entrada.getValue();
                long inicio = ValidacionesClase.inicioEnMillis(clase.getFecha(), clase.getHora());
                boolean yaAvisada = huella(idUsuario, clase)
                        .equals(datos.getString(AVISADA + idReserva, ""));
                if (!yaAvisada && HorarioRecordatorio.sePuedeProgramar(
                        clase.getFecha(), clase.getHora(), ahora)) {
                    programarAlarma(contexto, idReserva, turno, inicio);
                    cambios.putLong(PENDIENTE + idReserva, inicio);
                } else if (recuperar || yaAvisada
                        || datos.getLong(PENDIENTE + idReserva, -1) != inicio) {
                    cancelarAlarma(contexto, idReserva);
                    cambios.remove(PENDIENTE + idReserva);
                }
                // En una actualización normal se conserva una alarma inexacta ya vencida
                // para que Android aún pueda entregarla. Nunca se crea otra para el pasado.
            }
            cambios.apply();
        }
    }

    static boolean mostrarSiCorresponde(Context contexto, GymManagerDatabase baseDatos,
                                        int idReserva, String turno, long inicioEsperado,
                                        long ahora) {
        SharedPreferences datos = preferencias(contexto);
        int idUsuario = datos.getInt("destinatario", -1);
        if (idUsuario <= 0 || turno == null || turno.isEmpty()) {
            return false;
        }
        // Comprueba la reserva y su propietario otra vez, justo antes del aviso.
        return baseDatos.runInTransaction(() -> {
            Usuario usuario = baseDatos.usuarioDao().buscarPorId(idUsuario);
            if (!SesionActual.permiteAcceso(usuario, datos.getInt("version_credenciales", -1))
                    || usuario.getEsAdministrador()) {
                synchronized (BLOQUEO) {
                    if (turno.equals(datos.getString("turno", ""))) desactivar(contexto);
                }
                return false;
            }
            Clase clase = null;
            for (Reserva reserva : baseDatos.reservaDao().obtenerPorUsuario(idUsuario)) {
                if (reserva.getIdReserva() == idReserva) {
                    clase = baseDatos.claseDao().buscarPorId(reserva.getIdClase());
                    break;
                }
            }
            if (clase == null || !HorarioRecordatorio.sePuedeMostrar(
                    clase.getFecha(), clase.getHora(), inicioEsperado, ahora)) {
                return false;
            }
            synchronized (BLOQUEO) {
                if (!turno.equals(datos.getString("turno", ""))
                        || idUsuario != datos.getInt("destinatario", -1)
                        || inicioEsperado != datos.getLong(PENDIENTE + idReserva, -1)
                        || huella(idUsuario, clase).equals(datos.getString(AVISADA + idReserva, ""))) {
                    return false;
                }
                cancelarAlarma(contexto, idReserva);
                if (!NotificacionesClase.permitidas(contexto)) {
                    datos.edit().remove(PENDIENTE + idReserva).apply();
                    return false;
                }
                // Se escribe antes de publicar: una repetición o reinicio no vuelve a avisar.
                if (!datos.edit().putString(AVISADA + idReserva, huella(idUsuario, clase))
                        .remove(PENDIENTE + idReserva).commit()) {
                    return false;
                }
                NotificacionesClase.mostrar(contexto, idReserva, clase, inicioEsperado, ahora);
                return true;
            }
        });
    }

    private static String huella(int idUsuario, Clase clase) {
        // La fecha local evita repetir un aviso ya enviado al cambiar de zona horaria.
        return idUsuario + "|" + clase.getIdClase() + "|" + clase.getFecha() + "|" + clase.getHora();
    }

    private static Intent intentAlarma(Context contexto, int idReserva) {
        return new Intent(contexto, RecordatorioReceiver.class).setAction(ACCION_AVISO)
                .putExtra("idReserva", idReserva);
    }

    private static void programarAlarma(Context contexto, int idReserva, String turno, long inicio) {
        Intent intent = intentAlarma(contexto, idReserva)
                .putExtra("turno", turno).putExtra("inicio", inicio);
        PendingIntent pendiente = PendingIntent.getBroadcast(contexto, idReserva, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // Inexacta, sin SCHEDULE_EXACT_ALARM. La misma reserva sustituye su alarma anterior.
        contexto.getSystemService(AlarmManager.class).setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP, inicio - HorarioRecordatorio.DOS_HORAS, pendiente);
    }

    private static void cancelarAlarma(Context contexto, int idReserva) {
        PendingIntent pendiente = PendingIntent.getBroadcast(contexto, idReserva,
                intentAlarma(contexto, idReserva),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pendiente != null) {
            contexto.getSystemService(AlarmManager.class).cancel(pendiente);
            pendiente.cancel();
        }
    }
}
