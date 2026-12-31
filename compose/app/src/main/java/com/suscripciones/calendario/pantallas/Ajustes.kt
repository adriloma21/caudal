package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Abierta.DeAjustes
import com.suscripciones.calendario.Excel
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.pantallas.patrimonio.ExportarPatrimonio
import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.sistema
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CampoHora
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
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

/** Una línea de la lista: qué es, cómo está y, al tocarla, su hoja. `mal`: hay algo que arreglar. */
@Composable
private fun Linea(titulo: String, modifier: Modifier = Modifier, estado: String = "", mal: Boolean = false, alTocar: () -> Unit) {
    val color = LocalPaleta.current
    // con la letra del móvil muy grande no caben uno al lado del otro
    val debajo = LocalDensity.current.fontScale > 1.3f
    val como = @Composable { m: Modifier -> if (estado.isNotEmpty()) Texto(estado, m, 15.sp, if (mal) color.mal else color.textoSuave, peso = if (mal) 600 else 400, cifras = true) }
    Row(modifier.fillMaxWidth().tocable(alTocar = alTocar).heightIn(min = 52.dp).padding(vertical = 6.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Texto(titulo, peso = 500, alto = 1.3f); if (debajo) como(Modifier) }
        if (!debajo) como(Modifier)
        Icono("seguir", color.textoSuave, lado = 18.dp)
    }
}

@Composable
private fun Apartado(titulo: String?, contenido: @Composable () -> Unit) = Column { if (titulo != null) Titulo(titulo, Modifier.padding(bottom = 4.dp)); contenido() }

@Composable
fun Ajustes(m: Modelo) {
    val datos = m.datos
    Texto("Ajustes", Modifier.semantics { heading() }, 30.sp, peso = 700, familia = Ancha, alto = 1.2f, juntar = -.02f)
    // en el ejemplo no hay nada que ajustar: avisos, bloqueo y copias son de lo tuyo
    if (m.ejemplo) {
        Suave("Estás en el ejemplo. Nada de lo que hagas aquí se guarda ni toca lo tuyo. Los ajustes de verdad están fuera.", tamano = 16.sp)
        Principal("Salir del ejemplo", Modifier.fillMaxWidth()) { m.salirDelEjemplo() }
        return
    }
    Apartado(null) {
        Linea("Tema", Modifier.hito("aspecto"), TEMAS.first { it.first == datos.tema }.second) { m.abrir(DeAjustes.TEMA) }
        Linea("Avisos", Modifier.hito("avisos"), when (m.permiso) { Permiso.SI -> "A las ${datos.hora}"; Permiso.NO -> "Bloqueados"; Permiso.PREGUNTAR -> "Sin activar" }, m.permiso == Permiso.NO) { m.abrir(DeAjustes.AVISOS) }
        Linea("Bloqueo", Modifier.hito("bloqueo"), if (datos.bloqueo) "Puesto" else "Sin poner") { m.abrir(DeAjustes.BLOQUEO) }
    }
    Apartado("Tus datos") {
        Column(Modifier.hito("copia")) {
            val drive = estadoDeDrive(m.nube, m.hoy)
            Linea(DeAjustes.DRIVE.titulo, estado = drive.texto, mal = drive.mal) { m.abrir(DeAjustes.DRIVE) }
            Linea(DeAjustes.ARCHIVO.titulo) { m.abrir(DeAjustes.ARCHIVO) }
        }
        Linea(DeAjustes.EXCEL.titulo, Modifier.hito("excel")) { m.abrir(DeAjustes.EXCEL) }
    }
    Apartado("Ayuda") {
        Linea("Tour por la app") { m.empezarTour() }
        Linea("Ver un ejemplo") { m.verEjemplo() }
        Linea("Novedades", estado = m.version) { m.abrir(Abierta.Notas) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Suave("Caudal es software libre, con licencia GPL-3.0. Calendario adaptado de Curve UI (licencia MIT). Los nombres y logotipos pertenecen a sus dueños y solo se usan para identificar cada servicio. Caudal no tiene relación con ellos ni cuenta con su patrocinio.")
        if (m.prueba) Suave("Versión de prueba, con datos inventados que puedes tocar sin miedo: no son los de tu app.")
    }
}

/** Lo que hay dentro de cada línea. */
@Composable
fun ApartadoDeAjustes(que: DeAjustes, m: Modelo, movil: Movil) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
    when (que) {
        DeAjustes.TEMA -> { Opciones(TEMAS, m.datos.tema) { t -> m.cambiar { it.copy(tema = t) } }; Suave("Automático usa el mismo que tu ${APARATO}.", tamano = 14.sp) }
        DeAjustes.AVISOS -> Avisos(m, movil)
        DeAjustes.BLOQUEO -> Bloqueo(m, movil)
        DeAjustes.DRIVE -> CopiaEnDrive(m, movil)
        DeAjustes.ARCHIVO -> CopiaEnArchivo(m, movil)
        DeAjustes.EXCEL -> {
            Suave("El Excel es para mirar y hacer cuentas, no para recuperar tus datos: para eso está la copia.", tamano = 14.sp)
            Texto("Suscripciones", Modifier.padding(top = 12.dp).semantics { heading() }, peso = 700)
            Exportar(m, movil)
            m.patrimonio?.let {
                Texto("Patrimonio", Modifier.padding(top = 12.dp).semantics { heading() }, peso = 700)
                ExportarPatrimonio(m, it.patrimonio, movil)
            }
        }
    }
}

@Composable
private fun Avisos(m: Modelo, movil: Movil) {
    val sistema = sistema(); val datos = m.datos; val alCambiar = m::cambiar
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
    Texto("Saldos del banco", Modifier.padding(top = 12.dp).semantics { heading() }, peso = 700)
    Opciones(listOf(true to "Recordar cada mes", false to "No recordar"), datos.avisarSaldos) { si -> alCambiar { it.copy(avisarSaldos = si) } }
    if (datos.avisarSaldos) Suave(AVISO_DE_SALDOS, tamano = 14.sp)
    Texto("Repaso de suscripciones", Modifier.padding(top = 12.dp).semantics { heading() }, peso = 700)
    Opciones(listOf(3 to "Cada 3 meses", 6 to "Cada 6 meses", 0 to "No preguntar"), datos.repasoCada) { n -> alCambiar { it.copy(repasoCada = n) } }
    if (datos.repasoCada > 0) Suave(AVISO_DE_REPASO, tamano = 14.sp)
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
    val hay = m.datos.subs.isNotEmpty(); val libre = m.excel != Excel.HACIENDO
    Suave(if (hay) "Un archivo con tus suscripciones y todos los pagos hasta hoy. Incluye tus cuentas y notas: tenlo en cuenta si lo compartes." else "Cuando tengas alguna suscripción podrás llevártela a un archivo de Excel.", tamano = 14.sp)
    if (!m.excelDePatrimonio && m.excel == Excel.FALLO) Fallo("No se ha podido crear el archivo. Prueba en otra carpeta.")
    if (!m.excelDePatrimonio && m.excel == Excel.GUARDADO) Suave("Archivo guardado.", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 14.sp)
    if (hay) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Boton("Guardar archivo", puede = libre) { m.elegirExcel(false); movil.guardarExcel() }; Boton("Compartir", puede = libre) { m.elegirExcel(false); movil.compartirExcel() }
    }
}
