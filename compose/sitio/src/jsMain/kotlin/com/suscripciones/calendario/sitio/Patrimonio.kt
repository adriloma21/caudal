package com.suscripciones.calendario.sitio

import com.suscripciones.calendario.pantallas.patrimonio.nombreDe
import com.suscripciones.calendario.ui.COMO_SE_GUARDA
import com.suscripciones.calendario.patrimonio.netoDe
import com.suscripciones.calendario.patrimonio.tieneDe
import com.suscripciones.calendario.patrimonio.dividendos
import com.suscripciones.calendario.Excel
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Movil
import com.suscripciones.calendario.ModeloPatrimonio
import com.suscripciones.calendario.cobros.cuando
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.pantallas.patrimonio.atrasado
import com.suscripciones.calendario.pantallas.patrimonio.bancoDe
import com.suscripciones.calendario.pantallas.patrimonio.cantidadDe
import com.suscripciones.calendario.pantallas.patrimonio.cuandoEs
import com.suscripciones.calendario.pantallas.patrimonio.cuandoSeLlega
import com.suscripciones.calendario.pantallas.patrimonio.cuandoToca
import com.suscripciones.calendario.pantallas.patrimonio.estadoDelReparto
import com.suscripciones.calendario.pantallas.patrimonio.euros
import com.suscripciones.calendario.pantallas.patrimonio.inversiones
import com.suscripciones.calendario.pantallas.patrimonio.parteDeHoy
import com.suscripciones.calendario.pantallas.patrimonio.peso
import com.suscripciones.calendario.pantallas.patrimonio.precioDe
import com.suscripciones.calendario.pantallas.patrimonio.repartoCon
import com.suscripciones.calendario.pantallas.patrimonio.soloTraspasada
import com.suscripciones.calendario.pantallas.patrimonio.textoDelPrecio
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.Cuenta
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.Plazo
import com.suscripciones.calendario.patrimonio.Posicion
import com.suscripciones.calendario.patrimonio.Resumen
import com.suscripciones.calendario.patrimonio.aportacionesPendientes
import com.suscripciones.calendario.patrimonio.aporteDe
import com.suscripciones.calendario.patrimonio.avanceDe
import com.suscripciones.calendario.patrimonio.cambioEnPlazo
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.evolucion
import com.suscripciones.calendario.patrimonio.gananciaConDividendos
import com.suscripciones.calendario.patrimonio.interesAlMes
import com.suscripciones.calendario.patrimonio.nombreDe
import com.suscripciones.calendario.patrimonio.porcentajesDe
import com.suscripciones.calendario.patrimonio.proyectar
import com.suscripciones.calendario.patrimonio.rentabilidadConDividendos
import com.suscripciones.calendario.patrimonio.repartoObjetivo
import com.suscripciones.calendario.patrimonio.resumenDe
import com.suscripciones.calendario.patrimonio.ritmoDeAhorro
import com.suscripciones.calendario.patrimonio.totalEnElTiempo
import java.time.Instant
import kotlin.math.roundToLong
import kotlinx.browser.window
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.H1
import org.jetbrains.compose.web.dom.H2
import org.jetbrains.compose.web.dom.Section
import org.jetbrains.compose.web.dom.Span
import org.jetbrains.compose.web.dom.Text

enum class Apartado(val nombre: String) { RESUMEN("Resumen"), TENGO("Lo que tengo"), ANALIZAR("Analizar") }

/** La página de Patrimonio. */
@Composable
fun Patrimonio(m: Modelo, v: Vista) {
    val p = m.patrimonio
    when {
        m.patrimonioIlegible -> Div({ classes("pronto") }) {
            H1 { Text("Patrimonio") }
            Div { Text("No se puede abrir el patrimonio guardado en este navegador.") }
            Div({ classes("suave") }) { Text("Si tenías copia en Drive, empieza de nuevo y recupérala. Lo de antes se guarda aparte.") }
            Div { Boton("boton negro", alTocar = m::empezarPatrimonio) { Text("Empezar de nuevo") } }
        }
        p == null -> Div({ classes("pronto") }) { H1 { Text("Patrimonio") }; Div({ classes("suave") }) { Text("Abriendo…") } }
        p.patrimonio.vacio -> Vacio(m, p)
        else -> Lleno(m, p, v)
    }
}

