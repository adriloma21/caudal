package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.ui.hito
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.suscripciones.calendario.cobros.nombreMes
import com.suscripciones.calendario.pantallas.ImporteGrande
import com.suscripciones.calendario.pantallas.Signo
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.IPC_CONOCIDO
import com.suscripciones.calendario.patrimonio.Ipc
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.compraDentroDe
import com.suscripciones.calendario.patrimonio.haraFalta
import com.suscripciones.calendario.patrimonio.interesAlAno
import com.suscripciones.calendario.patrimonio.leerInflacion
import com.suscripciones.calendario.patrimonio.leerSaldo
import com.suscripciones.calendario.ui.Ancha
import com.suscripciones.calendario.ui.CampoTexto
import com.suscripciones.calendario.ui.DECIMAL
import com.suscripciones.calendario.ui.Enlace
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.LocalPaleta
import com.suscripciones.calendario.ui.Suave
import com.suscripciones.calendario.ui.Texto
import com.suscripciones.calendario.ui.Titulo
import com.suscripciones.calendario.ui.estiloDe
import java.time.LocalDate
import kotlin.math.abs

/** 4.0 → «4,0»; 2.25 → «2,25». */
private fun enCifra(tasa: Double) = tasa.toString().removeSuffix(".0").let { if ('.' in it) it else "$it.0" }.replace('.', ',')

private fun hasta(i: Ipc) = "${nombreMes(LocalDate.of(i.anio, i.mes, 1)).lowercase()} de ${i.anio}"

/** Lo que pierde en un año el dinero que se queda quieto, porque las cosas suben. */
@Composable
internal fun ContraLaInflacion(m: Mesa) {
    val color = LocalPaleta.current; val bancos = m.patrimonio.enBancos
    val enCuentas = if (bancos <= 0) "" else if (bancos % 100 == 0L) "${bancos / 100}" else "${bancos / 100},${(bancos % 100).toString().padStart(2, '0')}"
    // null: lo que hay en los bancos
    var puesta by rememberSaveable { mutableStateOf<String?>(null) }
    val oculta = m.tapado && bancos > 0; val cantidad = puesta ?: enCuentas
    var suya by rememberSaveable { mutableStateOf<String?>(null) }
    val ipc = m.ipc ?: IPC_CONOCIDO; val delIne = enCifra(ipc.tasa)
    val escrita = suya ?: delIne; val tasa = leerInflacion(escrita)
    val dinero = if (bancos > 0 && (oculta || cantidad == enCuentas)) bancos else leerSaldo(cantidad)

    Suave("El dinero quieto en el banco vale cada año un poco menos, porque las cosas suben de precio.", Modifier.hito("inflacion"), 16.sp)
    if (oculta) {
        ImporteOculto("lo que tienes en tus bancos")
        MostrarImportes(m)
    } else Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        ImporteGrande(cantidad, "Dinero quieto en euros", cantidad.isNotBlank() && dinero == null, { puesta = it }) { Signo("€") }
        Suave(if (bancos > 0 && dinero == bancos) "lo que tienes en tus bancos" else "dinero quieto", tamano = 16.sp)
        if (cantidad.isNotBlank() && dinero == null) Fallo("Escribe la cantidad, por ejemplo 5.000")
    }
    Column {
        CampoTexto("Inflación al año (%)", escrita, ejemplo = "3,5", teclado = DECIMAL, maximo = 6) { suya = it }
        if (tasa == null) Fallo("Escribe la inflación, por ejemplo 3,5")
        val dato = "los precios en España subieron un $delIne % en los doce meses hasta ${hasta(ipc)}"
        if (suya == null || suya == delIne) Suave("Dato del INE: $dato." + if (m.ipc == null) " Es el último que conoce la app." else "", Modifier.padding(top = 8.dp), 14.sp)
        else {
            Suave("La cifra la has puesto tú. Según el INE, $dato.", Modifier.padding(top = 8.dp), 14.sp)
            Enlace("Volver al dato del INE") { suya = null }
        }
    }
    if (dinero == null || dinero <= 0 || tasa == null) return

    val queda = compraDentroDe(dinero, tasa); val pierde = dinero - queda; val letra = LocalDensity.current.fontScale.coerceAtLeast(1f)
    Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(2.dp)) {
        BasicText(
            if (pierde == 0L) "Nada" else euros(abs(pierde), m.tapado), Modifier.fillMaxWidth(), estiloDe(48.sp, if (pierde > 0) color.mal else color.texto, 700, Ancha, cifras = true, alto = 1.1f, juntar = -.03f),
            maxLines = 1, softWrap = false, autoSize = TextAutoSize.StepBased((18 / letra).sp, 48.sp, 1.sp),
        )
        Suave(if (pierde >= 0) "pierdes en un año, aunque tu saldo no baje" else "ganas en un año, porque los precios bajan", tamano = 16.sp)
    }
    Texto("Dentro de un año, con ${euros(dinero, m.tapado)} comprarás lo que hoy cuesta ${euros(queda, m.tapado)}. Para comprar lo mismo que hoy te harán falta ${euros(haraFalta(dinero, tasa), m.tapado)}.", tamano = 16.sp, cifras = true)
    // lo que pagan las cuentas solo se sabe de lo que hay en ellas
    val interes = if (dinero == bancos) interesAlAno(m.patrimonio.cuentas) else 0L
    if (interes > 0) Column {
        val deVerdad = dinero - compraDentroDe(dinero + interes, tasa)
        Titulo("Con lo que te pagan tus cuentas")
        Dato("Intereses en un año", euros(interes, m.tapado), "Antes de impuestos")
        Dato(if (deVerdad > 0) "Pierdes de verdad" else "Ganas de verdad", euros(abs(deVerdad), m.tapado), "Contando los intereses y la subida de los precios")
    }
    Column {
        Titulo("Si sigue así")
        for (anos in listOf(5, 10)) Dato("En $anos años", euros(compraDentroDe(dinero, tasa, anos), m.tapado), "Lo que podrás comprar, en euros de hoy")
    }
    Suave("Supone que la inflación no cambia, y cambia cada mes. Las cifras a 5 y 10 años no cuentan intereses.", tamano = 14.sp)
}

@Composable
internal fun AccesoInflacion(m: Mesa) = Ir("cae", "Comparar con la inflación", "Cuánto pierde al año el dinero quieto en el banco") { m.abrir(HojaPatrimonio.Inflacion) }
