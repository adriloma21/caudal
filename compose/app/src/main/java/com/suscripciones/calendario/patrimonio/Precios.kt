package com.suscripciones.calendario.patrimonio

import com.suscripciones.calendario.datos.analizar
import com.suscripciones.calendario.datos.entero
import com.suscripciones.calendario.datos.lista
import com.suscripciones.calendario.datos.objeto
import com.suscripciones.calendario.datos.texto
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.math.BigDecimal
import java.math.MathContext
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.TreeMap

/*
 * A las fuentes solo les llega lo buscado o el código de un producto: ni cantidades, ni cookies, ni nada de la app.
 * Nada de aquí se escribe en el registro (Log), tampoco los fallos.
 */

class Consulta(val codigo: Int, val texto: String)
/** No hay red, o la fuente no responde o contesta algo que no se entiende. */
open class SinPrecios(detalle: String, causa: Throwable? = null) : Exception(detalle, causa)

private const val YAHOO = "https://query1.finance.yahoo.com"; private const val GECKO = "https://api.coingecko.com/api/v3"
private const val RATO = 15 * 60_000L
/** Lo que se pide antes de `desde`: siempre queda un cierre anterior, aunque caiga en fiesta. */
private const val MARGEN = 14L
/** CoinGecko no da más sin pagar. */
private const val TOPE_CRIPTO = 365L
private const val DIARIO = 366L; private const val CON_DETALLE = 730L
private const val PUESTO_RAZONABLE = 500L
private val REDONDEO = MathContext(8)

/** Yahoo Finance para fondos, ETF y acciones, y CoinGecko para criptos. Espera a la red: fuera de la pantalla. */
class Mercados(private val red: (url: String) -> Consulta = ::pedirWeb, private val ahora: () -> Long = System::currentTimeMillis) {
    /** Hasta qué día se ha pedido ya cada serie: si la fuente no tiene tanto, que no se le pida otra vez en cada consulta. */
    private val pedidas = HashMap<Clave, LocalDate>()

    /** Por nombre, sigla o ISIN. Falla con SinPrecios solo si no responde ninguna fuente. */
    fun buscar(texto: String): List<Hallazgo> {
        val t = texto.trim().replace(Regex("\\s+"), " ").take(100); if (t.isEmpty()) return emptyList()
        val isin = t.replace(" ", "").uppercase().takeIf(::esIsin)
        if (isin != null) return porIsin(isin)
        val fallos = ArrayList<SinPrecios>()
        val valores = try { ordenar(enYahoo(t)).map { it.hallazgo() } } catch (e: SinPrecios) { fallos += e; emptyList() }
        val criptos = try { enGecko(t) } catch (e: SinPrecios) { fallos += e; emptyList() }
        if (fallos.size == 2) throw fallos[0]
        val (justas, otras) = criptos.partition { (h, puesto) -> puesto <= PUESTO_RAZONABLE && (h.sigla.equals(t, true) || h.nombre.equals(t, true)) }
        return justas.map { it.first } + valores + otras.map { it.first }
    }

    /**
     * Pone al día los precios de `claves`. Lo que falle conserva lo que hubiera en `viejo`; `SinPrecios` solo si fallan todos.
     * `desde`: el primer día que hace falta de cada serie.
     */
    fun poner(claves: Map<Clave, LocalDate>, viejo: Mercado): Mercado {
        val yahoo = claves.filterKeys { it.fuente == Fuente.YAHOO }; val criptos = claves.filterKeys { it.fuente == Fuente.COINGECKO }
        if (yahoo.isEmpty() && criptos.isEmpty()) return viejo.copy(consultado = ahora())
        val cotizaciones = viejo.cotizaciones.toMutableMap(); val series = viejo.series.toMutableMap()
        var bien = 0; var fallo: SinPrecios? = null
        recorrer(yahoo, { fallo = it }) { clave, desde ->
            val (c, s) = valor(clave, desde, viejo.series[clave])
            cotizaciones[clave] = c; bien++; if (s != null) series[clave] = s
        }
        if (criptos.isNotEmpty()) try {
            val precios = preciosCripto(criptos.keys); cotizaciones += precios; bien += precios.size
            // la que no viene ya no existe: pedir su historia sería gastar una petición de las pocas que hay
            recorrer(criptos.filterKeys { it in precios }, {}) { clave, desde -> historiaCripto(clave, desde, viejo.series[clave])?.let { series[clave] = it } }
        } catch (e: SinPrecios) { fallo = e }
        if (bien == 0) throw fallo ?: SinPrecios("ningún precio")
        return Mercado(ahora(), cotizaciones, series)
    }