@Composable
private fun Vacio(m: Modelo, p: ModeloPatrimonio) = Div({ classes("vacia-patrimonio") }) {
    H1 { Text("Patrimonio") }
    Div({ classes("entrada") }) { Text("Apunta tus fondos, ETF, acciones y criptos: cuándo compraste y a qué precio. Aquí verás cuánto valen ahora y cómo van. También el dinero que tengas en el banco.") }
    Boton("boton negro guardar", alTocar = { p.abrir(HojaPatrimonio.Buscar) }) { Text("Apunta tu primera compra") }
    Ir("banco", "Añadir un banco", "El dinero que tienes en cuentas") { p.abrir(HojaPatrimonio.Bancos) }
    if (p.cuenta != null && p.copiaPorRecuperar) Boton("enlace", alTocar = p::recuperarCopia) { Text("Recuperar la copia de mi Drive") }
    if (!m.ejemplo) VerUnEjemplo(m)
    Div({ classes("fila", "suave", "menor") }) { Icono("candado", 18); Span { Text("$COMO_SE_GUARDA Para saber los precios se pregunta por cada producto, nunca se dice cuánto tienes.") } }
}

@Composable
private fun Lleno(m: Modelo, p: ModeloPatrimonio, v: Vista) {
    val r = remember(p.patrimonio, p.mercado, p.cambios, p.hoy) { resumenDe(p.patrimonio, p.mercado, p.cambios, p.hoy) }
    Div({ classes("patrimonio") }) {
        Section({ classes("hoja") }) {
            if (m.sinLlave) Div({ classes("suave", "menor") }) { Text("Tu $APARATO no tiene PIN ni huella, así que cualquiera que lo coja puede ver esto.") }
            // como en el móvil: el total arriba, los tres apartados y lo de cada uno. En ancho, los apartados van al lado del total
            Div({ classes("portada") }) {
                Div({ classes("cabecera") }) {
                    H1 { Text("Patrimonio") }
                    Div({ classes("cabecera-fin") }) {
                        Boton("boton cuadrado", if (p.tapado) "Mostrar los importes" else "Ocultar los importes", { p.tapar(!p.tapado) }) { Icono(if (p.tapado) "ocultar" else "ver") }
                    }
                }
                Div({ classes("cifras") }) { Cifra(r, p) }
                Div({ classes("tres-apartados") }) { Segmentos(Apartado.entries.map { it to it.nombre }, v.apartado, "Apartado") { v.apartado = it } }
            }
            when (v.apartado) {
                // en el orden del móvil; en ancho, la gráfica a un lado y el aviso y la meta al otro
                Apartado.RESUMEN -> Div({ classes("resumen") }) {
                    Div({ classes("avisos-resumen") }) { AvisoSaldos(p); Aportaciones(p) }
                    Evolucion(r, p, v)
                    Meta(r, p)
                    if (p.sinPrecios && !p.actualizando) Mal("No se han podido actualizar los precios. Se usan los últimos que se saben.")
                }
                Apartado.TENGO -> { Tengo(r, p, v); Precios(r, p) }
                Apartado.ANALIZAR -> {
                    Analizar(r, p)
                    if (repartoCon(r.reparto, p.patrimonio.enBancos).size > 1) Div({ classes("bloque", "donde") }) { Reparto(r, p) }
                }
            }
        }
    }
}

