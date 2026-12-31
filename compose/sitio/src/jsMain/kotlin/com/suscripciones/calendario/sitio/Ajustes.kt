package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.comun.LICENCIAS
import com.suscripciones.calendario.comun.ListaDeAjustes
import com.suscripciones.calendario.ui.Pista
import androidx.compose.runtime.Composable
import com.suscripciones.calendario.Instalar
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.abre
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Text

@Composable
fun Ajustes(m: Modelo) {
    Div({ classes("ajustes") }) {
        H1 { Text("Ajustes") }
        // en el ejemplo no hay nada que ajustar: avisos, bloqueo y copias son de lo tuyo
        if (m.ejemplo) {
            Div({ classes("del-ejemplo") }) {
                Div { Text("Estás en el ejemplo. Nada de lo que hagas aquí se guarda ni toca lo tuyo. Los ajustes de verdad están fuera.") }
                Boton("boton negro", alTocar = m::salirDelEjemplo) { Text("Salir del ejemplo") }
            }
            return@Div
        }
        ListaDeAjustes(m)
        if (!Instalar.puesta) Section({ classes("solo-web") }) {
            Div({ classes("suave", "menor") }) { Text("Solo en la web") }
            H2 { Text("Tenerla como una app") }
            ComoApp()
        }
        Pista(LICENCIAS)
        if (m.prueba) Pista("Versión de prueba, con datos inventados que puedes tocar sin miedo: no son los tuyos.")
    }
}

@Composable
private fun ComoApp() {
    if (Instalar.apple) {
        Pista("En Safari, pulsa Compartir y después «Añadir a pantalla de inicio». Se abre como una app, también sin internet, y Safari no borra sus datos aunque pases días sin usarla.")
        Pista("La app instalada empieza vacía, porque guarda sus datos aparte de Safari. Instálala antes de apuntar nada.")
    } else if (Instalar.conBoton) {
        Pista("Se abre en su propia ventana, como una app, y también sin internet.")
        Div { Boton(alTocar = Instalar::pedir) { Text("Instalar Caudal") } }
    } else Pista("Si tu navegador lo permite, verás «Instalar» en la barra de direcciones o en su menú. En Safari para Mac está en el menú Archivo, «Añadir al Dock».")
}