    /** De una en una. Si la fuente pide parar, o no contesta dos veces, no se insiste con las demás. */
    private fun recorrer(claves: Map<Clave, LocalDate>, alFallar: (SinPrecios) -> Unit, hacer: (Clave, LocalDate) -> Unit) {
        var mudas = 0
        for ((clave, desde) in claves) try { hacer(clave, desde) } catch (e: SinPrecios) {
            alFallar(e)
            if (e is Freno || e is Muda && ++mudas == 2) return
        }
    }

    private fun pedir(url: String): JsonObject {
        val r = try { red(url) } catch (e: InterruptedException) { throw e } catch (e: Exception) { throw Muda(e) }
        if (r.codigo == 429) throw Freno()
        if (r.codigo != 200) throw SinPrecios("respuesta ${r.codigo}")
        return analizar(r.texto).objeto() ?: throw SinPrecios("respuesta ilegible")
    }

    // --- Yahoo

    private fun enYahoo(texto: String): List<Valor> {
        val quotes = pedir("$YAHOO/v1/finance/search?q=${codificar(texto)}&quotesCount=20&newsCount=0")["quotes"].lista() ?: throw SinPrecios("búsqueda ilegible")
        return quotes.mapNotNull { leerValor(it.objeto()) }.distinctBy { it.simbolo }
    }

    /** Con el ISIN Yahoo suele dar una sola bolsa, a veces en dólares. Las demás se buscan por el nombre completo. */
    private fun porIsin(isin: String): List<Hallazgo> {
        val dados = enYahoo(isin); val base = dados.firstOrNull { it.largo != null }
        // la bolsa de Stuttgart llama fondo a lo que es un ETF, y deja el nombre a medias
        val propios = dados.map { v -> v.copy(largo = v.largo ?: base?.largo, clase = if (v.clase == Clase.FONDO && dados.any { it.clase == Clase.ETF }) Clase.ETF else v.clase) }
        val seguros = propios.map { it.hallazgo(isin) }
        if (base == null || base.clase == Clase.FONDO || base.clase == Clase.ACCION && propios.any { it.enEuros }) return seguros
        return try {
            val hermanos = enYahoo(base.largo!!).filter { v -> v.largo == base.largo && v.clase == base.clase && v.enEuros && dados.none { it.simbolo == v.simbolo } }.take(8)
            when {
                hermanos.isEmpty() -> seguros
                // dos acciones de la misma empresa (ordinaria y preferente) se llaman igual: se ofrecen sin asegurar el ISIN
                base.clase == Clase.ACCION -> seguros + hermanos.map { it.hallazgo() }
                else -> {
                    val iguales = siSePuede { mismoPrecio(base, hermanos) }
                    if (iguales == null) seguros + hermanos.map { it.hallazgo() }
                    else (propios + hermanos.filter { it.simbolo in iguales }).sortedBy { !it.enEuros }.map { it.hallazgo(isin) }
                }
            }
        } catch (_: SinPrecios) { seguros }
    }

    private fun <T> siSePuede(hacer: () -> T): T? = try { hacer() } catch (_: SinPrecios) { null }

    /** El nombre no basta (hay clases distintas que lo comparten): además tienen que cotizar en euros y valer lo mismo. */
    private fun mismoPrecio(base: Valor, otros: List<Valor>): Set<String> {
        val pedidos = listOf("EURUSD=X", "EURGBP=X", "EURCHF=X", base.simbolo) + otros.map { it.simbolo }
        val r = pedir("$YAHOO/v7/finance/spark?symbols=${codificar(pedidos.joinToString(","))}&range=1d&interval=1d")["spark"].objeto()?.get("result").lista() ?: throw SinPrecios("precios ilegibles")
        val precios = r.mapNotNull { e ->
            val o = e.objeto(); val m = o?.get("response").lista()?.firstOrNull().objeto()?.get("meta").objeto() ?: return@mapNotNull null
            val (divisa, partes) = moneda(m["currency"].texto()) ?: return@mapNotNull null
            (o?.get("symbol").texto() ?: return@mapNotNull null) to (divisa to (m["regularMarketPrice"].precio() ?: return@mapNotNull null).movePointLeft(partes).toDouble())
        }.toMap()
        val (divisa, precio) = precios[base.simbolo] ?: throw SinPrecios("sin precio")
        val cambio = if (divisa == "EUR") 1.0 else precios["EUR$divisa=X"]?.second ?: throw SinPrecios("sin cambio")
        return otros.map { it.simbolo }.filter { s -> precios[s]?.let { (d, p) -> d == "EUR" && Math.abs(p * cambio / precio - 1) < 0.03 } == true }.toSet()
    }