/** El total, en grande, con cómo va. */
@Composable
private fun Cifra(r: Resumen, p: ModeloPatrimonio) {
    val conPrecio = r.abiertas.any { it.valor != null }; val cuentas = p.patrimonio.cuentas; val bancos = p.patrimonio.enBancos; val hayDeudas = p.patrimonio.deudas.isNotEmpty()
    Div({ classes("total") }) {
        if (conPrecio || cuentas.isNotEmpty() || hayDeudas) Span({ classes("cifra", "enorme") }) { Text(euros(netoDe(r, p.patrimonio), p.tapado)) }
        // debajo del total y antes de cómo va, como en el móvil; en ancho, los cambios se ponen al lado
        if (hayDeudas || cuentas.isNotEmpty()) Div({ classes("desglose") }) {
            // con deudas, lo de arriba es el resultado: aquí, de dónde sale
            if (hayDeudas) Div({ classes("fuerte") }) { Text("Tienes ${euros(tieneDe(r, p.patrimonio), p.tapado)} y debes ${euros(p.patrimonio.debe, p.tapado)}") }
            if (cuentas.isNotEmpty()) Div({ classes("suave") }) { Text((if (conPrecio) "${euros(r.valor, p.tapado)} invertidos y " else "") + "${euros(bancos, p.tapado)} en bancos") }
        }
        if (conPrecio) Div({ classes("total-cambios") }) {
            Div { Variacion(r.gananciaConDividendos, r.rentabilidadConDividendos, p.tapado, if (cuentas.isEmpty() && !hayDeudas) "en total" else "invirtiendo") }
            // un sábado, el último cambio es el del viernes
            r.hoy?.let { Div { Variacion(it, parteDeHoy(r.valor, it), p.tapado, if (r.abiertas.any { a -> a.hoy != null && a.precio?.dia == p.hoy }) "hoy" else "el último día", "suave") } }
        }
    }
    if (conPrecio && r.sinPrecio.isNotEmpty()) Div({ classes("suave", "menor") }) { Text("No cuenta ${inversiones(r.sinPrecio.size)} sin precio.") }
    if (!conPrecio && p.patrimonio.activos.isNotEmpty()) Div({ classes("suave") }) { Text(if (r.abiertas.isEmpty()) "Ahora mismo no tienes nada invertido." else if (p.actualizando) "Buscando los precios…" else "Todavía no se sabe el precio de lo que tienes. Actualiza o ponlo tú.") }
}

/** Una sola gráfica: todo el patrimonio o solo las inversiones. Sin bancos son lo mismo, y no hay que elegir. */
@Composable
private fun Evolucion(r: Resumen, p: ModeloPatrimonio, v: Vista) {
    val hayTotal = p.patrimonio.cuentas.isNotEmpty() || p.patrimonio.deudas.isNotEmpty(); val hayInversiones = r.abiertas.any { (it.valor ?: 0) > 0 }
    if (!hayTotal && !hayInversiones) return
    val altura = if (window.innerWidth > 760) 300 else 196
    Div({ classes("evolucion") }) {
        if (hayTotal && hayInversiones) Segmentos(listOf(false to "Todo", true to "Solo inversiones"), v.soloInversiones, "Qué enseña la gráfica") { v.soloInversiones = it }
        else H2 { Text("Evolución") }
        if (hayInversiones && (v.soloInversiones || !hayTotal)) {
            val dias = remember(p.patrimonio, p.mercado, p.cambios, p.hoy, v.plazo) { evolucion(p.patrimonio, p.mercado, p.cambios, p.hoy, v.plazo) }
            val cambio = remember(p.patrimonio, dias, v.plazo) { cambioEnPlazo(p.patrimonio, p.mercado, p.cambios, p.hoy, v.plazo, dias) }
            key("inversiones") { GraficaInversiones(dias, v.plazo, p.tapado, cambio, altura) { v.plazo = it } }
            Div({ classes("suave", "menor") }) {
                Text("Has puesto ${euros(r.puesto, p.tapado)}" + (if (r.dividendos > 0) " y cobrado ${euros(r.dividendos, p.tapado)} en dividendos" else "") + (r.alAno?.let { ". Al año, ${com.suscripciones.calendario.pantallas.patrimonio.tanto(it, 1)}" }.orEmpty()))
            }
        } else {
            val dias = remember(p.patrimonio, p.mercado, p.cambios, p.hoy, v.plazo) { totalEnElTiempo(p.patrimonio, p.mercado, p.cambios, p.hoy, v.plazo) }
            key("total") { GraficaTotal(dias, p.patrimonio.cuentas, p.patrimonio.deudas, hayInversiones, v.plazo, p.tapado, altura) { v.plazo = it } }
        }
    }
}

