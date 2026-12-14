package br.com.leomir.horarios;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.widget.RemoteViews;

public class WidgetUpdater {

    public static void updateAllWidgets(Context ctx) {
        updateProvider(ctx, WidgetNowNextProvider.class, WidgetRenderer.Type.NOW_NEXT);
        updateProvider(ctx, WidgetMorningProvider.class, WidgetRenderer.Type.MORNING);
        updateProvider(ctx, WidgetAfternoonProvider.class, WidgetRenderer.Type.AFTERNOON);
        updateProvider(ctx, WidgetDayProvider.class, WidgetRenderer.Type.FULL_DAY);
        updateProvider(ctx, WidgetWeekProvider.class, WidgetRenderer.Type.WEEK);
    }

    public static void updateProvider(Context ctx, Class<?> providerClass, WidgetRenderer.Type type) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(ctx);
        int[] ids = mgr.getAppWidgetIds(new ComponentName(ctx, providerClass));
        if (ids == null || ids.length == 0) return;

        ScheduleModel.ScheduleData data = ScheduleRepository.load(ctx);
        for (int id : ids) {
            updateSingle(ctx, mgr, id, type, data);
        }
    }

    public static void updateSingle(Context ctx, AppWidgetManager mgr, int appWidgetId,
                                    WidgetRenderer.Type type, ScheduleModel.ScheduleData data) {
        Bundle opts = mgr.getAppWidgetOptions(appWidgetId);
        int minW = opts != null ? opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280) : 280;
        int minH = opts != null ? opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140) : 140;
        if (minW < 140) minW = 280;
        if (minH < 90) minH = 140;

        float density = ctx.getResources().getDisplayMetrics().density;
        // Clamp bitmap size so RemoteViews transaction stays well under Android's 1MB binder limit
        int pxW = Math.min(1080, Math.max(480, Math.round(minW * Math.min(density, 2.5f))));
        int pxH = Math.min(960, Math.max(240, Math.round(minH * Math.min(density, 2.5f))));

        Bitmap bmp = WidgetRenderer.render(ctx, data, type, pxW, pxH);

        RemoteViews rv = new RemoteViews(ctx.getPackageName(), R.layout.widget_canvas);
        rv.setImageViewBitmap(R.id.widget_image, bmp);

        Intent openIntent = new Intent(ctx, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                ctx, appWidgetId, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        rv.setOnClickPendingIntent(R.id.widget_root, pi);

        mgr.updateAppWidget(appWidgetId, rv);
    }
}
