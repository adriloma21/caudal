package com.suscripciones.calendario

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.suscripciones.calendario.fuera.Avisador
import com.suscripciones.calendario.fuera.toqueDe

class MainActivity : ComponentActivity() {
    private val modelo: Modelo by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) atender(intent)
        setContent { App(modelo, ::pedirPermiso) { oscura -> pintarBarras(oscura) } }
    }
    private fun pintarBarras(oscura: Boolean) {
        val barra = SystemBarStyle.auto(0, 0) { oscura }
        enableEdgeToEdge(barra, barra)
        // sin la franja que Android pone detrás de sus botones
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
    }
    override fun onResume() { super.onResume(); modelo.alVolver(permiso()) }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); atender(intent) }
    private fun atender(i: Intent) { toqueDe(i)?.let(modelo::atender) }

    private fun permiso() = Avisador.permiso(this, Build.VERSION.SDK_INT >= 33 && shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))
    private val preguntar = registerForActivityResult(ActivityResultContracts.RequestPermission()) { Avisador.preguntado(this); modelo.permitir(permiso()) }
    private fun pedirPermiso() { if (Build.VERSION.SDK_INT >= 33) preguntar.launch(Manifest.permission.POST_NOTIFICATIONS) }
}