    private fun grafica(codigo: String, de: LocalDate, a: LocalDate, cada: String): Grafica {
        val url = "$YAHOO/v8/finance/chart/${codificar(codigo)}?period1=${de.atStartOfDay(ZoneOffset.UTC).toEpochSecond()}&period2=${a.atStartOfDay(ZoneOffset.UTC).toEpochSecond()}&interval=$cada"
        return leerGrafica(pedir(url)) ?: throw SinPrecios("precios ilegibles")
    }

    /** El precio y los cierres recientes vienen en la misma respuesta: al día, cada producto cuesta una petición. */
    private fun valor(clave: Clave, desde: LocalDate, guardada: Serie?): Pair<Cotizacion, Serie?> {
        val hoy = Instant.ofEpochMilli(ahora()).atZone(ZoneOffset.UTC).toLocalDate(); val corte = hoy.minusDays(DIARIO)
        val completa = llega(clave, desde, guardada); val quiere = minOf(desde, hoy).minusDays(MARGEN)
        val de = if (completa) minOf(guardada!!.puntos.last().dia, hoy.minusDays(MARGEN)) else quiere
        val g = grafica(clave.codigo, maxOf(de, corte), hoy.plusDays(1), "1d")
        val resumen = Instant.ofEpochMilli(g.momento).atZone(g.zona).toLocalDate()
        // de los fondos, el último valor sale antes en la serie que en el resumen, que se queda un día atrás
        val nuevo = g.puntos.lastOrNull()?.takeIf { it.dia > resumen }; val dia = nuevo?.dia ?: resumen
        val anterior = g.puntos.lastOrNull { it.dia < dia }?.takeIf { it.dia >= dia.minusDays(7) }?.precio
        val cotizacion = Cotizacion(nuevo?.precio ?: g.precio, g.divisa, nuevo?.dia?.atTime(12, 0)?.atZone(g.zona)?.toInstant()?.toEpochMilli() ?: g.momento, anterior)
        // si ahora cotiza en otra moneda, lo guardado no se puede seguir: en la próxima se pide entero
        if (guardada != null && guardada.divisa != g.divisa) synchronized(pedidas) { pedidas.remove(clave) }
        // el de hoy aún se mueve: guardado, se quedaría a medias para siempre
        val recientes = g.puntos.filter { it.dia < hoyEn(g.zona) }
        var antiguos = emptyList<Punto>(); var entera = true
        if (de < corte && g.primero != null && g.primero < corte) {
            // si falla, vale lo reciente y se vuelve a intentar en la próxima
            val largo = siSePuede { grafica(clave.codigo, de, corte.plusDays(7), "1wk") }?.takeIf { it.divisa == g.divisa }
            entera = largo != null; val limite = recientes.firstOrNull()?.dia ?: corte
            // cada barra lleva la fecha del lunes y el cierre del viernes
            antiguos = largo?.puntos.orEmpty().map { it.copy(dia = it.dia.plusDays(4)) }.filter { it.dia < limite }
        }
        if (entera && !completa) anotar(clave, desde)
        return cotizacion to unir(guardada, g.divisa, antiguos + recientes, hoy)
    }

    // --- CoinGecko

    private fun enGecko(texto: String): List<Pair<Hallazgo, Long>> {
        val coins = pedir("$GECKO/search?query=${codificar(texto)}")["coins"].lista() ?: throw SinPrecios("búsqueda ilegible")
        val todas = coins.mapNotNull { e ->
            val o = e.objeto() ?: return@mapNotNull null; val id = o["id"].texto()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            Hallazgo(o["name"].texto() ?: id, Clase.CRIPTO, Clave(Fuente.COINGECKO, id), o["symbol"].texto()?.uppercase()) to (o["market_cap_rank"].entero() ?: Long.MAX_VALUE)
        }.sortedBy { it.second }
        // «ada» también está dentro de «tradable»: tiene que empezar palabra
        val palabra = Regex("(?<![\\p{L}\\p{N}])" + Regex.escape(texto), RegexOption.IGNORE_CASE)
        val buenas = todas.filter { (h, puesto) -> puesto <= PUESTO_RAZONABLE && (palabra.containsMatchIn(h.nombre) || h.sigla.orEmpty().startsWith(texto, true)) }.take(4)
        val justa = { h: Hallazgo -> h.sigla.equals(texto, true) || h.nombre.equals(texto, true) }
        // una poco conocida solo entra si se ha escrito su sigla y no hay otra mejor que se llame así
        return if (buenas.any { justa(it.first) }) buenas else buenas.take(3) + listOfNotNull(todas.firstOrNull { it.first.sigla.equals(texto, true) })
    }