/** En qué está el dinero: cada inversión ocupa según lo que vale. */
@Composable
private fun Mosaico(r: Resumen, p: ModeloPatrimonio) {
    val valoradas = r.abiertas.filter { (it.valor ?: 0) > 0 }.sortedByDescending { it.valor }
    if (valoradas.isEmpty()) return
    val todo = r.valor + p.patrimonio.enBancos
    // en ancho se reparte con las medidas del hueco, para que las parcelas no salgan aplastadas
    val ancha = window.innerWidth > 760
    MosaicoDe(valoradas.map { it.valor!!.toDouble() }, if (ancha) (window.innerWidth - 290).coerceIn(500, 2000).toFloat() else (window.innerWidth - 32).coerceIn(280, 700).toFloat(), if (ancha && window.innerWidth >= 1400) 270f else 232f) { i, parcela, escrita ->
        val pos = valoradas[i]; val a = pos.activo; val cuanto = euros(pos.valor!!, p.tapado); val suPeso = peso(pos.valor!!.toDouble() / todo)
        Parcela(parcela, tonoDe(com.suscripciones.calendario.pantallas.patrimonio.colorNumero(a)), "${a.nombre}, $cuanto, $suPeso", escrita, { p.abrir(HojaPatrimonio.Inversion(a.id)) }) {
            Sello(com.suscripciones.calendario.pantallas.patrimonio.logoDe(a), com.suscripciones.calendario.pantallas.patrimonio.selloDe(a.sigla, a.nombre), if (parcela.alto >= 100 && escrita) 34 else 20)
            if (escrita) Span({ classes("parcela-letras") }) { Span { Text(a.nombre) }; Span({ classes("parcela-valor") }) { Text(if (p.tapado) suPeso else cuanto) } }
        }
    }
}

@Composable
private fun Aportaciones(p: ModeloPatrimonio) {
    val pendientes = remember(p.patrimonio, p.hoy) { aportacionesPendientes(p.patrimonio, p.hoy) }
    for ((a, toca) in pendientes) key(a.id) {
        val plan = a.plan ?: return@key
        Div({ classes("aviso-aporte") }) {
            Div({ classes("fila") }) {
                InsigniaActivo(a, 38)
                Span({ classes("linea-texto") }) {
                    Span({ classes("fuerte") }) { Text("Toca aportar ${if (p.tapado) "" else "${euros(plan.euros)} "}a ${a.nombre}") }
                    Span({ classes("suave", "menor") }) { Text(cuandoToca(toca, p.hoy)) }
                }
            }
            Div({ classes("fila") }) {
                Boton("boton negro", alTocar = { apuntarAportacion(p, a, plan, toca) }) { Text("Apuntar compra") }
                Boton("boton claro", alTocar = { cambiarActivo(p, a.id) { it.copy(plan = it.plan?.copy(saltado = toca)) } }) { Text("Este mes no") }
            }
            Div({ classes("suave", "menor") }) { Text("Sale rellena aproximada: compruébala antes de guardar.") }
        }
    }
}

@Composable
private fun Meta(r: Resumen, p: ModeloPatrimonio) {
    val meta = p.patrimonio.meta
    Div({ classes("bloque", "la-meta") }) {
        if (meta == null) Ir("moneda", "Ponte una meta", "Cuánto quieres tener y para cuándo") { p.abrir(HojaPatrimonio.Meta) }
        else {
            val ritmo = remember(p.patrimonio, p.hoy) { ritmoDeAhorro(p.patrimonio, p.hoy) }
            val a = avanceDe(meta, r.valor + p.patrimonio.enBancos, ritmo, p.hoy)
            Boton("meta", "Ver tu meta", { p.abrir(HojaPatrimonio.Meta) }) {
                Span({ classes("fila", "entre") }) { H2 { Text(meta.nombre ?: "Tu meta") }; Span({ classes("fuerte") }) { Text("${a.tanto}\u00a0%") } }
                Medidor(a.parte)
                Span({ classes("suave", "menor") }) { Text(cuandoSeLlega(a, ritmo)) }
            }
        }
    }
}

/** Las cuentas que se miran de vez en cuando. */
@Composable
private fun Analizar(r: Resumen, p: ModeloPatrimonio) = Div({ classes("analisis") }) {
    val quiere = porcentajesDe(p.patrimonio)
    // con una sola inversión no hay nada que repartir
    if (quiere.isNotEmpty() || r.abiertas.size >= 2)
        Ir("barras", "Tu reparto", if (quiere.isEmpty()) "Di cuánto quieres en cada inversión" else estadoDelReparto(repartoObjetivo(r, quiere))) { p.abrir(HojaPatrimonio.Objetivo) }
    if (r.valor + p.patrimonio.enBancos > 0) Ir("sube", "Cómo puede crecer", "Cuánto podrías tener dentro de unos años") { p.abrir(HojaPatrimonio.Proyeccion) }
    if (r.abiertas.any { it.valor != null } || r.cerradas.isNotEmpty()) Ir("barras", "Comparar con el mundo", "Qué tendrías metiendo lo mismo en el índice mundial") { p.abrir(HojaPatrimonio.Comparar) }
    Ir("cae", "Comparar con la inflación", "Cuánto pierde al año el dinero quieto en el banco") { p.abrir(HojaPatrimonio.Inflacion) }
    if (p.patrimonio.activos.isNotEmpty()) Ir("nota", "Ventas por año", "Lo ganado al vender y los dividendos") { p.abrir(HojaPatrimonio.Ventas) }
    Ir("renovar", "Apuntar un traspaso", "De un fondo a otro, con su fecha y su coste") { if (p.patrimonio.activos.any { it.clase == Clase.FONDO }) p.abrir(HojaPatrimonio.Traspaso) else p.traspasarA(null) }
}

