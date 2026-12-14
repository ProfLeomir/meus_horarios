package br.com.leomir.horarios;

public class WidgetNowNextProvider extends BaseHorariosWidgetProvider {
    @Override
    protected WidgetRenderer.Type getWidgetType() {
        return WidgetRenderer.Type.NOW_NEXT;
    }
}
