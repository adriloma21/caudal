package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.comun.*
import com.suscripciones.calendario.datos.Actualizar
import com.suscripciones.calendario.datos.Drive
import com.suscripciones.calendario.datos.mismo
import com.suscripciones.calendario.ejemplo
import com.suscripciones.calendario.pantallas.patrimonio.atrasado
import com.suscripciones.calendario.pantallas.patrimonio.cuandoEs
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.inversiones
import com.suscripciones.calendario.pantallas.patrimonio.peso
import com.suscripciones.calendario.pantallas.patrimonio.soloTraspasada
import com.suscripciones.calendario.pantallas.patrimonio.tanto
import com.suscripciones.calendario.pantallas.patrimonio.textoDelPrecio
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.Posicion
import com.suscripciones.calendario.patrimonio.Resumen
import com.suscripciones.calendario.patrimonio.cambioEnPlazo
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.dividendos
import com.suscripciones.calendario.patrimonio.evolucion
import com.suscripciones.calendario.patrimonio.gananciaConDividendos
import com.suscripciones.calendario.patrimonio.netoDe
import com.suscripciones.calendario.patrimonio.rentabilidadConDividendos
import com.suscripciones.calendario.patrimonio.tieneDe
import com.suscripciones.calendario.pantallas.patrimonio.parteDeHoy
import com.suscripciones.calendario.pantallas.patrimonio.repartoCon
import com.suscripciones.calendario.ui.*
import java.time.Instant

/** Lo que se dice de una inversión al lado de su nombre. */
sealed interface Cuanto {
    data object SinPrecio : Cuanto
    data object Traspasada : Cuanto
    data class Vendida(val ganado: Long) : Cuanto
    /** `importe`: null si no se sabe a cuánto está su moneda. */
    data class Vale(val importe: Long?, val rentabilidad: Double?) : Cuanto
}
fun cuantoDe(p: Posicion): Cuanto = when {
    p.cerrada -> if (soloTraspasada(p.activo)) Cuanto.Traspasada else Cuanto.Vendida(p.realizado + p.dividendos)
    p.precio == null -> Cuanto.SinPrecio
    else -> Cuanto.Vale(p.valor, p.rentabilidadConDividendos)
}
/** Lo que va debajo de su nombre. `parte`: lo que pesa en el total, de 0 a 1. */
fun detallesDe(p: Posicion, parte: Double?, m: Mesa): List<String> {
    val a = p.activo; val precio = p.precio
    if (p.cerrada) return listOf(a.clase.nombre)
    if (precio == null) return listOf(if (m.actualizando && a.clave != null) "Buscando su precio…" else "Sin precio")
    return listOfNotNull(listOfNotNull(a.clase.nombre, parte?.let(::peso)).joinToString(" · "), textoDelPrecio(precio, m.hoy).takeIf { atrasado(precio.dia, m.hoy) })
}

/** Las cifras de arriba: el total, de dónde sale y cómo va. */
class Total(val cifra: String?, val deudas: String?, val bancos: String?, val cambios: List<Cambio>, val nota: String?)
class Cambio(val centimos: Long, val parte: Double?, val cuando: String)
fun totalDe(r: Resumen, m: Mesa): Total {
    val p = m.patrimonio; val conPrecio = r.abiertas.any { it.valor != null }; val hayBancos = p.cuentas.isNotEmpty(); val hayDeudas = p.deudas.isNotEmpty()
    return Total(
        cifra = if (conPrecio || hayBancos || hayDeudas) euros(netoDe(r, p), m.tapado) else null,
        // con deudas, la cifra es el resultado: aquí, de dónde sale
        deudas = if (hayDeudas) "Tienes ${euros(tieneDe(r, p), m.tapado)} y debes ${euros(p.debe, m.tapado)}" else null,
        bancos = if (hayBancos) (if (conPrecio) "${euros(r.valor, m.tapado)} invertidos y " else "") + "${euros(p.enBancos, m.tapado)} en bancos" else null,
        cambios = if (!conPrecio) emptyList() else listOfNotNull(
            Cambio(r.gananciaConDividendos, r.rentabilidadConDividendos, if (hayBancos || hayDeudas) "invirtiendo" else "en total"),
            // un sábado, el último cambio es el del viernes
            r.hoy?.let { hoy -> Cambio(hoy, parteDeHoy(r.valor, hoy), if (r.abiertas.any { it.hoy != null && it.precio?.dia == m.hoy }) "hoy" else "el último día") },
        ),
        nota = when {
            conPrecio -> if (r.sinPrecio.isEmpty()) null else "No cuenta ${inversiones(r.sinPrecio.size)} sin precio."
            p.activos.isEmpty() -> null
            r.abiertas.isEmpty() -> "Ahora mismo no tienes nada invertido."
            m.actualizando -> "Buscando los precios…"
            else -> "Todavía no se sabe el precio de lo que tienes. Actualiza o ponlo tú."
        },
    )
}

