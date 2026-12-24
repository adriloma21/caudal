package com.suscripciones.calendario

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.calendario.Calendario
import com.suscripciones.calendario.cobros.Cobro
import com.suscripciones.calendario.cobros.cobrosDelMes
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.CajaDelMovil
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.ui.CLARA
import com.suscripciones.calendario.ui.Inter
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.OSCURA
import java.time.LocalDate
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    /** Instalada como «Prueba Compose», aparte de la app de verdad, enseña datos inventados. */
    private val prueba get() = packageName.endsWith(".prueba")
    private val almacen by lazy { Almacen(CajaDelMovil(applicationContext)) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val hoy = remember { LocalDate.now() }
            var datos by remember { mutableStateOf(if (prueba) Datos(ejemplo(hoy)) else almacen.leer().datos) }
            val oscura = when (datos.tema) { Tema.SISTEMA -> isSystemInDarkTheme(); Tema.CLARO -> false; Tema.OSCURO -> true }
            LaunchedEffect(oscura) { val barra = SystemBarStyle.auto(0, 0) { oscura }; enableEdgeToEdge(barra, barra) }
            val color = if (oscura) OSCURA else CLARA
            val cobrosDe = remember(datos.subs) { val subs = datos.subs; val hechos = HashMap<YearMonth, List<Cobro>>(); { mes: YearMonth -> hechos.getOrPut(mes) { cobrosDelMes(subs, mes, hoy) } } }
            CompositionLocalProvider(LocalPaleta provides color) {
                Box(Modifier.fillMaxSize().background(color.fondo), Alignment.TopCenter) {
                    Column(Modifier.verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing).widthIn(max = 464.dp).padding(20.dp, 32.dp, 20.dp, 32.dp), Arrangement.spacedBy(32.dp), Alignment.CenterHorizontally) {
                        Calendario(cobrosDe, hoy)
                        if (prueba) BasicText("Prototipo con datos inventados", style = TextStyle(color.textoSuave, 13.sp, fontFamily = Inter))
                        Box(Modifier.heightIn(min = 44.dp).clip(CircleShape).background(color.superficie).clickable {
                            datos = datos.copy(tema = if (oscura) Tema.CLARO else Tema.OSCURO)
                            if (!prueba) almacen.guardar(datos)
                        }.padding(horizontal = 20.dp), Alignment.Center) {
                            BasicText(if (oscura) "Ver en claro" else "Ver en oscuro", style = TextStyle(color.texto, 14.sp, fontFamily = Inter))
                        }
                    }
                }
            }
        }
    }
}
