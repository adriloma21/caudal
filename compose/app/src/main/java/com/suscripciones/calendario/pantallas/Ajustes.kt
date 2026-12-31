package com.suscripciones.calendario.pantallas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Abierta.DeAjustes
import com.suscripciones.calendario.Excel
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.datos.Tema
import com.suscripciones.calendario.fuera.Permiso
import com.suscripciones.calendario.comun.Avisos
import com.suscripciones.calendario.comun.Bloqueo
import com.suscripciones.calendario.comun.CopiaEnArchivo
import com.suscripciones.calendario.comun.CopiaEnDrive
import com.suscripciones.calendario.comun.ElegirTema
import com.suscripciones.calendario.comun.ExportarPatrimonio
import com.suscripciones.calendario.comun.ExportarSuscripciones
import com.suscripciones.calendario.comun.LICENCIAS
import com.suscripciones.calendario.comun.TEMAS
import com.suscripciones.calendario.comun.estadoDeDrive
import com.suscripciones.calendario.ui.hito
import com.suscripciones.calendario.ui.tocable
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.Pista
import com.suscripciones.calendario.ui.Subtitulo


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
        Linea("Tema", Modifier.hito("aspecto"), TEMAS.first { it.first == datos.ajustes.tema }.second) { m.abrir(DeAjustes.TEMA) }
        Linea("Avisos", Modifier.hito("avisos"), when (m.permiso) { Permiso.SI -> "A las ${datos.ajustes.hora}"; Permiso.NO -> "Bloqueados"; Permiso.PREGUNTAR -> "Sin activar" }, m.permiso == Permiso.NO) { m.abrir(DeAjustes.AVISOS) }
        Linea("Bloqueo", Modifier.hito("bloqueo"), if (datos.ajustes.bloqueo) "Puesto" else "Sin poner") { m.abrir(DeAjustes.BLOQUEO) }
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
        Suave(LICENCIAS)
        if (m.prueba) Suave("Versión de prueba, con datos inventados que puedes tocar sin miedo: no son los de tu app.")
    }
}

/** Lo que hay dentro de cada línea. */
@Composable
fun ApartadoDeAjustes(que: DeAjustes, m: Modelo, movil: Movil) = Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp)) {
    when (que) {
        DeAjustes.TEMA -> { ElegirTema(m); Pista("Automático usa el mismo que tu $APARATO.") }
        DeAjustes.AVISOS -> Avisos(m, movil)
        DeAjustes.BLOQUEO -> Bloqueo(m, movil)
        DeAjustes.DRIVE -> CopiaEnDrive(m, movil)
        DeAjustes.ARCHIVO -> CopiaEnArchivo(m, movil)
        DeAjustes.EXCEL -> {
            Suave("El Excel es para mirar y hacer cuentas, no para recuperar tus datos: para eso está la copia.", tamano = 14.sp)
            Subtitulo("Suscripciones")
            ExportarSuscripciones(m, movil)
            m.patrimonio?.let { Subtitulo("Patrimonio"); ExportarPatrimonio(m, it.patrimonio, movil) }
        }
    }
}

