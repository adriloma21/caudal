package com.suscripciones.calendario.pantallas.patrimonio

import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.Hallazgo

/** Se distinguen del blanco y del casi negro, así que valen para los dos temas. */
internal val VARIADOS = longArrayOf(
    0xFFE5484D, 0xFFC2410C, 0xFFB7791F, 0xFF4D7C0F, 0xFF2F9E44, 0xFF0F8A7E, 0xFF0E87B5, 0xFF1C7ED6,
    0xFF4C6EF5, 0xFF7950F2, 0xFFAE3EC9, 0xFFD6336C, 0xFF8D6E63, 0xFF5B7083, 0xFFD9480F, 0xFF087F5B,
).map { Color(it) }
/** Las criptos que todo el mundo reconoce por su color, por su nombre en CoinGecko y por su sigla. Algún tono se ha movido para que se vea en los dos temas. */
internal val CONOCIDAS = listOf(
    Triple("bitcoin", "BTC", 0xFFF7931A), Triple("ethereum", "ETH", 0xFF627EEA), Triple("solana", "SOL", 0xFF9945FF), Triple("ripple", "XRP", 0xFF0085C0), Triple("cardano", "ADA", 0xFF1F5FE0),
    Triple("dogecoin", "DOGE", 0xFFB8982A), Triple("polkadot", "DOT", 0xFFE6007A), Triple("binancecoin", "BNB", 0xFFD0940A), Triple("tether", "USDT", 0xFF26A17B), Triple("usd-coin", "USDC", 0xFF2775CA),
    Triple("avalanche-2", "AVAX", 0xFFE84142), Triple("chainlink", "LINK", 0xFF2A5ADA), Triple("litecoin", "LTC", 0xFF4A6FA5), Triple("tron", "TRX", 0xFFEF0027), Triple("polygon-ecosystem-token", "POL", 0xFF8247E5),
    Triple("monero", "XMR", 0xFFF26822), Triple("uniswap", "UNI", 0xFFFF007A), Triple("shiba-inu", "SHIB", 0xFFF08C00), Triple("the-open-network", "TON", 0xFF0098EA), Triple("sui", "SUI", 0xFF4DA2FF),
)

/** El color de una inversión, igual en los dos temas; encima, `tintaSobre`. Si no se conoce su logo, sale de su código, así que es el mismo al buscarla que ya apuntada. */
fun colorDe(a: Activo): Color = logoDe(a)?.let { Color(it.color) } ?: colorDe(a.clase, a.codigo, a.sigla, a.id)
internal fun colorDe(h: Hallazgo): Color = logoDe(h)?.let { Color(it.color) } ?: colorDe(h.clase, h.clave.codigo, h.sigla, h.nombre)
private fun colorDe(clase: Clase, codigo: String?, sigla: String?, id: String): Color {
    if (clase == Clase.CRIPTO) CONOCIDAS.find { if (codigo != null) it.first == codigo else it.second == sigla?.uppercase() }?.let { return Color(it.third) }
    // el producto reparte bien los textos que se parecen; el hash de un texto es siempre el mismo
    return VARIADOS[((codigo ?: id).hashCode() * -1640531527 ushr 16) % VARIADOS.size]
}

/** Lo que hace de logo: la sigla sin la bolsa, o las iniciales si no hay o es un código de los que nadie lee. */
fun selloDe(sigla: String?, nombre: String): String {
    sigla?.substringBefore('.')?.trim()?.uppercase()?.takeIf { it.length in 1..5 }?.let { return it }
    val palabras = nombre.split(' ', '-', '/', '.').filter { p -> p.firstOrNull()?.isLetterOrDigit() == true }
    return palabras.filter { it.length > 2 || it.first().isUpperCase() }.ifEmpty { palabras }.take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "?" }
}
