package com.suscripciones.calendario.pantallas

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CampoHora
import com.suscripciones.calendario.ui.Geist
import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo

private val TEMAS = listOf(Tema.SISTEMA to "Automático", Tema.CLARO to "Claro", Tema.OSCURO to "Oscuro")

@Composable
private fun Seccion(titulo: String, contenido: @Composable () -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Titulo(titulo); contenido() }

@Composable
fun Ajustes(datos: Datos, permiso: Permiso, prueba: Boolean, alPedir: () -> Unit, alCambiar: ((Datos) -> Datos) -> Unit) {
    val contexto = LocalContext.current
    Texto("Ajustes", Modifier.semantics { heading() }, 28.sp, peso = 500, familia = Geist, alto = 1.2f, juntar = -.02f)
    Seccion("Aspecto") { Opciones(TEMAS, datos.tema) { t -> alCambiar { it.copy(tema = t) } } }
    Seccion("Avisos") {
        when (permiso) {
            Permiso.SI -> {
                CampoHora("Hora", datos.hora) { h -> alCambiar { it.copy(hora = h) } }
                Suave("Android puede retrasarlos hasta una hora para ahorrar batería. Los días de antelación se eligen en cada suscripción.", tamano = 14.sp)
            }
            Permiso.NO -> {
                Suave("Android los tiene bloqueados. Actívalos en los ajustes del móvil.", tamano = 14.sp)
                Boton("Abrir ajustes del móvil") { contexto.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, contexto.packageName)) }
            }
            Permiso.PREGUNTAR -> { Suave("Recibe un aviso antes de cada cobro.", tamano = 14.sp); Boton("Activar avisos", alTocar = alPedir) }
        }
    }
    if (prueba) Suave("Versión de prueba, con datos inventados que puedes tocar sin miedo: no son los de tu app.", tamano = 14.sp)
}
