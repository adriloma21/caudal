package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.comun.LICENCIAS
import com.suscripciones.calendario.comun.ListaDeAjustes
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto

@Composable
fun Ajustes(m: Modelo) {
    Texto("Ajustes", Modifier.semantics { heading() }, 30.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
    // en el ejemplo no hay nada que ajustar: avisos, bloqueo y copias son de lo tuyo
    if (m.ejemplo) {
        Suave("Estás en el ejemplo. Nada de lo que hagas aquí se guarda ni toca lo tuyo. Los ajustes de verdad están fuera.", tamano = 16.sp)
        Principal("Salir del ejemplo") { m.salirDelEjemplo() }
        return
    }
    ListaDeAjustes(m)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Suave(LICENCIAS)
        if (m.prueba) Suave("Versión de prueba, con datos inventados que puedes tocar sin miedo: no son los de tu app.")
    }
}
