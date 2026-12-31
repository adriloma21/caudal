package com.suscripciones.calendario.sitio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Excel
import com.suscripciones.calendario.Instalar
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.cobros.TIPO_EXCEL
import com.suscripciones.calendario.cobros.abre
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.datos.Nota
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.hayQueExportar
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.AVISO_DE_REPASO
import com.suscripciones.calendario.ui.AVISO_DE_SALDOS
import com.suscripciones.calendario.ui.AVISOS_BLOQUEADOS
import com.suscripciones.calendario.ui.AVISOS_CUANDO
import com.suscripciones.calendario.ui.LO_DE_FUERA
import com.suscripciones.calendario.web.puedeCompartir
import kotlinx.browser.window
import java.time.LocalTime
import org.jetbrains.compose.web.attributes.ButtonType
import org.jetbrains.compose.web.attributes.InputType
import org.jetbrains.compose.web.attributes.type
import org.jetbrains.compose.web.dom.Button
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.H3
import org.jetbrains.compose.web.dom.Input
import org.jetbrains.compose.web.dom.Label
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

/** Donde el navegador no puede avisar, solo está el recordatorio de dentro. */
private const val SALDOS_SIN_AVISOS = "Cuando algún saldo lleve un mes sin tocar, sale un recordatorio arriba de Patrimonio."
private const val REPASO_SIN_AVISOS = "Cuando toque, sale un recordatorio arriba de Cuotas para preguntarte si las sigues usando."

private val TEMAS = listOf(Tema.SISTEMA to "Automático", Tema.CLARO to "Claro", Tema.OSCURO to "Oscuro")

/** El navegador no tiene avisos, o es de móvil o tableta, donde una página no puede sacarlos como los saca Caudal. */
internal fun sinAvisos(): Boolean = js("!('Notification' in window)") as Boolean || Instalar.apple || "Android" in window.navigator.userAgent

/** El botón de compartir solo sale donde el navegador sabe compartir un Excel; en los demás repetiría el de guardar. */
private fun sabeCompartir() = puedeCompartir("caudal.xlsx", TIPO_EXCEL)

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
            Seccion("Tema", "de-aspecto") { Opciones(TEMAS, datos.tema) { t -> m.cambiar { it.copy(tema = t) } } }
            Seccion("Avisos", "de-avisos") {
                if (sinAvisos()) Pista("Este navegador no puede avisarte antes de cada cobro.")
                else when (m.permiso) {
                    Permiso.SI -> {
                        Label(attrs = { classes("campo") }) {
                            Span { Text("Hora") }
                            Input(InputType.Time) {
                                value(datos.hora.toString().take(5))
                                onInput { e -> runCatching { LocalTime.parse(e.value) }.getOrNull()?.let { h -> m.cambiar { it.copy(hora = h) } } }
                            }
                        }
                        Pista("$AVISOS_CUANDO Los días de antelación se eligen en cada suscripción.")
                    }
                    Permiso.NO -> Pista(AVISOS_BLOQUEADOS)
                    Permiso.PREGUNTAR -> { Pista("Recibe un aviso antes de cada cobro. $AVISOS_CUANDO"); Div { Boton(alTocar = movil::pedirPermiso) { Text("Activar avisos") } } }
                }
                H3 { Text("Saldos del banco") }
                Opciones(listOf(true to "Recordar cada mes", false to "No recordar"), datos.avisarSaldos) { si -> m.cambiar { it.copy(avisarSaldos = si) } }
                if (datos.avisarSaldos) Pista(if (sinAvisos()) SALDOS_SIN_AVISOS else AVISO_DE_SALDOS)
                H3 { Text("Repaso de suscripciones") }
                Opciones(listOf(3 to "Cada 3 meses", 6 to "Cada 6 meses", 0 to "No preguntar"), datos.repasoCada) { n -> m.cambiar { it.copy(repasoCada = n) } }
                if (datos.repasoCada > 0) Pista(if (sinAvisos()) REPASO_SIN_AVISOS else AVISO_DE_REPASO)
            }
            Seccion("Bloqueo", "de-bloqueo") { Bloqueo(m, movil) }
            Seccion("Copia de seguridad", "de-copia") { Copia(m, movil) }
            val patrimonio = m.patrimonio
            Seccion("Exportar a Excel", "de-excel") { ExportarSuscripciones(m, movil) }
            patrimonio?.let { p -> Seccion("Exportar el patrimonio a Excel") { ExportarPatrimonio(m, p.patrimonio, movil) } }
            Seccion("Ejemplo") { Pista("La app llena de datos inventados, para ver todo lo que hace. Lo tuyo no se toca."); Div { Boton(alTocar = m::verEjemplo) { Text("Ver un ejemplo") } } }
            Seccion("Tour por la app") { Pista("Un paseo por toda la app, por apartados, con datos inventados."); Div { Boton(alTocar = m::empezarTour) { Text("Repetir el tour") } } }
            Seccion("Notas de versión") { Pista("Tienes la versión ${m.version}."); Div { Boton(alTocar = { m.abrir(Abierta.Notas) }) { Text("Ver qué ha cambiado") } } }
        }
        if (!Instalar.puesta) Section({ classes("solo-web") }) {
            Div({ classes("suave", "menor") }) { Text("Solo en la web") }
            H2 { Text("Tenerla como una app") }
            ComoApp()
        }
        Pista("Caudal es software libre, con licencia GPL-3.0. Calendario adaptado de Curve UI (licencia MIT). Los nombres y logotipos pertenecen a sus dueños y solo se usan para identificar cada servicio. Caudal no tiene relación con ellos ni cuenta con su patrocinio.")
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

