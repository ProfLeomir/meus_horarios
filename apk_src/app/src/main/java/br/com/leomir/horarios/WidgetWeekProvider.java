package br.com.leomir.horarios;

public class WidgetWeekProvider extends BaseHorariosWidgetProvider {
    @Override
    protected WidgetRenderer.Type getWidgetType() {
        return WidgetRenderer.Type.WEEK;
    }
}
