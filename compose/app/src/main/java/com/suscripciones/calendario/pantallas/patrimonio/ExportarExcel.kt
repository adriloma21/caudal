package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.Excel
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.cobros.abre
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.hayQueExportar
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Suave

/** En Ajustes. El archivo sale sin cifrar: antes de crearlo se avisa y se pide la huella o el PIN, como en el resto de Patrimonio. */
@Composable
fun ExportarPatrimonio(m: Modelo, patrimonio: Patrimonio, movil: Movil) {
    if (!hayQueExportar(patrimonio)) return Suave("Cuando apuntes alguna inversión podrás llevártela a un archivo de Excel.", tamano = 14.sp)
    var avisando by remember { mutableStateOf(false) }; var fallo by remember { mutableStateOf<String?>(null) }
    /** Ya confirmado: true para compartirlo y false para guardarlo. */
    var confirmado by remember { mutableStateOf<Boolean?>(null) }
    val libre = m.excel != Excel.HACIENDO
    // desde aquí y no desde la respuesta de la huella: si Android rehace la pantalla mientras tanto, no pasa nada
    LaunchedEffect(confirmado) {
        val compartir = confirmado ?: return@LaunchedEffect
        confirmado = null; avisando = false; m.elegirExcel(true)
        if (compartir) movil.compartirExcel() else movil.guardarExcel()
    }
    fun confirmar(compartir: Boolean) {
        fallo = null
        movil.pedirLlave("Exportar tu patrimonio") { if (abre(it)) confirmado = compartir else fallo = "No se ha creado el archivo, porque no se ha confirmado." }
    }
    Suave("Un archivo con tus compras, ventas y dividendos.", tamano = 14.sp)
    if (m.excelDePatrimonio && m.excel == Excel.FALLO) Fallo("No se ha podido crear el archivo. Prueba en otra carpeta.")
    if (m.excelDePatrimonio && m.excel == Excel.GUARDADO) Suave("Archivo guardado.", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 14.sp)
    Fallo(fallo)
    if (!avisando) Boton("Exportar patrimonio", puede = libre) { fallo = null; m.olvidarExcel(); avisando = true }
    else {
        Suave("Ojo: el archivo no va cifrado. Quien lo tenga podrá ver tus inversiones sin tu huella ni tu PIN. Guárdalo solo en un sitio de confianza.", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Boton("Guardar archivo", puede = libre) { confirmar(false) }; Boton("Compartir", puede = libre) { confirmar(true) }
        }
        Boton("Cancelar") { fallo = null; avisando = false }
    }
}
