package com.suscripciones.calendario

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.suscripciones.calendario.datos.Caja
import com.suscripciones.calendario.datos.DONDE_ESTA_LA_VERSION
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.leerWeb
import com.suscripciones.calendario.fuera.Avisador
import com.suscripciones.calendario.fuera.Google
import com.suscripciones.calendario.patrimonio.CifradorDelMovil
import java.io.File
import java.util.concurrent.Executors
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher

/** Donde guardaba la app web (el complemento Preferences de Capacitor): al actualizar, los datos siguen ahí. */
class CajaDelMovil(contexto: Context, nombre: String = "CapacitorStorage") : Caja {
    private val prefs: SharedPreferences = contexto.getSharedPreferences(nombre, Context.MODE_PRIVATE)
    override fun leer(clave: String): String? = prefs.getString(clave, null)
    /** commit y no apply: hay que saber si de verdad se ha guardado. */
    override fun escribir(clave: String, valor: String?): Boolean = prefs.edit().putString(clave, valor).commit()
}

class AparatoAndroid(private val app: Application) : Aparato {
    /** Instalada como «Prueba Compose», aparte de la app de verdad. */
    override val prueba = app.packageName.endsWith(".prueba")
    override val version: String = app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()
    override val caja: Caja = CajaDelMovil(app)
    override fun cifrador(nombre: String) = CifradorDelMovil(nombre)

    private val pantalla = Handler(Looper.getMainLooper())
    // de uno en uno y fuera de la pantalla: guardar espera al disco
    private val hilo = Executors.newSingleThreadExecutor()
    override fun enDisco(hacer: () -> Unit) = hilo.execute(hacer)
    override val disco: CoroutineContext = hilo.asCoroutineDispatcher()
    override fun enPantalla(hacer: () -> Unit) { pantalla.post(hacer) }
    override val red: CoroutineContext = Dispatchers.IO
    // el Excel del patrimonio va sin cifrar: la copia que se hizo para compartirlo no se queda en la app
    init { hilo.execute { File(app.cacheDir, "export").listFiles()?.filter { it.name.startsWith("Patrimonio") }?.forEach { it.delete() } } }
    // el reloj que no se puede cambiar en los ajustes del móvil
    override fun reloj() = SystemClock.elapsedRealtime()

    override fun ponerFuera(): String? {
        var problema: String? = null
        try { Avisador.poner(app) } catch (e: RuntimeException) { Log.e("avisos", "", e); problema = "No se han podido programar los avisos." }
        try { ChargesWidget.refrescar(app) } catch (e: RuntimeException) { Log.e("widget", "", e) }
        return problema
    }
    override fun quitarAviso(id: Int) = Avisador.quitar(app, id)

    override fun permisoDrive(correo: String): suspend (String?) -> String {
        val pedir = Google.callado(app, correo)
        return { caducado -> pedir(caducado) }
    }
    // los datos inventados nunca se mezclan con la copia de la app de verdad
    override fun drive(permiso: suspend (String?) -> String) = if (BuildConfig.DRIVE_FALSO.isEmpty()) Drive(permiso, prefijo = if (prueba) "prueba-" else "") else Drive(permiso, base = BuildConfig.DRIVE_FALSO, prefijo = if (prueba) "prueba-" else "")

    private val conexion = app.getSystemService(ConnectivityManager::class.java)
    private var alHaberRed: ConnectivityManager.NetworkCallback? = null
    override fun alVolverLaRed(hacer: () -> Unit) {
        val aviso = object : ConnectivityManager.NetworkCallback() { override fun onAvailable(network: Network) { pantalla.post(hacer) } }
        try { conexion.registerDefaultNetworkCallback(aviso); alHaberRed = aviso } catch (e: RuntimeException) { Log.e("copia", "", e) }
    }

    override suspend fun versionPublicada() = leerWeb(if (BuildConfig.DRIVE_FALSO.isEmpty()) DONDE_ESTA_LA_VERSION else BuildConfig.DRIVE_FALSO + "/version.json")

    override fun notas() = app.assets.open("notas.json").bufferedReader().use { it.readText() }

    override fun cerrar() {
        try { alHaberRed?.let(conexion::unregisterNetworkCallback) } catch (_: RuntimeException) { }
        hilo.shutdown() // lo que falte por guardar se guarda
    }
}

/** El modelo, guardado aquí para que sobreviva a girar el móvil. */
class Dueno(app: Application) : AndroidViewModel(app) {
    val modelo = Modelo(AparatoAndroid(app), viewModelScope)
    override fun onCleared() = modelo.soltar()
}
