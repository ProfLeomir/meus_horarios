package br.com.leomir.horarios;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.job.JobInfo;
import android.app.job.JobScheduler;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;
import java.util.List;

public class AlarmScheduler {

    public static final String ACTION_CLASS_ALERT = "br.com.leomir.horarios.ACTION_CLASS_ALERT";
    public static final String ACTION_WIDGET_TICK = "br.com.leomir.horarios.ACTION_WIDGET_TICK";

    private static final int REQ_NEXT_ALERT = 1001;
    private static final int REQ_NEXT_TICK = 1002;
    private static final int SYNC_JOB_ID = 2001;

    public static void scheduleAll(Context ctx) {
        ScheduleModel.ScheduleData data = ScheduleRepository.load(ctx);
        scheduleNextClassAlert(ctx, data);
        scheduleNextWidgetTick(ctx, data);
        schedulePeriodicSync(ctx);
    }

    /**
     * Schedules the single next upcoming class alert (5 min before start).
     * When that alarm fires, AlarmReceiver immediately calls scheduleAll() to queue the next one.
     */
    private static void scheduleNextClassAlert(Context ctx, ScheduleModel.ScheduleData data) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null || data.classes.isEmpty()) return;

        int alertBefore = Math.max(1, data.alertMinutesBefore);
        long nowMs = System.currentTimeMillis();

        ScheduleModel.Lesson bestLesson = null;
        long bestTriggerMs = Long.MAX_VALUE;
        long bestEndMs = 0L;

        // Search today + next 7 days
        for (int offsetDays = 0; offsetDays <= 7; offsetDays++) {
            Calendar dayCal = Calendar.getInstance();
            dayCal.add(Calendar.DAY_OF_YEAR, offsetDays);
            int isoDay = calendarToIsoDay(dayCal.get(Calendar.DAY_OF_WEEK));
            List<ScheduleModel.Lesson> dayList = data.getByDay(isoDay);

            for (ScheduleModel.Lesson l : dayList) {
                if (l.isBreak) continue; // Não dispara beep para Intervalo
                Calendar startCal = (Calendar) dayCal.clone();
                startCal.set(Calendar.HOUR_OF_DAY, l.startMinutes / 60);
                startCal.set(Calendar.MINUTE, l.startMinutes % 60);
                startCal.set(Calendar.SECOND, 0);
                startCal.set(Calendar.MILLISECOND, 0);

                long triggerMs = startCal.getTimeInMillis() - alertBefore * 60_000L;
                if (triggerMs > nowMs + 5_000L && triggerMs < bestTriggerMs) {
                    bestTriggerMs = triggerMs;
                    bestLesson = l;
                    Calendar endCal = (Calendar) dayCal.clone();
                    endCal.set(Calendar.HOUR_OF_DAY, l.endMinutes / 60);
                    endCal.set(Calendar.MINUTE, l.endMinutes % 60);
                    endCal.set(Calendar.SECOND, 0);
                    endCal.set(Calendar.MILLISECOND, 0);
                    bestEndMs = endCal.getTimeInMillis();
                }
            }
        }

        if (bestLesson == null) return;

        Intent i = new Intent(ctx, AlarmReceiver.class);
        i.setAction(ACTION_CLASS_ALERT);
        i.putExtra("id", bestLesson.id);
        i.putExtra("title", bestLesson.title);
        i.putExtra("subtitle", bestLesson.subtitle);
        i.putExtra("timeRange", bestLesson.timeRange());
        i.putExtra("color", bestLesson.colorInt);
        i.putExtra("alertBefore", alertBefore);
        i.putExtra("timeoutMs", Math.max(300_000L, bestEndMs - bestTriggerMs));

        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, REQ_NEXT_ALERT, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        setExactSafe(am, bestTriggerMs, pi);
    }

    /**
     * Schedules the next widget refresh right when a class starts, ends, or every 15 min during school hours.
     */
    private static void scheduleNextWidgetTick(Context ctx, ScheduleModel.ScheduleData data) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        long nowMs = System.currentTimeMillis();
        long bestTickMs = nowMs + 15 * 60_000L; // fallback: every 15 min for progress bar

        Calendar today = Calendar.getInstance();
        int isoDay = calendarToIsoDay(today.get(Calendar.DAY_OF_WEEK));
        for (ScheduleModel.Lesson l : data.getByDay(isoDay)) {
            long sMs = timeTodayMs(l.startMinutes);
            long eMs = timeTodayMs(l.endMinutes);
            if (sMs > nowMs + 2_000L && sMs < bestTickMs) bestTickMs = sMs;
            if (eMs > nowMs + 2_000L && eMs < bestTickMs) bestTickMs = eMs;
        }

        Intent i = new Intent(ctx, AlarmReceiver.class);
        i.setAction(ACTION_WIDGET_TICK);
        PendingIntent pi = PendingIntent.getBroadcast(
                ctx, REQ_NEXT_TICK, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        setExactSafe(am, bestTickMs, pi);
    }

    public static void schedulePeriodicSync(Context ctx) {
        JobScheduler js = (JobScheduler) ctx.getSystemService(Context.JOB_SCHEDULER_SERVICE);
        if (js == null) return;
        ComponentName comp = new ComponentName(ctx, SyncJobService.class);
        JobInfo job = new JobInfo.Builder(SYNC_JOB_ID, comp)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .setPeriodic(30 * 60_000L) // every 30 min
                .setPersisted(true)
                .build();
        js.schedule(job);
    }

    private static void setExactSafe(AlarmManager am, long triggerMs, PendingIntent pi) {
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerMs, pi);
        }
    }

    private static long timeTodayMs(int minutes) {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, minutes / 60);
        c.set(Calendar.MINUTE, minutes % 60);
        c.set(Calendar.SECOND, 2);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static int calendarToIsoDay(int dow) {
        switch (dow) {
            case Calendar.MONDAY: return 1;
            case Calendar.TUESDAY: return 2;
            case Calendar.WEDNESDAY: return 3;
            case Calendar.THURSDAY: return 4;
            case Calendar.FRIDAY: return 5;
            case Calendar.SATURDAY: return 6;
            default: return 7;
        }
    }
}
