package com.suscripciones.calendario.fuera

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.util.Log
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.viewModelScope
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.MainActivity
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Pestana
import com.suscripciones.calendario.R
import com.suscripciones.calendario.cobros.Acceso
import com.suscripciones.calendario.cobros.accesoDe
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Los accesos del icono. Se ponen desde el código y no en un XML porque cada acceso tiene que abrir
 * esta instalación y no otra (la de prueba tiene otro nombre de paquete).
 */
fun ponerAccesos(c: Context) {
    val atajos = c.getSystemService(ShortcutManager::class.java) ?: return
    try {
        atajos.dynamicShortcuts = Acceso.entries.mapIndexed { i, a ->
            val dibujo = when (a) { Acceso.SUSCRIPCION -> R.drawable.ic_acceso_suscripcion; Acceso.COMPRA -> R.drawable.ic_acceso_compra; Acceso.PATRIMONIO -> R.drawable.ic_acceso_patrimonio }
            ShortcutInfo.Builder(c, a.id).setShortLabel(a.corto).setLongLabel(a.largo).setIcon(Icon.createWithResource(c, dibujo)).setRank(i)
                .setIntent(Intent(c, MainActivity::class.java).setAction(a.accion)).build()
        }
    } catch (e: RuntimeException) { Log.e("accesos", "", e) }
}

fun accesoDe(i: Intent): Acceso? =
    // al volver desde «recientes», Android repite el toque anterior
    if (i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) null else accesoDe(i.action)

// solo cuenta el último acceso tocado
private var pendiente: Job? = null

/** Lo que pide la huella o el PIN los sigue pidiendo: aquí solo se espera a que la puerta se abra. */
fun Modelo.ir(a: Acceso) {
    pendiente?.cancel()
    // lo que hubiera abierto se cierra, y de Patrimonio se sale como siempre
    salirDePatrimonio()
    if (a != Acceso.SUSCRIPCION) { pestana = Pestana.PATRIMONIO; abrirBoveda() }
    pendiente = when (a) {
        Acceso.PATRIMONIO -> null
        Acceso.SUSCRIPCION -> viewModelScope.launch {
            snapshotFlow { !tapada }.first { it }
            abrir(Abierta.Buscar)
        }
        Acceso.COMPRA -> viewModelScope.launch {
            // el patrimonio se lee aparte, y la hoja no puede abrirse antes
            snapshotFlow { !enPatrimonio || patrimonioIlegible || (!tapada && patrimonio != null) }.first { it }
            // si entre tanto se ha ido a otro sitio o ha abierto otra cosa, ya no se abre
            if (enPatrimonio && !tapada && abierta == null) patrimonio?.abrir(HojaPatrimonio.Buscar)
        }
    }
}
