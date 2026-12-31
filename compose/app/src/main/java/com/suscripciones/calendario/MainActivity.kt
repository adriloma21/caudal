package com.suscripciones.calendario

import android.Manifest
import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.cobros.TIPO_EXCEL
import com.suscripciones.calendario.fuera.accesoDe
import com.suscripciones.calendario.fuera.Avisador
import com.suscripciones.calendario.fuera.esDeRepaso
import com.suscripciones.calendario.fuera.esDeSaldos
import com.suscripciones.calendario.fuera.Google
import com.suscripciones.calendario.fuera.ir
import com.suscripciones.calendario.fuera.ponerAccesos
import com.suscripciones.calendario.fuera.toqueDe
import java.io.File
import java.io.IOException
import com.suscripciones.calendario.datos.TIPO_COPIA
import com.suscripciones.calendario.datos.TOPE_COPIA
import com.suscripciones.calendario.datos.leerHasta

class MainActivity : ComponentActivity(), Movil {
    private val dueno: Dueno by viewModels()
    private val modelo get() = dueno.modelo

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ocultar(modelo.datos.ajustes.bloqueo)
        impedirCapturas(modelo.privado)
        ponerAccesos(this)
        if (savedInstanceState == null) atender(intent)
        setContent { App(modelo, this) }
    }
    override fun onStart() { super.onStart(); modelo.alEntrar() }
    override fun onResume() { super.onResume(); modelo.alVolver(permiso()) }
    // con el foco y un respiro: si se pregunta mientras la app aún está entrando, Android cree que delante hay otra y cierra la pregunta
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.postDelayed({ if (hasWindowFocus()) modelo.preguntarSiHaceFalta(this) }, 250)
    }
    // girar el móvil no es salir
    override fun onStop() { super.onStop(); if (!isChangingConfigurations) modelo.alSalir() }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); atender(intent) }
    private fun atender(i: Intent) { toqueDe(i)?.let(modelo::atender); accesoDe(i)?.let(modelo::ir); if (esDeSaldos(i)) modelo.verSaldos(); if (esDeRepaso(i)) modelo.verRepaso() }
    override fun irse() { moveTaskToBack(true) }

    override fun pintarBarras(arriba: Boolean, abajo: Boolean) {
        enableEdgeToEdge(SystemBarStyle.auto(0, 0) { arriba }, SystemBarStyle.auto(0, 0) { abajo })
        // sin la franja que Android pone detrás de sus botones
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
    }

    private fun permiso() = Avisador.permiso(this, Build.VERSION.SDK_INT >= 33 && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
    private val preguntar = registerForActivityResult(ActivityResultContracts.RequestPermission()) { Avisador.preguntado(this); modelo.permitir(permiso()) }
    override fun pedirPermiso() { if (Build.VERSION.SDK_INT >= 33) preguntar.launch(Manifest.permission.POST_NOTIFICATIONS) }

    private var oculta = false; private var sinCapturas = false
    override fun ocultar(si: Boolean) { oculta = si; protegerPantalla() }
    override fun impedirCapturas(si: Boolean) { sinCapturas = si; protegerPantalla() }
    // antes de Android 13, para que no salga entre las recientes hay que impedir también las capturas
    private fun protegerPantalla() {
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(!oculta)
        if (sinCapturas || (oculta && Build.VERSION.SDK_INT < 33)) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }

    private fun responder(r: Respuesta) { modelo.alResponder?.let { modelo.alResponder = null; it(r) } }
    override fun pedirLlave(titulo: String, alResponder: (Respuesta) -> Unit) {
        modelo.alResponder = alResponder
        val cerrojo = getSystemService(KeyguardManager::class.java)
        if (!cerrojo.isDeviceSecure) return responder(Respuesta.SIN_LLAVE)
        try {
            @Suppress("DEPRECATION") if (Build.VERSION.SDK_INT >= 30) pedirHuella(titulo) else pin.launch(cerrojo.createConfirmDeviceCredentialIntent(titulo, null))
        } catch (e: RuntimeException) { Log.e("bloqueo", "", e); responder(Respuesta.NO) }
    }
    @RequiresApi(30)
    private fun pedirHuella(titulo: String) = BiometricPrompt.Builder(this).setTitle(titulo).setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL).setConfirmationRequired(false).build()
        .authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
            private val para = modelo.alResponder
            // si entre tanto se ha vuelto a preguntar, esta respuesta ya no cuenta
            private fun dar(r: Respuesta) { if (modelo.alResponder === para) responder(r) }
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = dar(Respuesta.SI)
            override fun onAuthenticationError(code: Int, message: CharSequence) = dar(Respuesta.NO)
        })
    /** Hasta Android 10: la pantalla de desbloqueo del propio móvil. */
    private val pin = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { responder(if (it.resultCode == RESULT_OK) Respuesta.SI else Respuesta.NO) }

    private val cuenta = registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { modelo.alConectar(Google.respuestaDe(this, it.resultCode, it.data)) }
    override fun pedirGoogle() = Google.pedir(this, { cuenta.launch(IntentSenderRequest.Builder(it).build()) }, modelo::alConectar)

    private val elegirSitio = registerForActivityResult(ActivityResultContracts.CreateDocument(TIPO_EXCEL)) { donde -> if (donde != null) modelo.exportar(Excel.GUARDADO, { b -> (contentResolver.openOutputStream(donde, "wt") ?: throw IOException("sin salida")).use { it.write(b) } }) }
    override fun guardarExcel() { try { elegirSitio.launch(modelo.nombreExcel) } catch (e: ActivityNotFoundException) { compartirExcel() } }
    override fun compartirExcel() {
        // solo se conserva el último: la app que lo recibe puede tardar en leerlo
        val carpeta = File(applicationContext.cacheDir, "export"); val archivo = File(carpeta, modelo.nombreExcel)
        modelo.exportar(Excel.NADA, { b -> carpeta.listFiles()?.forEach { it.delete() }; carpeta.mkdirs(); archivo.writeBytes(b) }) { enviar(archivo) }
    }
    private val elegirCopiaNueva = registerForActivityResult(ActivityResultContracts.CreateDocument(TIPO_COPIA)) { donde ->
        if (donde != null) modelo.guardarCopiaEn({ b -> (contentResolver.openOutputStream(donde, "wt") ?: throw IOException("sin salida")).use { it.write(b) } })
    }
    override fun guardarCopia() { try { elegirCopiaNueva.launch(modelo.nombreCopia) } catch (e: ActivityNotFoundException) { compartirCopia() } }
    override fun compartirCopia() {
        val carpeta = File(applicationContext.cacheDir, "export"); val archivo = File(carpeta, modelo.nombreCopia)
        modelo.guardarCopiaEn({ b -> carpeta.listFiles()?.forEach { it.delete() }; carpeta.mkdirs(); archivo.writeBytes(b) }, { enviar(archivo, TIPO_COPIA) }, aviso = null)
    }
    private val elegirCopiaVieja = registerForActivityResult(ActivityResultContracts.OpenDocument()) { donde ->
        // hasta aquí llega una copia de verdad; lo demás no se carga en memoria
        if (donde != null) modelo.elegirCopia { (contentResolver.openInputStream(donde) ?: throw IOException("sin entrada")).use { leerHasta(it, TOPE_COPIA) } }
    }
    // cualquier tipo: según de dónde venga, Android no sabe qué es un .caudal
    override fun abrirCopia() { try { elegirCopiaVieja.launch(arrayOf("*/*")) } catch (e: ActivityNotFoundException) { Log.e("copia", "", e) } }
    private fun enviar(archivo: File, tipo: String = TIPO_EXCEL) {
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", archivo)
        val enviar = Intent(Intent.ACTION_SEND).setType(tipo).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION).apply { clipData = ClipData.newRawUri(null, uri) }
        startActivity(Intent.createChooser(enviar, null))
    }
}
