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
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.suscripciones.calendario.ui.CLARA
import com.suscripciones.calendario.ui.Inter
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.OSCURA
import java.time.LocalDate
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val sistema = isSystemInDarkTheme()
            var oscura by rememberSaveable { mutableStateOf(sistema) }
            LaunchedEffect(oscura) { val barra = SystemBarStyle.auto(0, 0) { oscura }; enableEdgeToEdge(barra, barra) }
            val color = if (oscura) OSCURA else CLARA
            val hoy = remember { LocalDate.now() }
            val cobrosDe = remember { val subs = ejemplo(hoy); val hechos = HashMap<YearMonth, List<Cobro>>(); { mes: YearMonth -> hechos.getOrPut(mes) { cobrosDelMes(subs, mes, hoy) } } }
            CompositionLocalProvider(LocalPaleta provides color) {
                Box(Modifier.fillMaxSize().background(color.fondo), Alignment.TopCenter) {
                    Column(Modifier.verticalScroll(rememberScrollState()).windowInsetsPadding(WindowInsets.safeDrawing).widthIn(max = 464.dp).padding(20.dp, 32.dp, 20.dp, 32.dp), Arrangement.spacedBy(32.dp), Alignment.CenterHorizontally) {
                        Calendario(cobrosDe, hoy)
                        BasicText("Prototipo con datos inventados", style = TextStyle(color.textoSuave, 13.sp, fontFamily = Inter))
                        Box(Modifier.heightIn(min = 44.dp).clip(CircleShape).background(color.superficie).clickable { oscura = !oscura }.padding(horizontal = 20.dp), Alignment.Center) {
                            BasicText(if (oscura) "Ver en claro" else "Ver en oscuro", style = TextStyle(color.texto, 14.sp, fontFamily = Inter))
                        }
                    }
                }
            }
        }
    }
}