@Composable
private fun FilaCuenta(p: ModeloPatrimonio, c: Cuenta, parte: Double?) {
    val b = bancoDe(c.banco); val nombre = nombreDe(c)
    Boton("renglon", alTocar = { p.abrir(HojaPatrimonio.Saldo(c.banco, c.id)) }) {
        InsigniaBanco(b, nombre)
        Span({ classes("renglon-texto") }) {
            Span({ classes("nombre") }) { Text(nombre) }
            Span({ classes("suave", "menor") }) { Text(listOfNotNull(c.nombre?.takeIf { b != null }, "Saldo ${cuandoEs(c.dia, p.hoy)}", parte?.let(::peso)).joinToString(" · ")) }
            interesAlMes(c.saldo, c.tae)?.let { Span({ classes("suave", "menor") }) { Text("Te da unos ${euros(it, p.tapado)} al mes") } }
        }
        Span({ classes("monto") }) { Text(euros(c.saldo, p.tapado)) }
    }
}

/** Cada inversión y cada banco: el mapa y la tabla, los bancos y lo ya vendido. */
@Composable
private fun Tengo(r: Resumen, p: ModeloPatrimonio, v: Vista) {
    val bancos = p.patrimonio.enBancos; val cuentas = p.patrimonio.cuentas; val todo = r.valor + bancos
    if (r.abiertas.isNotEmpty()) {
        H2({ classes("titulo-tabla") }) { Text("Inversiones") }
        // el mapa se ve de un golpe cuánto pesa cada una; debajo, todas con sus cifras
        Mosaico(r, p)
        Div({ classes("bienes") }) { for (pos in r.abiertas) key(pos.activo.id) { FilaPosicion(p, pos, pos.valor?.takeIf { todo > 0 }?.let { it.toDouble() / todo }) } }
    }
    if (cuentas.isEmpty()) Ir("banco", "Añadir un banco", "El dinero que tienes en cuentas") { p.abrir(HojaPatrimonio.Bancos) }
    else {
        Div({ classes("fila", "entre", "titulo-tabla", "los-bancos") }) {
            H2 { Text("Bancos") }
            Div({ classes("fila", "enlaces") }) {
                // con uno solo basta con tocarlo
                if (cuentas.size > 1) Boton("enlace", alTocar = { p.abrir(HojaPatrimonio.Saldos) }) { Text("Actualizar saldos") }
                Boton("enlace", alTocar = { p.abrir(HojaPatrimonio.Bancos) }) { Text("Añadir banco") }
            }
        }
        Div({ classes("bienes", "los-bancos") }) { for (c in cuentas.sortedByDescending { it.saldo }) key(c.id) { FilaCuenta(p, c, if (todo > 0) c.saldo.toDouble() / todo else null) } }
    }
    val deudas = p.patrimonio.deudas
    if (deudas.isEmpty()) Div({ classes("una-deuda") }) { Ir("moneda", "Añadir una deuda", "Hipoteca o préstamo: se resta de tu total") { p.abrir(HojaPatrimonio.Deuda()) } }
    else {
        Div({ classes("fila", "entre", "titulo-tabla", "las-deudas") }) {
            H2 { Text("Lo que debes") }
            Boton("enlace", alTocar = { p.abrir(HojaPatrimonio.Deuda()) }) { Text("Añadir deuda") }
        }
        Div({ classes("bienes", "las-deudas") }) { for (d in deudas.sortedByDescending { it.pendiente }) key(d.id) { FilaDeuda(p, d) } }
    }
    if (r.cerradas.isNotEmpty()) {
        val nombre = if (r.cerradas.any { soloTraspasada(it.activo) }) "ya vendidas o traspasadas" else "ya vendidas"
        Div { Boton("enlace", alTocar = { v.vendidas = !v.vendidas }) { Text(if (v.vendidas) "Ocultar las $nombre" else "Ver las $nombre (${r.cerradas.size})") } }
        if (v.vendidas) {
            Div({ classes("suave", "menor") }) { Text("Lo que ganaste o perdiste con cada una.") }
            Div({ classes("bienes") }) { for (pos in r.cerradas) key(pos.activo.id) { FilaPosicion(p, pos, null) } }
        }
    }
}

