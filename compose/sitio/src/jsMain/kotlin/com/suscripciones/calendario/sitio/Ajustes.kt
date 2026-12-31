package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.comun.Avisos
import com.suscripciones.calendario.comun.Bloqueo
import com.suscripciones.calendario.comun.CopiaEnArchivo
import com.suscripciones.calendario.comun.CopiaEnDrive
import com.suscripciones.calendario.comun.ElegirTema
import com.suscripciones.calendario.comun.ExportarPatrimonio
import com.suscripciones.calendario.comun.ExportarSuscripciones
import com.suscripciones.calendario.comun.LICENCIAS
import com.suscripciones.calendario.ui.Pista
import androidx.compose.runtime.Composable
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Excel
import com.suscripciones.calendario.Instalar
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.abre
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.datos.Nota
import com.suscripciones.calendario.datos.Tema
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Hr
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

@Composable
private fun Seccion(titulo: String, clase: String = "", contenido: @Composable () -> Unit) = Section({ classes("apartado"); if (clase.isNotEmpty()) classes(clase) }) { H2 { Text(titulo) }; contenido() }

@Composable
fun Ajustes(m: Modelo, movil: Movil) {
    val datos = m.datos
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
        Div({ classes("apartados") }) {
            Seccion("Tema", "de-aspecto") { ElegirTema(m) }
            Seccion("Avisos", "de-avisos") { Avisos(m, movil) }
            Seccion("Bloqueo", "de-bloqueo") { Bloqueo(m, movil) }
            Seccion("Copia de seguridad", "de-copia") {
                H3 { Text("En Google Drive") }
                CopiaEnDrive(m, movil)
                Hr()
                H3 { Text("En un archivo") }
                CopiaEnArchivo(m, movil)
            }
            Seccion("Exportar a Excel", "de-excel") {
                Pista("El Excel es para mirar y hacer cuentas, no para recuperar tus datos: para eso está la copia de seguridad.")
                ExportarSuscripciones(m, movil)
            }
            m.patrimonio?.let { p -> Seccion("Exportar el patrimonio a Excel") { ExportarPatrimonio(m, p.patrimonio, movil) } }
            Seccion("Ejemplo") { Pista("La app llena de datos inventados, para ver todo lo que hace. Lo tuyo no se toca."); Div { Boton(alTocar = m::verEjemplo) { Text("Ver un ejemplo") } } }
            Seccion("Tour por la app") { Pista("Un paseo por toda la app, por apartados, con datos inventados."); Div { Boton(alTocar = m::empezarTour) { Text("Repetir el tour") } } }
            Seccion("Notas de versión") { Pista("Tienes la versión ${m.version}."); Div { Boton(alTocar = { m.abrir(Abierta.Notas) }) { Text("Ver qué ha cambiado") } } }
        }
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

/** Lo que ha cambiado en cada versión. */
@Composable
fun Notas(notas: List<Nota>, instalada: String) {
    for (n in notas) Div({ classes("nota-version") }) {
        Div({ classes("fila") }) {
            H2 { Text(n.version) }
            if (n.version == instalada) Span({ classes("marca-tuya") }) { Text("Tu versión") }
        }
        Div({ classes("suave", "menor") }) { Text(listOfNotNull(n.titulo, n.dia?.let(::fechaCompleta)).joinToString(" · ")) }
        for ((clase, lineas) in n.cambios) Div({ classes("cambios") }) {
            Div({ classes("fila", "suave", "fuerte", "menor") }) { Icono(clase.icono, 16); Span { Text(clase.nombre) } }
            for (l in lineas) Div({ classes("cambio") }) { Text(l) }
        }
    }
}
