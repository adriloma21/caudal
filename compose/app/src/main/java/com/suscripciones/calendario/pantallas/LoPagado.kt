package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.loPagadoDe
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import java.time.LocalDate

/** En la ficha: cuánto se lleva pagado en ella, desde cuándo y cuánto se ahorraría al año sin ella. */
@Composable
fun LoQueLlevas(sub: Suscripcion, hoy: LocalDate) {
    val p = remember(sub, hoy) { loPagadoDe(sub, hoy) }
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }) {
        Titulo("Lo que llevas pagado", Modifier.padding(bottom = 4.dp))
        p.total?.let { Texto(it, tamano = 32.sp, peso = 700, familia = Ancha, cifras = true, alto = 1.2f) }
        Suave(p.detalle, tamano = 14.sp)
        p.ahorro?.let {
            Column(Modifier.padding(top = 12.dp, bottom = 12.dp)) { Raya() }
            Texto(it, cifras = true)
        }
    }
}