/** Una inversión, como su fila en el móvil. */
@Composable
private fun FilaPosicion(p: ModeloPatrimonio, pos: Posicion, parte: Double?) {
    val a = pos.activo; val precio = pos.precio
    Div({ classes("bien", "fila-tabla"); if (pos.cerrada) classes("apagada"); onClick { p.abrir(HojaPatrimonio.Inversion(a.id)) } }) {
        Boton("nombre-tabla", alTocar = { p.abrir(HojaPatrimonio.Inversion(a.id)) }) {
            InsigniaActivo(a, 34)
            Span({ classes("linea-texto") }) {
                Span { Text(a.nombre) }
                Span({ classes("suave", "menor", "sin-fuerza") }) {
                    Text(when {
                        pos.cerrada -> a.clase.nombre
                        precio == null -> if (p.actualizando && a.clave != null) "Buscando su precio…" else "Sin precio"
                        else -> listOfNotNull(a.clase.nombre, parte?.let(::peso)).joinToString(" · ")
                    })
                }
                if (precio != null && !pos.cerrada && atrasado(precio.dia, p.hoy)) Span({ classes("suave", "menor", "sin-fuerza") }) { Text(textoDelPrecio(precio, p.hoy)) }
            }
        }
        Div({ classes("cuanto-bien") }) {
            when {
                precio == null && !pos.cerrada -> Boton("boton chico", "Poner precio a ${a.nombre}", { p.abrir(HojaPatrimonio.Precio(a.id)) }) { Text("Poner precio") }
                pos.cerrada && soloTraspasada(a) -> Text("Traspasado")
                pos.cerrada -> Variacion(pos.realizado + pos.dividendos, null, p.tapado)
                else -> pos.valor?.let {
                    Span({ classes("monto") }) { Text(euros(it, p.tapado)) }
                    if (pos.rentabilidadConDividendos != null) Variacion(null, pos.rentabilidadConDividendos, p.tapado)
                }
            }
        }
    }
}

@Composable
private fun Reparto(r: Resumen, p: ModeloPatrimonio) {
    val bancos = p.patrimonio.enBancos; val partes = repartoCon(r.reparto, bancos)
    if (partes.isEmpty()) return
    H2 { Text(if (bancos > 0) "Dónde está" else "Por clase") }
    for (x in partes) Div({ classes("barra") }) {
        Span({ classes("fila", "entre") }) { Span { Text(x.nombre) }; Span { Text(if (p.tapado) peso(x.peso) else "${euros(x.valor)} · ${peso(x.peso)}") } }
        Span({ classes("raya"); style { property("width", "${(x.peso * 100).roundToLong().coerceIn(1, 100)}%") } })
    }
}

@Composable
private fun Precios(r: Resumen, p: ModeloPatrimonio) {
    if (p.patrimonio.activos.none { it.clave != null }) return
    val consultado = p.mercado.consultado; val viejo = r.precioMasViejo
    Div({ classes("bloque") }) {
        Div({ classes("suave", "menor") }) {
            Text((if (consultado > 0) "Precios consultados el ${cuando(Instant.ofEpochMilli(consultado).toString())}." else "Los precios aún no se han consultado.") + if (viejo != null && atrasado(viejo, p.hoy)) " El más antiguo es ${cuandoEs(viejo, p.hoy)}: algunos fondos lo publican con días de retraso." else "")
        }
        if (p.sinPrecios && !p.actualizando) Mal("No se han podido actualizar. Se usan los últimos que se saben.")
        Boton("boton", alTocar = { if (!p.actualizando) p.actualizar() }) { Icono("actualizar", 16); Text(if (p.actualizando) "Actualizando…" else "Actualizar precios") }
        Div({ classes("suave", "menor") }) { Text("Son orientativos: vienen de Yahoo Finance y CoinGecko y pueden llegar con retraso.") }
    }
}

internal fun cambiarActivo(p: ModeloPatrimonio, id: String, cambio: (Activo) -> Activo) = p.guardar { x -> x.copy(activos = x.activos.map { if (it.id == id) cambio(it) else it }) }
