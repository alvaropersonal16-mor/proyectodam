package com.example.gymmanager.recordatorios;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import com.example.gymmanager.datos.GymManagerDatabase;

// Recibe las alarmas propias y los cambios del sistema. Room se consulta fuera del hilo principal.
public class RecordatorioReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context contexto, Intent intent) {
        String accion = intent.getAction();
        boolean esAlarma = RecordatoriosClase.ACCION_AVISO.equals(accion);
        boolean esRecuperacion = Intent.ACTION_BOOT_COMPLETED.equals(accion)
                || Intent.ACTION_TIME_CHANGED.equals(accion)
                || Intent.ACTION_TIMEZONE_CHANGED.equals(accion)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(accion);
        if (!esAlarma && !esRecuperacion) {
            return;
        }
        // Sin destinatario no se abre siquiera la base (por ejemplo después de cerrar sesión).
        if (!RecordatoriosClase.tieneDestinatario(contexto)) {
            return;
        }
        PendingResult pendiente = goAsync();
        new Thread(() -> {
            try {
                GymManagerDatabase baseDatos = GymManagerDatabase.obtenerInstancia(contexto);
                long ahora = System.currentTimeMillis();
                if (esAlarma) {
                    RecordatoriosClase.mostrarSiCorresponde(contexto, baseDatos,
                            intent.getIntExtra("idReserva", -1),
                            intent.getStringExtra("turno"),
                            intent.getLongExtra("inicio", -1), ahora);
                } else {
                    // Tras reinicio o cambio horario se recuperan solo avisos todavía futuros.
                    RecordatoriosClase.reprogramar(contexto, baseDatos, ahora, true);
                }
            } catch (RuntimeException error) {
                Log.e("GymManager", "No se pudo procesar el recordatorio", error);
            } finally {
                pendiente.finish();
            }
        }, "recordatorio-clase").start();
    }
}
