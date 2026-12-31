package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Abierta.DeAjustes
import com.suscripciones.calendario.Excel
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.Respuesta
import com.suscripciones.calendario.cobros.TIPO_EXCEL
import com.suscripciones.calendario.cobros.abre
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.hayQueExportar
import com.suscripciones.calendario.ui.*

val TEMAS = listOf(Tema.SISTEMA to "Automático", Tema.CLARO to "Claro", Tema.OSCURO to "Oscuro")
const val LICENCIAS = "Caudal es software libre, con licencia GPL-3.0. Calendario adaptado de Curve UI (licencia MIT). Los nombres y logotipos pertenecen a sus dueños y solo se usan para identificar cada servicio. Caudal no tiene relación con ellos ni cuenta con su patrocinio."

/** Las líneas de Ajustes: qué es cada cosa y cómo está. Al tocarla se abre su apartado. */
@Composable
fun ListaDeAjustes(m: Modelo) {
    val a = m.datos.ajustes
    @Composable fun linea(que: DeAjustes, clave: String? = null, estado: String = "", mal: Boolean = false) = LineaDeAjustes(que.titulo, clave, estado, mal) { m.abrir(que) }
    GrupoDeAjustes(null) {
        linea(DeAjustes.TEMA, "aspecto", TEMAS.first { it.first == a.tema }.second)
        linea(DeAjustes.AVISOS, "avisos", if (SIN_AVISOS != null) "No disponibles" else when (m.permiso) { Permiso.SI -> "A las ${a.hora}"; Permiso.NO -> "Bloqueados"; Permiso.PREGUNTAR -> "Sin activar" }, SIN_AVISOS == null && m.permiso == Permiso.NO)
        linea(DeAjustes.BLOQUEO, "bloqueo", if (a.bloqueo) "Puesto" else "Sin poner")
    }
    GrupoDeAjustes("Tus datos") {
        val drive = estadoDeDrive(m.nube, m.hoy)
        linea(DeAjustes.DRIVE, "copia", drive.texto, drive.mal)
        linea(DeAjustes.ARCHIVO)
        linea(DeAjustes.EXCEL, "excel")
    }
    GrupoDeAjustes("Ayuda") {
        LineaDeAjustes("Tour por la app", alTocar = m::empezarTour)
        LineaDeAjustes("Ver un ejemplo", alTocar = m::verEjemplo)
        LineaDeAjustes("Novedades", estado = m.version) { m.abrir(Abierta.Hoja.NOTAS) }
    }
}

/** Lo que hay dentro de cada línea. */
@Composable
fun ApartadoDeAjustes(que: DeAjustes, m: Modelo, movil: Movil) = when (que) {
    DeAjustes.TEMA -> { ElegirTema(m); Pista("Automático usa el mismo que tu $APARATO.") }
    DeAjustes.AVISOS -> Avisos(m, movil)
    DeAjustes.BLOQUEO -> Bloqueo(m, movil)
    DeAjustes.DRIVE -> CopiaEnDrive(m, movil)
    DeAjustes.ARCHIVO -> CopiaEnArchivo(m, movil)
    DeAjustes.EXCEL -> {
        Pista("El Excel es para mirar y hacer cuentas, no para recuperar tus datos: para eso está la copia.")
        Subtitulo("Suscripciones")
        ExportarSuscripciones(m, movil)
        m.patrimonio?.let { Subtitulo("Patrimonio"); ExportarPatrimonio(m, it.patrimonio, movil) }
    }
}

@Composable
private fun ElegirTema(m: Modelo) = Opciones(TEMAS, m.datos.ajustes.tema) { t -> m.ajustar { it.copy(tema = t) } }

@Composable
fun Avisos(m: Modelo, movil: Movil) {
    val a = m.datos.ajustes; val imposibles = SIN_AVISOS
    if (imposibles != null) Pista(imposibles)
    else when (m.permiso) {
        Permiso.SI -> {
            CampoHora("Hora", a.hora) { h -> m.ajustar { it.copy(hora = h) } }
            Pista("$AVISOS_CUANDO Los días de antelación se eligen en cada suscripción.")
        }
        Permiso.NO -> { Pista(AVISOS_BLOQUEADOS); DesbloquearAvisos() }
        Permiso.PREGUNTAR -> { Pista("Recibe un aviso antes de cada cobro. $AVISOS_CUANDO"); Botones { Boton("Activar avisos", alTocar = movil::pedirPermiso) } }
    }
    Subtitulo("Saldos del banco")
    Opciones(listOf(true to "Recordar cada mes", false to "No recordar"), a.avisarSaldos) { si -> m.ajustar { it.copy(avisarSaldos = si) } }
    if (a.avisarSaldos) Pista(AVISO_DE_SALDOS)
    Subtitulo("Repaso de suscripciones")
    Opciones(listOf(3 to "Cada 3 meses", 6 to "Cada 6 meses", 0 to "No preguntar"), a.repasoCada) { n -> m.ajustar { it.copy(repasoCada = n) } }
    if (a.repasoCada > 0) Pista(AVISO_DE_REPASO)
}

