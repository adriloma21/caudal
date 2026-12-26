package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Excel
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.pantallas.patrimonio.ExportarPatrimonio
import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.ui.sistema
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CampoHora
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Opciones
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.AVISOS_AJUSTES
import com.suscripciones.calendario.ui.AVISOS_BLOQUEADOS
import com.suscripciones.calendario.ui.AVISOS_CUANDO
import com.suscripciones.calendario.ui.AVISO_DE_REPASO
import com.suscripciones.calendario.ui.AVISO_DE_SALDOS
import com.suscripciones.calendario.ui.LO_DE_FUERA

private val TEMAS = listOf(Tema.SISTEMA to "Automático", Tema.CLARO to "Claro", Tema.OSCURO to "Oscuro")

@Composable
private fun Seccion(titulo: String, modifier: Modifier = Modifier, contenido: @Composable () -> Unit) = Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) { Titulo(titulo); contenido() }

@Composable
fun Ajustes(m: Modelo, movil: Movil) {
    val sistema = sistema(); val datos = m.datos; val alCambiar = m::cambiar
    Texto("Ajustes", Modifier.semantics { heading() }, 30.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
    // en el ejemplo no hay nada que ajustar: avisos, bloqueo y copias son de lo tuyo
    if (m.ejemplo) {
        Suave("Estás en el ejemplo. Nada de lo que hagas aquí se guarda ni toca lo tuyo. Los ajustes de verdad están fuera.", tamano = 16.sp)
        Principal("Salir del ejemplo", Modifier.fillMaxWidth()) { m.salirDelEjemplo() }
        return
    }
    Seccion("Aspecto", Modifier.hito("aspecto")) { Opciones(TEMAS, datos.tema) { t -> alCambiar { it.copy(tema = t) } } }
    Seccion("Avisos", Modifier.hito("avisos")) {
        when (m.permiso) {
            Permiso.SI -> {
                CampoHora("Hora", datos.hora) { h -> alCambiar { it.copy(hora = h) } }
                Suave("${AVISOS_CUANDO} Los días de antelación se eligen en cada suscripción.", tamano = 14.sp)
            }
            Permiso.NO -> {
                Suave(AVISOS_BLOQUEADOS, tamano = 14.sp)
                Boton(AVISOS_AJUSTES, alTocar = sistema::ajustesDeAvisos)
            }
            Permiso.PREGUNTAR -> { Suave("Recibe un aviso antes de cada cobro.", tamano = 14.sp); Boton("Activar avisos", alTocar = movil::pedirPermiso) }
        }
        Texto("Saldos del banco", Modifier.padding(top = 8.dp), 15.sp, peso = 600)
        Opciones(listOf(true to "Recordar cada mes", false to "No recordar"), datos.avisarSaldos) { si -> alCambiar { it.copy(avisarSaldos = si) } }
        if (datos.avisarSaldos) Suave(AVISO_DE_SALDOS, tamano = 14.sp)
        Texto("Repaso de suscripciones", Modifier.padding(top = 8.dp), 15.sp, peso = 600)
        Opciones(listOf(3 to "Cada 3 meses", 6 to "Cada 6 meses", 0 to "No preguntar"), datos.repasoCada) { n -> alCambiar { it.copy(repasoCada = n) } }
        if (datos.repasoCada > 0) Suave(AVISO_DE_REPASO, tamano = 14.sp)
    }
    Seccion("Bloqueo", Modifier.hito("bloqueo")) { Bloqueo(m, movil) }
    Seccion("Copia de seguridad", Modifier.hito("copia")) { Copia(m, movil) }
    Seccion("Exportar a Excel", Modifier.hito("excel")) { Exportar(m, movil) }
    val patrimonio = m.patrimonio
    patrimonio?.let { Seccion("Exportar el patrimonio a Excel") { ExportarPatrimonio(m, it.patrimonio, movil) } }
    Seccion("Ejemplo") { Suave("La app llena de datos inventados, para ver todo lo que hace. Lo tuyo no se toca.", tamano = 14.sp); Boton("Ver un ejemplo") { m.verEjemplo() } }
    Seccion("Tour por la app") { Suave("Un paseo por toda la app, por apartados, con datos inventados.", tamano = 14.sp); Boton("Repetir el tour") { m.empezarTour() } }
    Seccion("Notas de versión") { Suave("Tienes la versión ${m.version}.", tamano = 14.sp); Boton("Ver qué ha cambiado") { m.abrir(Abierta.Notas) } }
    Suave("Calendario adaptado de Curve UI (licencia MIT). Los logos pertenecen a sus marcas.", tamano = 14.sp)
    if (m.prueba) Suave("Versión de prueba, con datos inventados que puedes tocar sin miedo: no son los de tu app.", tamano = 14.sp)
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
                Respuesta.SIN_LLAVE -> fallo = "Tu ${APARATO} no tiene huella, PIN ni patrón. Ponlo primero en los ajustes del ${APARATO}."
            }
        }
    }
    Fallo(fallo)
    Suave(if (puesto) "Se pide al abrir la app y al volver tras más de un minuto. Patrimonio lo pide siempre. ${LO_DE_FUERA} se siguen viendo fuera de la app." else "Usa el mismo bloqueo que tu ${APARATO} para que nadie más abra la app. Patrimonio lo pide siempre.", tamano = 14.sp)
}

@Composable
private fun Exportar(m: Modelo, movil: Movil) {
    DisposableEffect(m) { onDispose { m.olvidarExcel() } }
    Suave("El Excel es para mirar y hacer cuentas, no para recuperar tus datos: para eso está la copia de seguridad.", tamano = 14.sp)
    val hay = m.datos.subs.isNotEmpty(); val libre = m.excel != Excel.HACIENDO
    Suave(if (hay) "Un archivo con tus suscripciones y todos los pagos hasta hoy. Incluye tus cuentas y notas: tenlo en cuenta si lo compartes." else "Cuando tengas alguna suscripción podrás llevártela a un archivo de Excel.", tamano = 14.sp)
    if (!m.excelDePatrimonio && m.excel == Excel.FALLO) Fallo("No se ha podido crear el archivo. Prueba en otra carpeta.")
    if (!m.excelDePatrimonio && m.excel == Excel.GUARDADO) Suave("Archivo guardado.", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 14.sp)
    if (hay) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Boton("Guardar archivo", puede = libre) { m.elegirExcel(false); movil.guardarExcel() }; Boton("Compartir", puede = libre) { m.elegirExcel(false); movil.compartirExcel() }
    }
}
