package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.ESQUINA_ICONO
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.Icono
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.tocable
import kotlin.math.min

/** El corrector cambiaría las siglas y el ISIN. */
private val SIN_CORREGIR = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false)

/** El primer paso: encontrar el producto o crear uno propio. */
@Composable
internal fun Buscar(m: Mesa) {
    var texto by rememberSaveable { mutableStateOf("") }; val color = LocalPaleta.current; val nombre = texto.trim(); val hallazgos = m.hallazgos.takeIf { nombre.isNotEmpty() }
    // ocupa siempre lo mismo: la hoja no sube y baja según lo que se encuentre
    Column(Modifier.fillMaxHeight()) {
        Row(Modifier.fillMaxWidth().clip(CONTROL).background(color.superficie).heightIn(min = 54.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Icono("buscar", color.textoSuave, lado = 19.dp); Escribir(texto, "Nombre, sigla o ISIN", Modifier.weight(1f).padding(vertical = 12.dp), "Nombre, sigla o ISIN", teclado = SIN_CORREGIR, maximo = 80) { texto = it; m.buscar(it) }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(top = 8.dp, bottom = 24.dp)) {
            if (nombre.isNotEmpty()) item(contentType = "estado") {
                val estado = when { m.buscando -> "Buscando…"; m.sinBusqueda -> "No se ha podido buscar. Revisa la conexión."; hallazgos != null && hallazgos.isEmpty() -> "No se ha encontrado nada. Prueba con la sigla o el ISIN."; else -> null }
                Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) { if (estado != null) Suave(estado, Modifier.padding(vertical = 12.dp), 15.sp); if (m.sinBusqueda && !m.buscando) Boton("Reintentar") { m.buscar(texto) } }
            }
            items(hallazgos.orEmpty(), contentType = { "hallazgo" }) { h ->
                // si ya se tiene, otra compra va a la misma
                val suya = remember(m.patrimonio, h) { m.patrimonio.activos.find { it.clave == h.clave } }
                Row(Modifier.fillMaxWidth().tocable { m.elegir(h) }.heightIn(min = 68.dp).padding(vertical = 8.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Insignia(logoDe(h), selloDe(h.sigla, h.nombre), colorDe(h))
                    Column(Modifier.weight(1f)) { Texto(h.nombre, peso = 600, lineas = 4, alto = 1.3f); Suave(listOfNotNull(h.clase.nombre, h.sigla, h.mercado).joinToString(" · "), tamano = 14.sp); if (suya != null) Suave(if (m.traspasando && suya.clase == Clase.FONDO) "Ya lo tienes: apunta aquí el traspaso" else "Ya la tienes: apunta otra compra", tamano = 14.sp) }
                    Icono("seguir", color.textoSuave)
                }
            }
            if (nombre.isEmpty() && !m.traspasando) item(contentType = "banco") { Ir("banco", "Dinero en un banco", "Su saldo lo escribes tú") { m.abrir(HojaPatrimonio.Bancos) } }
            // la última: con un ISIN escrito, arriba parecería el resultado
            item(contentType = "propia") {
                Row(Modifier.fillMaxWidth().tocable { m.elegirPropio(nombre) }.heightIn(min = 68.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).clip(ESQUINA_ICONO).background(color.texto), Alignment.Center) { Icono("mas", color.fondo) }
                    Column(Modifier.weight(1f)) { Texto(if (nombre.isEmpty()) "Crear una propia" else "Crear «$nombre»", peso = 600, lineas = 2, alto = 1.3f); Suave("Su precio lo pones tú", tamano = 14.sp) }
                    Icono("seguir", color.textoSuave)
                }
            }
            item(contentType = "nota") { Suave("Al buscar se envía ese texto a Yahoo Finance y CoinGecko, nunca lo que tienes.", Modifier.padding(top = 16.dp)) }
        }
    }
}
