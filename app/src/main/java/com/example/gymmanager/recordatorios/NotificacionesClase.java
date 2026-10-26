package com.example.gymmanager.recordatorios;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import com.example.gymmanager.MainActivity;
import com.example.gymmanager.R;
import com.example.gymmanager.modelo.Clase;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

// Presentación del aviso. El toque siempre pide identificarse de nuevo en el login.
final class NotificacionesClase {

    static final String CANAL = "recordatorios_clases";
    static final String ETIQUETA = "clase_reservada";

    private NotificacionesClase() {
    }

    static void crearCanal(Context contexto) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = new NotificationChannel(CANAL,
                    contexto.getString(R.string.canal_recordatorios),
                    NotificationManager.IMPORTANCE_DEFAULT);
            canal.setDescription(contexto.getString(R.string.descripcion_canal_recordatorios));
            canal.setLockscreenVisibility(NotificationCompat.VISIBILITY_PRIVATE);
            contexto.getSystemService(NotificationManager.class).createNotificationChannel(canal);
        }
    }

    static boolean permitidas(Context contexto) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        if (!NotificationManagerCompat.from(contexto).areNotificationsEnabled()) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel canal = contexto.getSystemService(NotificationManager.class)
                    .getNotificationChannel(CANAL);
            return canal != null && canal.getImportance() != NotificationManager.IMPORTANCE_NONE;
        }
        return true;
    }

    static void mostrar(Context contexto, int idReserva, Clase clase, long inicio, long ahora) {
        Intent login = new Intent(contexto, MainActivity.class);
        login.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent abrir = PendingIntent.getActivity(contexto, 0, login,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        SimpleDateFormat formatoDia = new SimpleDateFormat("dd/MM/yyyy", Locale.ROOT);
        boolean esHoy = clase.getFecha().equals(formatoDia.format(new Date(ahora)));
        String texto = esHoy
                ? contexto.getString(R.string.recordatorio_clase_hoy, clase.getNombre(), clase.getHora())
                : contexto.getString(R.string.recordatorio_clase_fecha,
                        clase.getNombre(), clase.getFecha(), clase.getHora());
        // El título no promete que falten exactamente dos horas: Android puede retrasar la alarma.
        NotificationCompat.Builder aviso = new NotificationCompat.Builder(contexto, CANAL)
                .setSmallIcon(R.drawable.ic_marca)
                .setContentTitle(contexto.getString(R.string.titulo_recordatorio_clase, clase.getNombre()))
                .setContentText(texto)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(texto))
                .setContentIntent(abrir)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPublicVersion(new NotificationCompat.Builder(contexto, CANAL)
                        .setSmallIcon(R.drawable.ic_marca)
                        .setContentTitle(contexto.getString(R.string.app_name))
                        .setContentText(contexto.getString(R.string.recordatorio_privado)).build())
                .setTimeoutAfter(inicio - ahora);
        contexto.getSystemService(NotificationManager.class)
                .notify(ETIQUETA, idReserva, aviso.build());
    }

    static void cancelar(Context contexto, int idReserva) {
        contexto.getSystemService(NotificationManager.class).cancel(ETIQUETA, idReserva);
    }
}
