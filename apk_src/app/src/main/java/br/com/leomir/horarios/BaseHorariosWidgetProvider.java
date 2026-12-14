package br.com.leomir.horarios;

import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.os.Bundle;

public abstract class BaseHorariosWidgetProvider extends AppWidgetProvider {

    protected abstract WidgetRenderer.Type getWidgetType();

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        ScheduleModel.ScheduleData data = ScheduleRepository.load(context);
        for (int id : appWidgetIds) {
            WidgetUpdater.updateSingle(context, appWidgetManager, id, getWidgetType(), data);
        }
        AlarmScheduler.scheduleAll(context);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager,
                                          int appWidgetId, Bundle newOptions) {
        ScheduleModel.ScheduleData data = ScheduleRepository.load(context);
        WidgetUpdater.updateSingle(context, appWidgetManager, appWidgetId, getWidgetType(), data);
    }
}