    private fun preciosCripto(claves: Set<Clave>): Map<Clave, Cotizacion> {
        // sin precision=full redondea las de precio minúsculo a dos o tres cifras
        val o = pedir("$GECKO/simple/price?ids=${codificar(claves.joinToString(",") { it.codigo })}&vs_currencies=eur&include_24hr_change=true&include_last_updated_at=true&precision=full")
        return claves.mapNotNull { clave ->
            val c = o[clave.codigo].objeto() ?: return@mapNotNull null; val precio = c["eur"].precio() ?: return@mapNotNull null
            val momento = c["last_updated_at"].entero()?.takeIf { it > 0 }?.times(1000) ?: return@mapNotNull null
            val parte = c["eur_24h_change"].decimal()?.movePointLeft(2)?.add(BigDecimal.ONE)?.takeIf { it.signum() > 0 }
            clave to Cotizacion(precio, "EUR", momento, parte?.let { precio.divide(it, REDONDEO) })
        }.toMap()
    }

    /** null: la que hay ya está completa. */
    private fun historiaCripto(clave: Clave, desde: LocalDate, guardada: Serie?): Serie? {
        val hoy = hoyEn(ZoneOffset.UTC); val completa = llega(clave, desde, guardada)
        if (completa && guardada!!.puntos.last().dia >= hoy.minusDays(1)) return null
        val de = if (completa) guardada!!.puntos.last().dia else minOf(desde, hoy).minusDays(MARGEN)
        val dias = (hoy.toEpochDay() - de.toEpochDay() + 1).coerceIn(2, TOPE_CRIPTO)
        val prices = pedir("$GECKO/coins/${codificar(clave.codigo)}/market_chart?vs_currency=eur&days=$dias&interval=daily")["prices"].lista() ?: throw SinPrecios("precios ilegibles")
        // la marca de medianoche es el cierre del día que acaba
        val puntos = prices.mapNotNull { e -> val p = e.lista(); val t = p?.getOrNull(0).entero() ?: return@mapNotNull null; punto(t - 1, ZoneOffset.UTC, p?.getOrNull(1)) }.filter { it.dia < hoy }
        if (!completa) anotar(clave, desde)
        return unir(guardada, "EUR", puntos, hoy)
    }

    // --- Series

    private fun hoyEn(zona: ZoneId): LocalDate = Instant.ofEpochMilli(ahora()).atZone(zona).toLocalDate()
    private fun anotar(clave: Clave, desde: LocalDate) = synchronized(pedidas) { pedidas[clave] = minOf(desde, pedidas[clave] ?: desde) }
    /** Empieza a tiempo, o ya se pidió y la fuente no tiene más. */
    private fun llega(clave: Clave, desde: LocalDate, s: Serie?): Boolean =
        s != null && s.puntos.isNotEmpty() && (s.puntos.first().dia <= desde || synchronized(pedidas) { pedidas[clave]?.let { it <= desde } == true })

    /** Añade lo nuevo a lo que hubiera. De lo de hace más de dos años basta un punto por semana. */
    private fun unir(guardada: Serie?, divisa: String, nuevos: List<Punto>, hoy: LocalDate): Serie? {
        val dias = TreeMap<LocalDate, BigDecimal>()
        if (guardada?.divisa == divisa) guardada.puntos.associateTo(dias) { it.dia to it.precio }
        nuevos.associateTo(dias) { it.dia to it.precio }
        if (dias.isEmpty()) return null
        val corte = hoy.minusDays(CON_DETALLE); val (lejos, cerca) = dias.map { Punto(it.key, it.value) }.partition { it.dia < corte }
        // el día 0 fue jueves: sumando 3 las semanas van de lunes a domingo
        return Serie(divisa, lejos.groupBy { Math.floorDiv(it.dia.toEpochDay() + 3, 7L) }.map { it.value.last() } + cerca)
    }
}
/** Ya toca volver a preguntar. */
fun caducado(m: Mercado, ahora: Long): Boolean = ahora - m.consultado !in 0..RATO

