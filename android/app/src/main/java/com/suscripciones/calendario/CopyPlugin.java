package com.suscripciones.calendario;

import android.content.ClipData;
import android.content.ClipboardManager;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Copia un texto: el WebView no deja que la página escriba en el portapapeles. */
@CapacitorPlugin(name = "Copy")
public class CopyPlugin extends Plugin {

    @PluginMethod
    public void text(PluginCall call) {
        String text = call.getString("text", "");
        getActivity().runOnUiThread(() -> {
            try {
                getContext().getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Cuenta", text));
                call.resolve();
            } catch (RuntimeException e) {
                call.reject(e.getMessage());
            }
        });
    }
}
