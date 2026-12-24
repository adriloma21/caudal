package com.suscripciones.calendario;

import android.os.Bundle;
import androidx.activity.EdgeToEdge;
import com.getcapacitor.BridgeActivity;

public class MainActivity extends BridgeActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        registerPlugin(BackdropPlugin.class);
        registerPlugin(CopyPlugin.class);
        registerPlugin(ExportPlugin.class);
        registerPlugin(LockPlugin.class);
        registerPlugin(GooglePlugin.class);
        registerPlugin(WidgetPlugin.class);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
    }
}
