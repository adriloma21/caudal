package com.suscripciones.calendario;

import android.accounts.Account;
import android.app.Activity;
import android.content.Intent;
import androidx.activity.result.ActivityResult;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.auth.api.identity.AuthorizationClient;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.ClearTokenRequest;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.ConnectionResult;
import com.google.android.gms.common.GoogleApiAvailability;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.CommonStatusCodes;
import com.google.android.gms.common.api.Scope;
import java.util.Collections;

/**
 * Pide permiso para la carpeta oculta de la app en Drive. Google reconoce la app por su paquete y su firma,
 * así que aquí no hay ninguna clave. El permiso no se guarda: los servicios de Google lo renuevan.
 */
@CapacitorPlugin(name = "Google")
public class GooglePlugin extends Plugin {

    private static final Scope APP_FOLDER = new Scope("https://www.googleapis.com/auth/drive.appdata");
    private ActivityResultLauncher<IntentSenderRequest> screen;
    private PluginCall waiting;

    @Override
    public void load() {
        screen = bridge.registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), this::onAnswer);
    }

    @PluginMethod
    public void authorize(PluginCall call) {
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(getContext()) != ConnectionResult.SUCCESS) {
            call.reject("Sin servicios de Google", "noservices");
            return;
        }
        AuthorizationClient client = Identity.getAuthorizationClient(getActivity());
        String expired = call.getString("expired");
        if (expired == null) {
            request(client, call);
        } else {
            client.clearToken(ClearTokenRequest.builder().setToken(expired).build()).addOnCompleteListener(done -> request(client, call));
        }
    }

    private void request(AuthorizationClient client, PluginCall call) {
        boolean ask = Boolean.TRUE.equals(call.getBoolean("ask", false));
        String account = call.getString("account");
        AuthorizationRequest.Builder wanted = AuthorizationRequest.builder().setRequestedScopes(Collections.singletonList(APP_FOLDER));
        if (ask) wanted.setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT);
        if (account != null && !account.isEmpty()) wanted.setAccount(new Account(account, "com.google"));
        client
            .authorize(wanted.build())
            .addOnSuccessListener(result -> {
                if (!result.hasResolution()) {
                    give(call, result);
                } else if (!ask || result.getPendingIntent() == null) {
                    call.reject("Hace falta permiso", "signin");
                } else {
                    if (waiting != null) waiting.reject("Sustituida por otra petición", "cancelled");
                    waiting = call;
                    screen.launch(new IntentSenderRequest.Builder(result.getPendingIntent().getIntentSender()).build());
                }
            })
            .addOnFailureListener(error -> fail(call, error));
    }

    private void onAnswer(ActivityResult answer) {
        PluginCall call = waiting;
        waiting = null;
        if (call == null) return;
        Intent data = answer.getData();
        if (data == null) {
            call.reject("Cancelado", "cancelled");
            return;
        }
        try {
            give(call, Identity.getAuthorizationClient(getActivity()).getAuthorizationResultFromIntent(data));
        } catch (ApiException error) {
            if (answer.getResultCode() != Activity.RESULT_OK && error.getStatusCode() == CommonStatusCodes.INTERNAL_ERROR) call.reject("Cancelado", "cancelled", error);
            else fail(call, error);
        }
    }

    private void give(PluginCall call, AuthorizationResult result) {
        if (result.getAccessToken() == null || !result.getGrantedScopes().contains(APP_FOLDER.getScopeUri())) {
            call.reject("Permiso no concedido", "signin");
            return;
        }
        call.resolve(new JSObject().put("token", result.getAccessToken()));
    }

    private void fail(PluginCall call, Exception error) {
        String code = "other";
        if (error instanceof ApiException) {
            switch (((ApiException) error).getStatusCode()) {
                case CommonStatusCodes.CANCELED: code = "cancelled"; break;
                case CommonStatusCodes.NETWORK_ERROR:
                case CommonStatusCodes.TIMEOUT: code = "offline"; break;
                case CommonStatusCodes.DEVELOPER_ERROR: code = "setup"; break;
                case CommonStatusCodes.SIGN_IN_REQUIRED:
                case CommonStatusCodes.INVALID_ACCOUNT: code = "signin"; break;
                default: if (String.valueOf(error.getMessage()).contains("UNREGISTERED_ON_API_CONSOLE")) code = "setup";
            }
        }
        call.reject(String.valueOf(error.getMessage()), code, error);
    }
}