@Composable
private fun Bloqueo(m: Modelo, movil: Movil) {
    var fallo by remember { mutableStateOf<String?>(null) }; val puesto = m.datos.bloqueo
    Opciones(listOf(false to "Sin bloqueo", true to "Huella, cara o PIN"), puesto) { si ->
        fallo = null
        // se comprueba antes de activarlo, para no cerrar con una llave que no funciona
        if (!si) m.bloquear(false)
        else if (!puesto) movil.pedirLlave("Activar el bloqueo") {
            when (it) {
                Respuesta.SI -> m.bloquear(true)
                Respuesta.NO -> fallo = "No se ha activado, porque no se ha confirmado."
                Respuesta.SIN_LLAVE -> fallo = "Este $APARATO o su navegador no tienen huella, cara ni PIN que pedir."
            }
        }
    }
    Mal(fallo)
    Pista(if (puesto) "Se pide al abrir Caudal y al volver tras más de un minuto. Patrimonio lo pide siempre. $LO_DE_FUERA se siguen viendo fuera." else "Usa el desbloqueo de tu $APARATO para que nadie más abra Caudal. Patrimonio lo pide siempre.")
}

@Composable
private fun ExportarSuscripciones(m: Modelo, movil: Movil) {
    DisposableEffect(m) { onDispose { m.olvidarExcel() } }
    Pista("El Excel es para mirar y hacer cuentas, no para recuperar tus datos: para eso está la copia de seguridad.")
    val hay = m.datos.subs.isNotEmpty(); val libre = m.excel != Excel.HACIENDO
    Pista(if (hay) "Un archivo con tus suscripciones y todos los pagos hasta hoy. Incluye tus cuentas y notas: tenlo en cuenta si lo compartes." else "Cuando tengas alguna suscripción podrás llevártela a un archivo de Excel.")
    if (!m.excelDePatrimonio && m.excel == Excel.FALLO) Mal("No se ha podido crear el archivo.")
    if (!m.excelDePatrimonio && m.excel == Excel.GUARDADO) Div({ classes("suave", "menor"); attr("aria-live", "polite") }) { Text("Archivo guardado.") }
    if (hay) Div({ classes("fila", "botones") }) {
        Boton(alTocar = { if (libre) { m.elegirExcel(false); movil.guardarExcel() } }) { Text("Guardar archivo") }
        if (sabeCompartir()) Boton(alTocar = { if (libre) { m.elegirExcel(false); movil.compartirExcel() } }) { Text("Compartir") }
    }
}

/** El archivo sale sin cifrar: antes se avisa y se pide la llave. */
@Composable
fun ExportarPatrimonio(m: Modelo, patrimonio: Patrimonio, movil: Movil) {
    if (!hayQueExportar(patrimonio)) return Pista("Cuando apuntes alguna inversión podrás llevártela a un archivo de Excel.")
    var avisando by remember { mutableStateOf(false) }; var fallo by remember { mutableStateOf<String?>(null) }
    var confirmado by remember { mutableStateOf<Boolean?>(null) }
    val libre = m.excel != Excel.HACIENDO
    LaunchedEffect(confirmado) {
        val compartir = confirmado ?: return@LaunchedEffect
        confirmado = null; avisando = false; m.elegirExcel(true)
        if (compartir) movil.compartirExcel() else movil.guardarExcel()
    }
    fun confirmar(compartir: Boolean) {
        fallo = null
        movil.pedirLlave("Exportar tu patrimonio") { if (abre(it)) confirmado = compartir else fallo = "No se ha creado el archivo, porque no se ha confirmado." }
    }
    Pista("Un archivo con tus compras, ventas y dividendos.")
    if (m.excelDePatrimonio && m.excel == Excel.FALLO) Mal("No se ha podido crear el archivo.")
    if (m.excelDePatrimonio && m.excel == Excel.GUARDADO) Div({ classes("suave", "menor"); attr("aria-live", "polite") }) { Text("Archivo guardado.") }
    Mal(fallo)
    if (!avisando) Div { Boton(alTocar = { if (libre) { fallo = null; m.olvidarExcel(); avisando = true } }) { Text("Exportar patrimonio") } }
    else {
        Div({ classes("menor"); attr("role", "alert") }) { Text("Ojo: el archivo no va cifrado. Quien lo tenga podrá ver tus inversiones sin tu huella ni tu PIN. Guárdalo solo en un sitio de confianza.") }
        Div({ classes("fila", "botones") }) {
            Boton("boton negro", alTocar = { confirmar(false) }) { Text("Guardar archivo") }
            if (sabeCompartir()) Boton(alTocar = { confirmar(true) }) { Text("Compartir") }
            Boton(alTocar = { fallo = null; avisando = false }) { Text("Cancelar") }
        }
    }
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