@Composable
fun PatrimonioVacio(m: Modelo, p: Mesa) {
    Portadilla("Patrimonio")
    Parrafo("Apunta tus fondos, ETF, acciones y criptos: cuándo compraste y a qué precio. Aquí verás cuánto valen ahora y cómo van. También el dinero que tengas en el banco.")
    Principal("Apunta tu primera compra") { p.abrir(HojaPatrimonio.Buscar) }
    Ir("banco", "Añadir un banco", "El dinero que tienes en cuentas") { p.abrir(HojaPatrimonio.Bancos) }
    if (p.cuenta != null && p.copiaPorRecuperar) Enlace("Recuperar la copia de mi Drive", alTocar = p::recuperarCopia)
    if (!m.ejemplo) Boton("Ver un ejemplo", alTocar = m::verEjemplo)
    ConIcono("candado", "$COMO_SE_GUARDA Para saber los precios se pregunta por cada producto, nunca se dice cuánto tienes.")
}

/** Una sola gráfica: todo el patrimonio o solo las inversiones. Sin bancos ni deudas son lo mismo, y no hay que elegir. */
@Composable
fun Evolucion(r: Resumen, m: Mesa) {
    val p = m.patrimonio; val v = m.vista; val hayTotal = p.cuentas.isNotEmpty() || p.deudas.isNotEmpty(); val hayInversiones = r.abiertas.any { (it.valor ?: 0) > 0 }
    if (hayTotal || hayInversiones) Hito("evolucion") {
        if (hayTotal && hayInversiones) Segmentos(listOf(false to "Todo", true to "Solo inversiones"), v.soloInversiones, "Qué enseña la gráfica") { v.soloInversiones = it } else Rotulo("Evolución")
        if (hayInversiones && (v.soloInversiones || !hayTotal)) {
            val dias = remember(p, m.mercado, m.cambios, m.hoy, v.plazo) { evolucion(p, m.mercado, m.cambios, m.hoy, v.plazo) }
            val cambio = remember(p, dias, v.plazo) { cambioEnPlazo(p, m.mercado, m.cambios, m.hoy, v.plazo, dias) }
            GraficaInversiones(dias, v.plazo, m.tapado, cambio, AltoGrafica.PESTANA) { v.plazo = it }
            Pista("Has puesto ${euros(r.puesto, m.tapado)}" + (if (r.dividendos > 0) " y cobrado ${euros(r.dividendos, m.tapado)} en dividendos" else "") + r.alAno?.let { ". Al año, ${tanto(it, 1)}" }.orEmpty())
        } else GraficaTotal(m, v.plazo, hayInversiones) { v.plazo = it }
    }
}