/** Dos letras de país, nueve caracteres y el dígito de control. */
internal fun esIsin(t: String): Boolean {
    if (!Regex("[A-Z]{2}[A-Z0-9]{9}[0-9]").matches(t)) return false
    val cifras = t.map { Character.digit(it, 36) }.joinToString("")
    return cifras.reversed().mapIndexed { i, c -> val n = (c - '0') * (1 + i % 2); n / 10 + n % 10 }.sum() % 10 == 0
}

/** La fuente pide que se pare un rato. */
private class Freno : SinPrecios("demasiadas peticiones")
/** No ha llegado respuesta. */
private class Muda(causa: Throwable) : SinPrecios("sin respuesta", causa)

/** Un producto tal como lo da Yahoo. */
private data class Valor(val simbolo: String, val clase: Clase, val largo: String?, val corto: String?, val bolsa: String?) {
    private val sufijo get() = simbolo.substringAfterLast('.', "")
    /** Por la bolsa: la búsqueda no dice la moneda. */
    val enEuros get() = sufijo in EN_EUROS
    fun hallazgo(isin: String? = null) = Hallazgo(largo ?: corto ?: simbolo, clase, Clave(Fuente.YAHOO, simbolo), simbolo.substringBeforeLast('.').takeUnless { SIN_SIGLA.matches(it) }, isin, BOLSAS[sufijo] ?: bolsa)
}
private val BOLSAS = mapOf(
    "AS" to "Ámsterdam", "DE" to "Xetra", "MI" to "Milán", "PA" to "París", "MC" to "Madrid", "BR" to "Bruselas", "LS" to "Lisboa", "VI" to "Viena", "IR" to "Dublín", "HE" to "Helsinki",
    "F" to "Fráncfort", "SG" to "Stuttgart", "MU" to "Múnich", "DU" to "Düsseldorf", "HM" to "Hamburgo", "BE" to "Berlín", "HA" to "Hannover", "L" to "Londres", "SW" to "Suiza",
)
private val EN_EUROS = BOLSAS.keys - setOf("L", "SW")
/** Plataformas que repiten lo de las bolsas, sin nombre completo. */
private val REPETIDAS = setOf("XC", "XD", "AQ")
/** Códigos internos (0P0001CLDK) o el propio ISIN: no son una sigla que nadie reconozca. */
private val SIN_SIGLA = Regex("0P[0-9A-Z]{8}|[A-Z]{2}[A-Z0-9]{9}[0-9]")
private val CLASES = mapOf("MUTUALFUND" to Clase.FONDO, "ETF" to Clase.ETF, "EQUITY" to Clase.ACCION)

private fun leerValor(o: JsonObject?): Valor? {
    val simbolo = o?.get("symbol").texto()?.takeIf { it.isNotBlank() } ?: return null; val clase = CLASES[o?.get("quoteType").texto()?.uppercase()] ?: return null
    if (simbolo.substringAfterLast('.', "") in REPETIDAS) return null
    fun nombre(clave: String) = o?.get(clave).texto()?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }
    return Valor(simbolo, clase, nombre("longname")?.let { nombreEntero(it, clase) }, nombre("shortname")?.let { nombreEntero(it, clase) }, nombre("exchDisp"))
}
/** El orden de Yahoo, pero de lo que se llama igual, primero lo que cotiza en euros. Las acciones no: Apple es antes la de Nueva York. */
private fun ordenar(valores: List<Valor>) = valores.groupBy { it.largo ?: it.simbolo }.values.flatMap { g -> if (g[0].clase == Clase.ACCION) g else g.sortedBy { !it.enEuros } }

