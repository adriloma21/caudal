package com.suscripciones.calendario;

import android.content.Intent;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.IOException;

/** Pasa al widget los próximos cobros y avisa a la app cuando se toca uno. */
@CapacitorPlugin(name = "Widget")
public class WidgetPlugin extends Plugin {

    @PluginMethod
    public void set(PluginCall call) {
        try {
            ChargesWidget.save(getContext(), call.getString("data", "{}"));
            ChargesWidget.refresh(getContext());
            call.resolve();
        } catch (IOException e) {
            call.reject("No se ha podido guardar", e);
        }
    }

    @Override
    protected void handleOnNewIntent(Intent intent) {
        super.handleOnNewIntent(intent);
        String sub = intent.getStringExtra(ChargesWidget.SUB), day = intent.getStringExtra(ChargesWidget.DAY);
        // al volver desde «recientes», Android repite el toque anterior
        if (sub == null || day == null || (intent.getFlags() & Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return;
        notifyListeners("open", new JSObject().put("sub", sub).put("day", day), true);
    }
}
