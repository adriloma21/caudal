package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.patrimonio.Cuenta
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.leerSaldo
import com.suscripciones.calendario.ui.Boton
import com.suscripciones.calendario.ui.CONTROL
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Escribir
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Principal
import com.suscripciones.calendario.ui.Raya
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.estiloDe

/** Arriba de Patrimonio, cuando algún saldo lleva un mes sin ponerse al día. */
@Composable
internal fun AvisoSaldos(m: Mesa) {
    if (!m.tocanSaldos) return
    val viejo = m.patrimonio.cuentas.minOf { it.dia }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(LocalPaleta.current.superficie).padding(14.dp), Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { }, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            InsigniaAccion("banco")
            Column(Modifier.weight(1f)) {
                Texto("Toca actualizar tus saldos", peso = 600, alto = 1.3f)
                Suave("El más antiguo es ${cuandoEs(viejo, m.hoy)}", tamano = 14.sp)
            }
        }
        Botones {
            Boton("Actualizar saldos", fondo = LocalPaleta.current.marcador, tinta = LocalPaleta.current.sobreMarcador) { m.abrir(HojaPatrimonio.Saldos) }
            Boton("Ahora no", fondo = LocalPaleta.current.tarjeta) { m.aplazarSaldos() }
        }
    }
}

/** Todos los bancos seguidos, cada uno con lo que había escrito, para cambiar solo lo que haya cambiado. */
@Composable
internal fun PonerSaldos(m: Mesa) {
    val cuentas = m.patrimonio.cuentas.sortedByDescending { it.saldo }
    if (m.tapado) {
        Column { for (c in cuentas) key(c.id) { RenglonDeSaldo(c, m) { Texto(TAPADO, Modifier.clearAndSetSemantics { contentDescription = "Importe oculto" }, peso = 600) } } }
        MostrarImportes(m)
        return
    }
    // solo lo que se ha tocado: lo demás es lo que hay guardado
    var cambiados by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    var probado by rememberSaveable { mutableStateOf(false) }
    Suave("Cambia lo que haya cambiado: al guardar, quedan con la fecha de hoy. Si alguno no lo has mirado, déjalo vacío y se queda como estaba.", tamano = 14.sp)
    fun escrito(c: Cuenta) = cambiados[c.id] ?: escritoDelSaldo(c.saldo)
    Column {
        for ((i, c) in cuentas.withIndex()) key(c.id) {
            val valor = escrito(c)
            val teclado = remember(i == cuentas.lastIndex) { KeyboardOptions(keyboardType = DECIMAL.keyboardType, imeAction = if (i == cuentas.lastIndex) ImeAction.Done else ImeAction.Next) }
            RenglonDeSaldo(c, m, if (probado && valor.isNotBlank() && leerSaldo(valor) == null) "Escribe el saldo, por ejemplo 1.250,30" else null) {
                Row(Modifier.clip(CONTROL).background(LocalPaleta.current.superficie).padding(horizontal = 12.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                    Escribir(
                        valor, "Saldo de ${nombreDe(c)}${c.nombre?.let { " $it" }.orEmpty()}, en euros", Modifier.width(if (letraGrande()) 180.dp else 108.dp).padding(vertical = 14.dp),
                        "Sin cambiar", estiloDe().copy(textAlign = TextAlign.End), teclado, 16, marcarTodo = true,
                    ) { cambiados = cambiados + (c.id to it) }
                    Suave("€")
                }
            }
        }
    }
    Principal("Guardar saldos", Modifier.fillMaxWidth()) {
        probado = true
        val escritos = cuentas.associate { it.id to escrito(it) }.filterValues { it.isNotBlank() }
        val leidos = escritos.mapNotNull { (id, t) -> leerSaldo(t)?.let { id to it } }.toMap()
        if (leidos.size == escritos.size) m.ponerSaldos(leidos)
    }
}

/** Un banco y, a su lado o debajo, su saldo. */
@Composable
private fun RenglonDeSaldo(c: Cuenta, m: Mesa, fallo: String? = null, saldo: @Composable () -> Unit) = Column {
    val grande = letraGrande(); val b = bancoDe(c.banco)
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        InsigniaBanco(b, nombreDe(c))
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            Texto(nombreDe(c), peso = 600, lineas = 2, alto = 1.3f)
            c.nombre?.takeIf { b != null }?.let { Suave(it, tamano = 14.sp) }
            Suave("Saldo ${cuandoEs(c.dia, m.hoy)}", tamano = 14.sp, cifras = true)
            if (grande) saldo()
        }
        if (!grande) saldo()
    }
    Fallo(fallo)
    Raya()
}
