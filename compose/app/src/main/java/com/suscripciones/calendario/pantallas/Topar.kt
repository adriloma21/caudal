package com.suscripciones.calendario.pantallas

import com.suscripciones.calendario.ui.ImporteGrande
import com.suscripciones.calendario.ui.Signo
import com.suscripciones.calendario.ui.hito
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.cobros.notaDelTope
import com.suscripciones.calendario.cobros.topeEscrito
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.tocable

/** Poner, cambiar o quitar el tope al mes. */
@Composable
fun Topar(tope: Long?, gastado: Long, alGuardar: (Long?) -> Unit) {
    var importe by rememberSaveable { mutableStateOf(topeEscrito(tope)) }; var probado by rememberSaveable { mutableStateOf(false) }
    // al quitarlo, el botón se queda mientras baja la hoja
    val habia by rememberSaveable { mutableStateOf(tope != null) }
    val centimos = leerImporte(importe); val mal = probado && centimos == null
    Column(Modifier.fillMaxWidth().padding(top = 8.dp).hito("tope"), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        ImporteGrande(importe, "Tope al mes en euros", mal, { importe = it }) { Signo("€") }
        Suave("al mes", tamano = 16.sp)
        if (mal) Fallo("Escribe un importe, por ejemplo 50")
    }
    Suave(notaDelTope(gastado), tamano = 14.sp)
    Principal("Guardar tope") { probado = true; if (centimos != null) alGuardar(centimos) }
    if (habia) Box(Modifier.fillMaxWidth().tocable { alGuardar(null) }.heightIn(min = 48.dp), Alignment.Center) { Texto("Quitar tope", color = LocalPaleta.current.mal) }
}