/** `primero`: el primer día que cotizó, si lo dice. `puntos`: por día de la bolsa, también el de hoy. */
private class Grafica(val divisa: String, val precio: BigDecimal, val momento: Long, val zona: ZoneId, val primero: LocalDate?, val puntos: List<Punto>)
private fun leerGrafica(o: JsonObject): Grafica? {
    val r = o["chart"].objeto()?.get("result").lista()?.firstOrNull().objeto() ?: return null; val m = r["meta"].objeto() ?: return null
    val (divisa, partes) = moneda(m["currency"].texto()) ?: return null
    val zona = runCatching { ZoneId.of(m["exchangeTimezoneName"].texto()!!) }.getOrNull() ?: return null
    val precio = m["regularMarketPrice"].precio()?.movePointLeft(partes) ?: return null; val momento = m["regularMarketTime"].entero()?.takeIf { it > 0 } ?: return null
    val tiempos = r["timestamp"].lista().orEmpty(); val cierres = r["indicators"].objeto()?.get("quote").lista()?.firstOrNull().objeto()?.get("close").lista().orEmpty()
    // si no hay tantos precios como días, no se sabe cuál es de cuál
    val puntos = if (tiempos.size != cierres.size) emptyList() else tiempos.zip(cierres).mapNotNull { (t, c) -> t.entero()?.let { punto(it * 1000, zona, c, partes) } }
    return Grafica(divisa, precio, momento * 1000, zona, m["firstTradeDate"].entero()?.let { Instant.ofEpochSecond(it).atZone(zona).toLocalDate() }, puntos.associateBy { it.dia }.values.sortedBy { it.dia })
}
private fun punto(ms: Long, zona: ZoneId, precio: JsonElement?, partes: Int = 0): Punto? {
    val p = precio.precio()?.sinRuido()?.movePointLeft(partes)?.takeIf { it.signum() > 0 } ?: return null
    return Punto(Instant.ofEpochMilli(ms).atZone(zona).toLocalDate(), p.sinCeros())
}
/** Los cierres de Yahoo son Float escritos como Double: 342.42999267578125 es 342,43. Lo demás, a 8 cifras. */
private fun BigDecimal.sinRuido(): BigDecimal { val f = toFloat(); return if (f > 0 && f.isFinite() && f.toDouble() == toDouble()) BigDecimal(f.toString()) else round(REDONDEO) }
/** La moneda y cuántos decimales hay que correr: Londres cotiza en peniques, Johannesburgo en céntimos y Tel Aviv en agorot. */
private fun moneda(t: String?): Pair<String, Int>? = when (t) { "GBp", "GBX" -> "GBP" to 2; "ZAc" -> "ZAR" to 2; "ILA" -> "ILS" to 2; else -> t?.takeIf { Regex("[A-Z]{3}").matches(it) }?.let { it to 0 } }

/** Del texto del número, sin pasar por Double. Fuera de estos tamaños no es un precio, y escribirlo entero podría agotar la memoria. */
private fun JsonElement?.decimal(): BigDecimal? = (this as? JsonPrimitive)?.takeIf { !it.isString && it.content.length <= 60 }?.content?.toBigDecimalOrNull()?.takeIf { it.scale() in -20..50 }
private fun JsonElement?.precio() = decimal()?.takeIf { it.signum() > 0 }?.sinCeros()
private fun BigDecimal.sinCeros(): BigDecimal = stripTrailingZeros().let { if (it.scale() < 0) it.setScale(0) else it }

private fun codificar(t: String) = URLEncoder.encode(t, "UTF-8").replace("+", "%20")

private val turnos = HashMap<String, Long>()
/** Deja un hueco entre peticiones a la misma fuente; CoinGecko admite muy pocas por minuto. */
private fun esperarTurno(servidor: String) {
    val hueco = if ("coingecko" in servidor) 1_500L else 150L
    val falta = synchronized(turnos) { val t = System.nanoTime() / 1_000_000; val mio = maxOf(t, turnos[servidor] ?: t); turnos[servidor] = mio + hueco; mio - t }
    if (falta > 0) Thread.sleep(falta)
}
private fun pedirWeb(direccion: String): Consulta {
    val url = URL(direccion); require(url.protocol == "https"); esperarTurno(url.host)
    val c = url.openConnection() as HttpURLConnection
    try {
        c.connectTimeout = 10_000; c.readTimeout = 10_000; c.useCaches = false
        // una redirección llevaría lo buscado a otro sitio
        c.instanceFollowRedirects = false
        // solo el nombre de la app: el que pone Android dice el modelo del móvil, y Yahoo lo rechaza
        c.setRequestProperty("User-Agent", "Caudal/3.0"); c.setRequestProperty("Accept", "application/json")
        val codigo = c.responseCode
        return Consulta(codigo, if (codigo == 200) c.inputStream.bufferedReader().use { it.readText() } else "")
    } finally { c.disconnect() }
}
