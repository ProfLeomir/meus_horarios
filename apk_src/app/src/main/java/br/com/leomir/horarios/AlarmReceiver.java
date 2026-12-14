package br.com.leomir.horarios;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        if (AlarmScheduler.ACTION_CLASS_ALERT.equals(action)) {
            String id = intent.getStringExtra("id");
            String title = intent.getStringExtra("title");
            String subtitle = intent.getStringExtra("subtitle");
            String timeRange = intent.getStringExtra("timeRange");
            int color = intent.getIntExtra("color", 0xFF2563EB);
            int alertBefore = intent.getIntExtra("alertBefore", 5);
            long timeoutMs = intent.getLongExtra("timeoutMs", 3600_000L);

            int notifId = (id != null ? id.hashCode() : (int) System.currentTimeMillis()) & 0x7FFFFFFF;
            NotificationHelper.showClassNotification(
                    context, notifId,
                    title != null ? title : "Próxima Aula",
                    subtitle != null ? subtitle : "",
                    timeRange != null ? timeRange : "",
                    color, alertBefore, timeoutMs
            );
        }

        // Refresh all 5 widgets and schedule next upcoming alarm/tick
        WidgetUpdater.updateAllWidgets(context);
        AlarmScheduler.scheduleAll(context);
    }
}
