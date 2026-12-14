package br.com.leomir.horarios;

public class WidgetDayProvider extends BaseHorariosWidgetProvider {
    @Override
    protected WidgetRenderer.Type getWidgetType() {
        return WidgetRenderer.Type.FULL_DAY;
    }
}
