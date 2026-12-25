package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.previsionDe
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.tocable
import java.time.LocalDate

/** Las cuotas de los doce meses que vienen, plegadas hasta que se tocan. */
@Composable
fun PrevisionDelAno(subs: List<Suscripcion>, hoy: LocalDate) {
    val p = remember(subs, hoy) { previsionDe(subs, hoy) } ?: return
    val color = LocalPaleta.current
    var abierta by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().semantics { stateDescription = if (abierta) "Abierto" else "Cerrado" }.tocable(if (abierta) "Cerrar" else "Ver mes a mes") { abierta = !abierta }.heightIn(min = 56.dp),
            Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
        ) {
            Icono("calendario", color.texto, lado = 24.dp)
            Column(Modifier.weight(1f)) { Texto("Próximos 12 meses", peso = 600, alto = 1.3f); Suave("${p.total} en cuotas, mes a mes", tamano = 14.sp, cifras = true) }
            Icono(if (abierta) "desplegar" else "seguir", color.textoSuave)
        }
        if (abierta) Column(Modifier.fillMaxWidth().padding(top = 8.dp), Arrangement.spacedBy(12.dp)) {
            p.resto?.let { Suave(it, tamano = 14.sp, cifras = true) }
            for (m in p.meses) Column(Modifier.semantics(mergeDescendants = true) { }, Arrangement.spacedBy(5.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
                    Texto(m.nombre, Modifier.weight(1f), 14.sp, peso = if (m.sueltos.isEmpty()) 400 else 700)
                    Texto(m.total, tamano = 14.sp, peso = if (m.sueltos.isEmpty()) 500 else 700, cifras = true)
                }
                // los meses con pagos que no son de cada mes se ven en el color fuerte
                if (m.lleno > 0) Box(Modifier.fillMaxWidth(m.lleno).widthIn(min = 6.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(if (m.sueltos.isEmpty()) color.borde else color.texto))
                for (s in m.sueltos) Suave("Incluye $s", tamano = 14.sp, cifras = true)
            }
            if (p.conPruebas) Suave("Cuenta también las pruebas gratis, por si no las cancelas.", tamano = 14.sp)
        }
    }
}
