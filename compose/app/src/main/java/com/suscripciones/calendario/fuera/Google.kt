package com.suscripciones.calendario.fuera

import android.accounts.Account
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.google.android.gms.tasks.Tasks
import com.suscripciones.calendario.BuildConfig
import com.suscripciones.calendario.datos.FalloNube
import com.suscripciones.calendario.datos.Motivo
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

/**
 * El permiso para la carpeta oculta de la app en Drive. Google reconoce la app por su paquete y su firma, así que aquí no hay
 * ninguna clave. El permiso no se guarda: los servicios de Google lo renuevan.
 */
object Google {
    private val CARPETA = Scope("https://www.googleapis.com/auth/drive.appdata")
    /** Solo en los APK para el Drive de mentira (`drive-falso.mjs`). */
    private val falso get() = BuildConfig.DRIVE_FALSO.isNotEmpty()

    private fun exigirServicios(contexto: Context) {
        if (GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(contexto) != ConnectionResult.SUCCESS) throw FalloNube(Motivo.SIN_SERVICIOS)
    }
    private fun permisoDe(r: AuthorizationResult): String = r.accessToken?.takeIf { CARPETA.scopeUri in r.grantedScopes } ?: throw FalloNube(Motivo.SIN_PERMISO)
    private fun falloDe(e: Throwable?): FalloNube = e as? FalloNube ?: FalloNube(
        when ((e as? ApiException)?.statusCode) {
            null -> Motivo.OTRO
            CommonStatusCodes.CANCELED -> Motivo.CANCELADO
            CommonStatusCodes.NETWORK_ERROR, CommonStatusCodes.TIMEOUT -> Motivo.SIN_RED
            CommonStatusCodes.DEVELOPER_ERROR -> Motivo.SIN_ALTA
            CommonStatusCodes.SIGN_IN_REQUIRED, CommonStatusCodes.INVALID_ACCOUNT -> Motivo.SIN_PERMISO
            else -> if ("UNREGISTERED_ON_API_CONSOLE" in e.message.orEmpty()) Motivo.SIN_ALTA else Motivo.OTRO
        }, e?.message.orEmpty(), e,
    )

    /** Sin enseñar nada. Espera a los servicios de Google: fuera de la pantalla. */
    fun callado(contexto: Context, correo: String): (String?) -> String = fun(caducado: String?): String {
        if (falso) return "falso"
        exigirServicios(contexto)
        val cliente = Identity.getAuthorizationClient(contexto)
        fun <T> esperar(t: Task<T>): T = try { Tasks.await(t, 30, TimeUnit.SECONDS) } catch (e: ExecutionException) { throw falloDe(e.cause) } catch (e: TimeoutException) { throw FalloNube(Motivo.SIN_RED, causa = e) }
        if (caducado != null) try { esperar(cliente.clearToken(ClearTokenRequest.builder().setToken(caducado).build())) } catch (_: FalloNube) { }
        val r = esperar(cliente.authorize(AuthorizationRequest.builder().setRequestedScopes(listOf(CARPETA)).setAccount(Account(correo, "com.google")).build()))
        if (r.hasResolution()) throw FalloNube(Motivo.SIN_PERMISO)
        return permisoDe(r)
    }
    /** Deja elegir la cuenta. `ensenar` abre la pantalla de Google, y su respuesta se lee con `respuestaDe`. */
    fun pedir(pantalla: Activity, ensenar: (IntentSender) -> Unit, alAcabar: (Result<String>) -> Unit) {
        if (falso) return alAcabar(Result.success("falso"))
        try { exigirServicios(pantalla) } catch (e: FalloNube) { return alAcabar(Result.failure(e)) }
        Identity.getAuthorizationClient(pantalla)
            .authorize(AuthorizationRequest.builder().setRequestedScopes(listOf(CARPETA)).setPrompt(AuthorizationRequest.Prompt.SELECT_ACCOUNT).build())
            .addOnSuccessListener { r ->
                val pregunta = r.pendingIntent
                if (!r.hasResolution()) alAcabar(runCatching { permisoDe(r) })
                else if (pregunta == null) alAcabar(Result.failure(FalloNube(Motivo.SIN_PERMISO)))
                // si mientras tanto Android ha rehecho la pantalla, ya no se puede preguntar desde esta
                else try { ensenar(pregunta.intentSender) } catch (e: RuntimeException) { alAcabar(Result.failure(FalloNube(Motivo.CANCELADO, causa = e))) }
            }
            .addOnFailureListener { alAcabar(Result.failure(falloDe(it))) }
    }
    fun respuestaDe(pantalla: Activity, codigo: Int, datos: Intent?): Result<String> = try {
        Result.success(permisoDe(Identity.getAuthorizationClient(pantalla).getAuthorizationResultFromIntent(datos ?: throw FalloNube(Motivo.CANCELADO))))
    } catch (e: FalloNube) { Result.failure(e) } catch (e: ApiException) {
        Result.failure(if (codigo != Activity.RESULT_OK && e.statusCode == CommonStatusCodes.INTERNAL_ERROR) FalloNube(Motivo.CANCELADO, causa = e) else falloDe(e))
    }
}
