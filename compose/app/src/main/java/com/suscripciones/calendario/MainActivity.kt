package com.suscripciones.calendario

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels

class MainActivity : ComponentActivity() {
    private val modelo: Modelo by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App(modelo) { oscura -> pintarBarras(oscura) } }
    }
    private fun pintarBarras(oscura: Boolean) {
        val barra = SystemBarStyle.auto(0, 0) { oscura }
        enableEdgeToEdge(barra, barra)
        // sin la franja que Android pone detrás de sus botones
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
    }
    override fun onResume() { super.onResume(); modelo.mirarFecha() }
}
