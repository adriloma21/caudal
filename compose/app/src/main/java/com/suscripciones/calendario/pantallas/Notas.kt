package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.datos.Nota
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto

@Composable
fun Notas(notas: List<Nota>, instalada: String) = Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
    val color = LocalPaleta.current
    notas.forEachIndexed { i, n ->
        if (i > 0) Raya()
        Column {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Texto(n.version, Modifier.semantics { heading() }, 20.sp, peso = 500, familia = Ancha)
                if (n.version == instalada) Texto("Tu versión", Modifier.clip(CircleShape).background(color.superficie).padding(12.dp, 2.dp), 14.sp)
            }
            Suave(listOfNotNull(n.titulo, n.dia?.let(::fechaCompleta)).joinToString(" · "), Modifier.padding(top = 4.dp), 14.sp)
            for ((clase, lineas) in n.cambios) Column(Modifier.padding(top = 16.dp), Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Icono(clase.icono, color.textoSuave, lado = 16.dp); Texto(clase.nombre, tamano = 14.sp, peso = 600) }
                for (l in lineas) Texto(l, Modifier.padding(start = 24.dp))
            }
        }
    }
}