/** Cada inversión, cada banco, lo que se debe y lo ya vendido. */
@Composable
fun LoQueTengo(r: Resumen, m: Mesa) {
    val p = m.patrimonio; val v = m.vista; val todo = r.valor + p.enBancos
    fun parteDe(centimos: Long?) = if (centimos == null || todo <= 0) null else centimos.toDouble() / todo
    if (r.abiertas.isNotEmpty()) {
        val valoradas = remember(r) { r.abiertas.filter { (it.valor ?: 0) > 0 } }
        // en el mapa se ve de un golpe cuánto pesa cada una; debajo, todas con sus cifras
        Lista("Inversiones", "inversiones", arriba = { if (valoradas.isNotEmpty()) Hito("parcelas") { Mapa(valoradas, todo, m) } }) { for (x in r.abiertas) key(x.activo.id) { FilaInversion(x, parteDe(x.valor), m) } }
    }
    if (p.cuentas.isEmpty()) Ir("banco", "Añadir un banco", "El dinero que tienes en cuentas") { m.abrir(HojaPatrimonio.Bancos) }
    else Lista(
        "Bancos", "bancos",
        // con uno solo basta con tocarlo
        listOfNotNull(if (p.cuentas.size > 1) Pulsador("Actualizar saldos") { m.abrir(HojaPatrimonio.Saldos) } else null, Pulsador("Añadir banco") { m.abrir(HojaPatrimonio.Bancos) }),
    ) { for (c in p.cuentas.sortedByDescending { it.saldo }) key(c.id) { FilaCuenta(c, parteDe(c.saldo), m) } }
    if (p.deudas.isEmpty()) Ir("moneda", "Añadir una deuda", "Hipoteca o préstamo: se resta de tu total") { m.abrir(HojaPatrimonio.Deuda()) }
    else Lista("Lo que debes", "deudas", listOf(Pulsador("Añadir deuda") { m.abrir(HojaPatrimonio.Deuda()) })) { for (d in p.deudas.sortedByDescending { it.pendiente }) key(d.id) { FilaDeuda(d, m) } }
    if (r.cerradas.isNotEmpty()) {
        val nombre = if (r.cerradas.any { soloTraspasada(it.activo) }) "ya vendidas o traspasadas" else "ya vendidas"
        Enlace(if (v.vendidas) "Ocultar las $nombre" else "Ver las $nombre (${r.cerradas.size})") { v.vendidas = !v.vendidas }
        if (v.vendidas) { Pista("Lo que ganaste o perdiste con cada una."); Filas { for (x in r.cerradas) key(x.activo.id) { FilaInversion(x, null, m) } } }
    }
    if (p.activos.any { it.clave != null }) Precios(r, m)
}

/** De cuándo son los precios, y ponerlos al día. */
@Composable
private fun Precios(r: Resumen, m: Mesa) = Separados {
    val consultado = m.mercado.consultado; val viejo = r.precioMasViejo
    val cuando = remember(consultado) { if (consultado > 0) "Precios consultados el ${cuando(Instant.ofEpochMilli(consultado).toString())}." else "Los precios aún no se han consultado." }
    Pista(cuando + if (viejo != null && atrasado(viejo, m.hoy)) " El más antiguo es ${cuandoEs(viejo, m.hoy)}: algunos fondos lo publican con días de retraso." else "")
    AvisoSinPrecios(m)
    ConDibujo(Pulsador(if (m.actualizando) "Actualizando…" else "Actualizar precios", "actualizar", puede = !m.actualizando, alTocar = m::actualizar))
    Pista("Son orientativos: vienen de Yahoo Finance y CoinGecko y pueden llegar con retraso.")
}
@Composable
fun AvisoSinPrecios(m: Mesa) { if (m.sinPrecios && !m.actualizando) Fallo("No se han podido actualizar los precios. Se usan los últimos que se saben.") }

/** En qué está el dinero, por clases. */
@Composable
fun DondeEsta(r: Resumen, m: Mesa) {
    val bancos = m.patrimonio.enBancos; val partes = remember(r, bancos) { repartoCon(r.reparto, bancos) }
    if (partes.size > 1) Hito("donde") {
        Rotulo(if (bancos > 0) "Dónde está" else "Por clase")
        Filas { for (x in partes) BarraCon(x.nombre, if (m.tapado) peso(x.peso) else "${euros(x.valor)} · ${peso(x.peso)}", x.peso.toFloat()) }
    }
}