@Composable
fun Bloqueo(m: Modelo, movil: Movil) {
    var fallo by remember { mutableStateOf<String?>(null) }; val puesto = m.datos.ajustes.bloqueo
    Opciones(listOf(false to "Sin bloqueo", true to "Huella, cara o PIN"), puesto) { si ->
        fallo = null
        // se comprueba antes de activarlo, para no cerrar con una llave que no funciona
        if (!si) m.bloquear(false)
        else if (!puesto) movil.pedirLlave("Activar el bloqueo") {
            when (it) {
                Respuesta.SI -> m.bloquear(true)
                Respuesta.NO -> fallo = "No se ha activado, porque no se ha confirmado."
                Respuesta.SIN_LLAVE -> fallo = SIN_LLAVE
            }
        }
    }
    Fallo(fallo)
    Pista(
        if (puesto) "Se pide al abrir Caudal y al volver tras más de un minuto. Patrimonio lo pide siempre. $LO_DE_FUERA se siguen viendo fuera."
        else "Usa el desbloqueo de tu $APARATO para que nadie más abra Caudal. Patrimonio lo pide siempre.",
    )
}

/** Cómo ha ido el último Excel, donde se pidió. */
@Composable
private fun ComoFue(m: Modelo, dePatrimonio: Boolean) {
    if (m.excelDePatrimonio != dePatrimonio) return
    when (m.excel) {
        Excel.FALLO -> Fallo("No se ha podido crear el archivo. Inténtalo de nuevo o en otra carpeta.")
        Excel.GUARDADO -> Pista("Archivo guardado.", vivo = true)
        Excel.NADA, Excel.HACIENDO -> {}
    }
}

@Composable
fun ExportarSuscripciones(m: Modelo, movil: Movil) {
    DisposableEffect(m) { onDispose { m.olvidarExcel() } }
    if (m.datos.subs.isEmpty()) return Pista("Cuando tengas alguna suscripción podrás llevártela a un archivo de Excel.")
    val libre = m.excel != Excel.HACIENDO
    Pista("Un archivo con tus suscripciones y todos los pagos hasta hoy. Incluye tus cuentas y notas: tenlo en cuenta si lo compartes.")
    ComoFue(m, dePatrimonio = false)
    Botones {
        Boton("Guardar archivo", puede = libre) { m.elegirExcel(false); movil.guardarExcel() }
        if (movil.puedeCompartir(m.nombreExcel, TIPO_EXCEL)) Boton("Compartir", puede = libre) { m.elegirExcel(false); movil.compartirExcel() }
    }
}

private enum class Destino { GUARDAR, COMPARTIR }
/** El archivo sale sin cifrar: antes se avisa y se pide la llave. */
@Composable
fun ExportarPatrimonio(m: Modelo, patrimonio: Patrimonio, movil: Movil) {
    if (!hayQueExportar(patrimonio)) return Pista("Cuando apuntes alguna inversión podrás llevártela a un archivo de Excel.")
    var avisando by remember { mutableStateOf(false) }; var fallo by remember { mutableStateOf<String?>(null) }
    var confirmado by remember { mutableStateOf<Destino?>(null) }
    // desde aquí y no desde la respuesta de la huella: si Android rehace la pantalla mientras tanto, no pasa nada
    LaunchedEffect(confirmado) {
        val destino = confirmado ?: return@LaunchedEffect
        confirmado = null; avisando = false; m.elegirExcel(true)
        when (destino) { Destino.GUARDAR -> movil.guardarExcel(); Destino.COMPARTIR -> movil.compartirExcel() }
    }
    fun confirmar(destino: Destino) {
        fallo = null
        movil.pedirLlave("Exportar tu patrimonio") { if (abre(it)) confirmado = destino else fallo = "No se ha creado el archivo, porque no se ha confirmado." }
    }
    val libre = m.excel != Excel.HACIENDO
    Pista("Un archivo con tus compras, ventas y dividendos.")
    ComoFue(m, dePatrimonio = true)
    Fallo(fallo)
    if (!avisando) return Botones { Boton("Exportar patrimonio", puede = libre) { fallo = null; m.olvidarExcel(); avisando = true } }
    Pista("Ojo: el archivo no va cifrado. Quien lo tenga podrá ver tus inversiones sin tu huella ni tu PIN. Guárdalo solo en un sitio de confianza.", vivo = true)
    Botones {
        BotonFuerte("Guardar archivo", libre) { confirmar(Destino.GUARDAR) }
        if (movil.puedeCompartir(m.nombreExcel, TIPO_EXCEL)) Boton("Compartir", puede = libre) { confirmar(Destino.COMPARTIR) }
        Boton("Cancelar") { fallo = null; avisando = false }
    }
}
