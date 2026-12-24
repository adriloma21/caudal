package com.suscripciones.calendario;

import android.app.KeyguardManager;
import android.os.Build;
import android.view.WindowManager;
import androidx.annotation.NonNull;
import androidx.biometric.BiometricManager.Authenticators;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Pide la huella, la cara o el PIN del móvil. */
@CapacitorPlugin(name = "Lock")
public class LockPlugin extends Plugin {

    @PluginMethod
    public void ask(PluginCall call) {
        getActivity().runOnUiThread(() -> {
            boolean secure = getContext().getSystemService(KeyguardManager.class).isDeviceSecure();
            // con la app ya en segundo plano no se puede preguntar, y nadie respondería
            if (!secure || getActivity().getSupportFragmentManager().isStateSaved()) {
                answer(call, false, secure);
                return;
            }
            BiometricPrompt prompt = new BiometricPrompt(getActivity(), ContextCompat.getMainExecutor(getContext()), new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(@NonNull BiometricPrompt.AuthenticationResult result) {
                    answer(call, true, true);
                }

                @Override
                public void onAuthenticationError(int code, @NonNull CharSequence message) {
                    answer(call, false, true);
                }
            });
            try {
                prompt.authenticate(new BiometricPrompt.PromptInfo.Builder()
                    .setTitle(call.getString("title", ""))
                    .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK | Authenticators.DEVICE_CREDENTIAL)
                    .setConfirmationRequired(false)
                    .build());
            } catch (RuntimeException e) {
                call.reject(e.getMessage());
            }
        });
    }

    private static void answer(PluginCall call, boolean ok, boolean secure) {
        call.resolve(new JSObject().put("ok", ok).put("secure", secure));
    }

    /** Que la vista de apps recientes no enseñe lo que había en pantalla. Antes de Android 13 eso impide también las capturas. */
    @PluginMethod
    public void hide(PluginCall call) {
        boolean on = Boolean.TRUE.equals(call.getBoolean("on", false));
        getActivity().runOnUiThread(() -> {
            if (Build.VERSION.SDK_INT >= 33) getActivity().setRecentsScreenshotEnabled(!on);
            else if (on) getActivity().getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
            else getActivity().getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            call.resolve();
        });
    }
}
