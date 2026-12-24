package com.suscripciones.calendario;

import android.graphics.Color;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Pinta el fondo de la ventana, que se ve tras las barras del sistema cuando el WebView no llega hasta ellas. */
@CapacitorPlugin(name = "Backdrop")
public class BackdropPlugin extends Plugin {

    @PluginMethod
    public void paint(PluginCall call) {
        int color = Color.parseColor(call.getString("color", "#F7F4EF"));
        getActivity().runOnUiThread(() -> {
            getActivity().getWindow().getDecorView().setBackgroundColor(color);
            call.resolve();
        });
    }
}
