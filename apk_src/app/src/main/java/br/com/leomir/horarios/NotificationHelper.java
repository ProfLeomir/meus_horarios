package br.com.leomir.horarios;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.media.AudioAttributes;
import android.net.Uri;
import android.os.Build;

public class NotificationHelper {

    public static final String CHANNEL_ID = "aula_aviso_beep_v1";

    public static void ensureChannel(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        NotificationChannel existing = nm.getNotificationChannel(CHANNEL_ID);
        if (existing != null) return;

        NotificationChannel ch = new NotificationChannel(
                CHANNEL_ID,
                "Avisos de Aula (5 min antes)",
                NotificationManager.IMPORTANCE_HIGH
        );
        ch.setDescription("Notificação no visor com beep suave 5 minutos antes de cada aula.");
        ch.enableVibration(true);
        ch.setVibrationPattern(new long[]{0, 140, 80, 140});
        ch.enableLights(true);
        ch.setLightColor(Color.parseColor("#38BDF8"));
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);

        Uri soundUri = Uri.parse(ContentResolver.SCHEME_ANDROID_RESOURCE + "://"
                + ctx.getPackageName() + "/" + R.raw.aula_beep);
        AudioAttributes attrs = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        ch.setSound(soundUri, attrs);

        nm.createNotificationChannel(ch);
    }

    public static void showClassNotification(Context ctx, int notifId, String title,
                                             String subtitle, String timeRange,
                                             int colorInt, int minutesBefore,
                                             long timeoutMs) {
        ensureChannel(ctx);
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Intent openIntent = new Intent(ctx, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                ctx, notifId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        String heading = "Aula em " + minutesBefore + " min • " + title;
        String body = (subtitle != null && !subtitle.isEmpty() ? subtitle + "  |  " : "") + timeRange;

        Notification.Builder b = new Notification.Builder(ctx, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_bell)
                .setColor(colorInt)
                .setContentTitle(heading)
                .setContentText(body)
                .setSubText("Prof. Leomir")
                .setContentIntent(pi)
                .setCategory(Notification.CATEGORY_REMINDER)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(false) // Permanece na lista após fechar o banner do visor
                .setShowWhen(true);

        if (timeoutMs > 60_000L) {
            b.setTimeoutAfter(timeoutMs);
        }

        if (Build.VERSION.SDK_INT >= 31) {
            b.setColorized(false);
        }

        nm.notify(notifId, b.build());
    }
}
