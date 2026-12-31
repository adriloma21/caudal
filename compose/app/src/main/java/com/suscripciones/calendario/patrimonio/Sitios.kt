package com.suscripciones.calendario.patrimonio

enum class ClaseDeSitio(val clave: String, val nombre: String, val otro: String) { EXCHANGE("exchange", "Exchange", "Otro exchange"), WALLET("wallet", "Cold wallet", "Otra cold wallet") }

/** Dónde se suelen tener las criptos. La clave se guarda con cada operación: no se puede cambiar. */
enum class Sitio(val clave: String, val nombre: String, val clase: ClaseDeSitio) {
    BITVAVO("bitvavo", "Bitvavo", ClaseDeSitio.EXCHANGE), BINANCE("binance", "Binance", ClaseDeSitio.EXCHANGE), BIT2ME("bit2me", "Bit2Me", ClaseDeSitio.EXCHANGE),
    BITPANDA("bitpanda", "Bitpanda", ClaseDeSitio.EXCHANGE), BYBIT("bybit", "Bybit", ClaseDeSitio.EXCHANGE), COINBASE("coinbase", "Coinbase", ClaseDeSitio.EXCHANGE),
    CRYPTOCOM("cryptocom", "Crypto.com", ClaseDeSitio.EXCHANGE), ETORO("etoro", "eToro", ClaseDeSitio.EXCHANGE), KRAKEN("kraken", "Kraken", ClaseDeSitio.EXCHANGE),
    KUCOIN("kucoin", "KuCoin", ClaseDeSitio.EXCHANGE), OKX("okx", "OKX", ClaseDeSitio.EXCHANGE), REVOLUT("revolut", "Revolut", ClaseDeSitio.EXCHANGE), TRADE("trade", "Trade Republic", ClaseDeSitio.EXCHANGE),
    LEDGER("ledger", "Ledger", ClaseDeSitio.WALLET), TREZOR("trezor", "Trezor", ClaseDeSitio.WALLET), TANGEM("tangem", "Tangem", ClaseDeSitio.WALLET), BITBOX("bitbox", "BitBox", ClaseDeSitio.WALLET),
    COLDCARD("coldcard", "Coldcard", ClaseDeSitio.WALLET), ELLIPAL("ellipal", "ELLIPAL", ClaseDeSitio.WALLET), KEYSTONE("keystone", "Keystone", ClaseDeSitio.WALLET), SAFEPAL("safepal", "SafePal", ClaseDeSitio.WALLET),
}
private fun sitioDe(clave: String) = Sitio.entries.find { it.clave == clave }
/** null: es de una lista más nueva que esta. */
fun claseDe(l: Lugar): ClaseDeSitio? = sitioDe(l.clave)?.clase ?: ClaseDeSitio.entries.find { it.clave == l.clave }
fun nombreDe(l: Lugar): String = l.nombre ?: sitioDe(l.clave)?.nombre ?: claseDe(l)?.otro ?: "Otro sitio"

/** Lo elegido al apuntar. `clase` null: sin indicar. `cual`: la clave, o la de la clase si es otro, y entonces vale `nombre`. */
data class SitioEscrito(val clase: ClaseDeSitio? = null, val cual: String? = null, val nombre: String = "", /** El guardado, por si no está en esta lista. */ val era: Lugar? = null) : java.io.Serializable {
    val esOtro get() = clase != null && cual == clase.clave
    val fallo get() = if (clase == null) null else if (cual == null) (if (clase == ClaseDeSitio.WALLET) "Elige en qué wallet" else "Elige en qué exchange") else if (esOtro && nombre.isBlank()) "Ponle un nombre" else null
    val lugar: Lugar? get() = if (clase == null) era else if (cual == null) null else Lugar(cual, nombre.trim().takeIf { esOtro })
}
fun escritoDe(l: Lugar?): SitioEscrito = if (l == null) SitioEscrito() else claseDe(l)?.let { SitioEscrito(it, l.clave, l.nombre.orEmpty()) } ?: SitioEscrito(era = l)

/** El que se propone: para vender, donde más hay de esa; para lo demás, el último que se usó. */
fun lugarProbable(p: Patrimonio, a: Activo?, tipo: Movimiento): Lugar? =
    if (tipo == Movimiento.VENTA) a?.let { porLugar(it).partes.firstOrNull()?.first }
    else (a?.operaciones?.takeIf { l -> l.any { it.lugar != null } } ?: p.activos.flatMap { it.operaciones }).filter { it.lugar != null && it.tipo.suma }.maxByOrNull { it.dia }?.lugar
