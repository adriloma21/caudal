package com.suscripciones.calendario.pantallas.patrimonio

import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.Hallazgo

/** Se distinguen del blanco y del casi negro, así que valen para los dos temas. */
internal val NUMEROS_VARIADOS = longArrayOf(
    0xFFE5484D, 0xFFC2410C, 0xFFB7791F, 0xFF4D7C0F, 0xFF2F9E44, 0xFF0F8A7E, 0xFF0E87B5, 0xFF1C7ED6,
    0xFF4C6EF5, 0xFF7950F2, 0xFFAE3EC9, 0xFFD6336C, 0xFF8D6E63, 0xFF5B7083, 0xFFD9480F, 0xFF087F5B,
)
/** Las criptos que todo el mundo reconoce por su color, por su nombre en CoinGecko y por su sigla. Algún tono se ha movido para que se vea en los dos temas. */
internal val CONOCIDAS = listOf(
    Triple("bitcoin", "BTC", 0xFFF7931A), Triple("ethereum", "ETH", 0xFF627EEA), Triple("solana", "SOL", 0xFF9945FF), Triple("ripple", "XRP", 0xFF0085C0), Triple("cardano", "ADA", 0xFF1F5FE0),
    Triple("dogecoin", "DOGE", 0xFFB8982A), Triple("polkadot", "DOT", 0xFFE6007A), Triple("binancecoin", "BNB", 0xFFD0940A), Triple("tether", "USDT", 0xFF26A17B), Triple("usd-coin", "USDC", 0xFF2775CA),
    Triple("avalanche-2", "AVAX", 0xFFE84142), Triple("chainlink", "LINK", 0xFF2A5ADA), Triple("litecoin", "LTC", 0xFF4A6FA5), Triple("tron", "TRX", 0xFFEF0027), Triple("polygon-ecosystem-token", "POL", 0xFF8247E5),
    Triple("monero", "XMR", 0xFFF26822), Triple("uniswap", "UNI", 0xFFFF007A), Triple("shiba-inu", "SHIB", 0xFFF08C00), Triple("the-open-network", "TON", 0xFF0098EA), Triple("sui", "SUI", 0xFF4DA2FF),
)

/** El color de una inversión, igual en los dos temas. Si no se conoce su logo, sale de su código, así que es el mismo al buscarla que ya apuntada. */
fun colorNumero(a: Activo): Long = logoDe(a)?.color ?: colorNumero(a.clase, a.codigo, a.sigla, a.id)
internal fun colorNumero(h: Hallazgo): Long = logoDe(h)?.color ?: colorNumero(h.clase, h.clave.codigo, h.sigla, h.nombre)
private fun colorNumero(clase: Clase, codigo: String?, sigla: String?, id: String): Long {
    if (clase == Clase.CRIPTO) CONOCIDAS.find { if (codigo != null) it.first == codigo else it.second == sigla?.uppercase() }?.let { return it.third }
    // el producto reparte bien los textos que se parecen; el hash de un texto es siempre el mismo
    return NUMEROS_VARIADOS[((codigo ?: id).hashCode() * -1640531527 ushr 16) % NUMEROS_VARIADOS.size]
}

/** Lo que hace de logo: la sigla sin la bolsa, o las iniciales si no hay o es un código de los que nadie lee. */
fun selloDe(sigla: String?, nombre: String): String {
    sigla?.substringBefore('.')?.trim()?.uppercase()?.takeIf { it.length in 1..5 }?.let { return it }
    val palabras = nombre.split(' ', '-', '/', '.').filter { p -> p.firstOrNull()?.isLetterOrDigit() == true }
    return palabras.filter { it.length > 2 || it.first().isUpperCase() }.ifEmpty { palabras }.take(2).joinToString("") { it.take(1).uppercase() }.ifEmpty { "?" }
}

/**
 * Los logos, que pertenecen a sus marcas. Bitcoin, Ethereum y Solana, de Simple Icons; iShares y Vanguard, de Wikimedia:
 * de iShares la palabra, y de Vanguard su V, porque entera no se lee en pequeño. `ocupa`: cuánto llena de su hueco.
 */
internal enum class Logotipo(val color: Long, val ocupa: Float, val trazo: String) {
    // el negro de iShares no se vería en el tema oscuro: va en negro sobre su amarillo, algo más oscuro para que se vea en el claro
    ISHARES(0xFFD9A200, 1f, "M0.832 12.082V 1.06 H 14.499 V 12.082 ZM0.832 62.104V 16.931 H 14.499 v 45.156 zM243.983 43.104h -30.685 c 0.564,4.799 4.055,8.478 10.781,8.478 4.113,0.112 8.083,-1.55 10.939,-4.578 l 8.177,8.546 c -4.196,4.833 -10.848,7.775 -19.075,7.775 -15.666,0 -24.88,-9.233 -24.88,-24.112 0,-13.743 8.89,-23.739 22.972,-23.739 14.082,0 22.268,8.775 22.268,21.857 0.044,1.937 -0.123,3.874 -0.498,5.774 zM230.872 34.456c -0.307,-4.689 -3.359,-8.029 -8.608,-8.029 -5.25,0 -8.293,3.307 -8.94,8.029 zM267.246 63.282c -6.751,0 -15.003,-1.806 -21.098,-7.741 l 7.796,-8.563 c 3.597,3.453 8.336,5.39 13.269,5.426 4.76,0 6.834,-1.263 6.834,-3.196 0,-1.467 -1.037,-2.298 -3.641,-3.095 -2.272,-0.695 -5.855,-1.306 -8.874,-2.213 -6.56,-1.958 -13.079,-4.748 -13.079,-14.218 -0.017,-8.767 6.983,-14.142 18.668,-14.142 6.469,0 13.767,1.348 19.904,6.91 l -7.879,8.351 c -3.442,-3.391 -8.244,-4.612 -12.133,-4.612 -3.516,0 -5.465,1.263 -5.465,3.018 0,1.458 1.037,2.315 3.691,3.196 2.306,0.755 6.12,1.492 9.123,2.365 6.295,1.814 12.813,4.553 12.813,13.565 0.033,10.081 -8.302,14.956 -19.929,14.956 zM56.795 18.703c -3.464,-4.122 -8.57,-6.417 -13.883,-6.24 -5.764,0 -8.774,2.12 -8.774,5.138 0,4.087 4.553,5.502 13.269,8.004 9.57,2.755 20.443,5.867 20.443,18.763 0,12.896 -10.483,18.856 -23.744,18.856 -11.188,0 -20.319,-3.264 -26.19,-11.369 l 10.201,-8.648 c 3.89,5.35 9.803,7.529 15.824,7.529 7.157,0 9.77,-2.543 9.77,-5.299 0,-4.002 -4.147,-4.977 -14.19,-7.834 C 29.187,34.659 20.214,30.59 20.214,18.101 20.214,7.139 28.996,0 43.36,0 52.483,0 60.851,2.476 66.888,10.174 ZM194.066 16.066c 2.611,-0.105 5.133,0.975 6.892,2.95 l -5.482,11.785 c -1.362,-1.044 -3.025,-1.593 -4.727,-1.56 -3.483,0 -6.469,3.069 -6.469,8.648 v 24.197 h -13.783 v -45.156 h 13.551 v 6.333 c 2.422,-4.332 5.515,-7.198 10.018,-7.198 zM114.45 31.65v 30.437 h -13.609 v -25.52 c 0,-4.9 -2.571,-7.902 -7.116,-7.902 -4.545,0 -7.638,2.891 -7.638,8.071 V 62.087 H 72.453 V 1.043 H 86.087 V 23.002 c 3.19,-4.435 8.274,-7.029 13.659,-6.969 8.318,0 14.704,5.562 14.704,15.617 zM166.043 51.616v 9.572 c -2.552,0.999 -5.262,1.505 -7.995,1.492 -3.757,0 -7.53,-1.204 -9.297,-5.655 -2.952,3.391 -8.467,5.994 -14.721,5.994 -9.123,0 -14.986,-4.765 -14.986,-13.837 0,-8.877 7.033,-14.184 17.897,-14.184 3.607,0.006 7.199,0.462 10.698,1.357 v -1.475 c 0,-5.087 -2.869,-8.088 -8.816,-8.088 -4.009,0.123 -7.847,1.687 -10.839,4.417 l -7.464,-8.648 c 4.454,-4.12 11.685,-7.19 20.028,-7.19 12.855,0 20.617,6.325 20.617,18.169 v 15.821 c 0,1.696 0.829,2.543 2.629,2.543 0.766,-0.003 1.529,-0.1 2.272,-0.288 zM147.648 43.875c -2.497,-0.633 -5.057,-0.971 -7.63,-1.009 -4.694,0 -7.016,2.357 -7.016,5.587 0,3.061 2.057,5.274 6.27,5.274 4.462,0 8.376,-2.73 8.376,-6.867 z"),
    VANGUARD(0xFFC20029, .8f, "M0.018 0.275V.072h6.73l4.83 14.103L15.15 2.86s.73-1.904-1.224-2.658V.04h5.391l-6.812 19.942-2.835-1.093s-2.296-.678-3.518-4.122L1.72 2.53S1.162.553.018.275z"),
    BITCOIN(0xFFF7931A, .86f, "M17.288 10.291c.24-1.59-.974-2.45-2.64-3.03l.54-2.153-1.315-.33-.525 2.107c-.345-.087-.705-.167-1.064-.25l.526-2.127-1.32-.33-.54 2.165c-.285-.067-.565-.132-.84-.2l-1.815-.45-.35 1.407s.975.225.955.236c.535.136.63.486.615.766l-1.477 5.92c-.075.166-.24.406-.614.314.015.02-.96-.24-.96-.24l-.66 1.51 1.71.426.93.242-.54 2.19 1.32.327.54-2.17c.36.1.705.19 1.05.273l-.51 2.154 1.32.33.545-2.19c2.24.427 3.93.257 4.64-1.774.57-1.637-.03-2.58-1.217-3.196.854-.193 1.5-.76 1.68-1.93h.01zM14.278 14.511c-.404 1.64-3.157.75-4.05.53l.72-2.9c.896.23 3.757.67 3.33 2.37zM14.688 10.271c-.37 1.49-2.662.735-3.405.55l.654-2.64c.744.18 3.137.524 2.75 2.084v.006z"),
    ETHEREUM(0xFF627EEA, .86f, "M11.944 17.97L4.58 13.62 11.943 24l7.37-10.38-7.372 4.35h.003zM12.056 0L4.69 12.223l7.365 4.354 7.365-4.35L12.056 0z"),
    SOLANA(0xFF9945FF, .8f, "m23.8764 18.0313-3.962 4.1393a.9201.9201 0 0 1-.306.2106.9407.9407 0 0 1-.367.0742H.4599a.4689.4689 0 0 1-.2522-.0733.4513.4513 0 0 1-.1696-.1962.4375.4375 0 0 1-.0314-.2545.4438.4438 0 0 1 .117-.2298l3.9649-4.1393a.92.92 0 0 1 .3052-.2102.9407.9407 0 0 1 .3658-.0746H23.54a.4692.4692 0 0 1 .2523.0734.4531.4531 0 0 1 .1697.196.438.438 0 0 1 .0313.2547.4442.4442 0 0 1-.1169.2297zm-3.962-8.3355a.9202.9202 0 0 0-.306-.2106.941.941 0 0 0-.367-.0742H.4599a.4687.4687 0 0 0-.2522.0734.4513.4513 0 0 0-.1696.1961.4376.4376 0 0 0-.0314.2546.444.444 0 0 0 .117.2297l3.9649 4.1394a.9204.9204 0 0 0 .3052.2102c.1154.049.24.0744.3658.0746H23.54a.469.469 0 0 0 .2523-.0734.453.453 0 0 0 .1697-.1961.4382.4382 0 0 0 .0313-.2546.4444.4444 0 0 0-.1169-.2297zM.46 6.7225h18.7815a.9411.9411 0 0 0 .367-.0742.9202.9202 0 0 0 .306-.2106l3.962-4.1394a.4442.4442 0 0 0 .117-.2297.4378.4378 0 0 0-.0314-.2546.453.453 0 0 0-.1697-.196.469.469 0 0 0-.2523-.0734H4.7596a.941.941 0 0 0-.3658.0745.9203.9203 0 0 0-.3052.2102L.1246 5.9687a.4438.4438 0 0 0-.1169.2295.4375.4375 0 0 0 .0312.2544.4512.4512 0 0 0 .1692.196.4689.4689 0 0 0 .2518.0739z");
}
private val GESTORAS = listOf(Regex("\\bishares\\b", RegexOption.IGNORE_CASE) to Logotipo.ISHARES, Regex("\\bvanguard\\b", RegexOption.IGNORE_CASE) to Logotipo.VANGUARD)
private val CRIPTOS = listOf(Triple("bitcoin", "BTC", Logotipo.BITCOIN), Triple("ethereum", "ETH", Logotipo.ETHEREUM), Triple("solana", "SOL", Logotipo.SOLANA))

internal fun logoDe(a: Activo): Logotipo? = logoDe(a.clase, a.codigo, a.sigla, a.nombre)
internal fun logoDe(h: Hallazgo): Logotipo? = logoDe(h.clase, h.clave.codigo, h.sigla, h.nombre)
/** null: no se conoce, y hace de logo la sigla. */
private fun logoDe(clase: Clase, codigo: String?, sigla: String?, nombre: String): Logotipo? = when (clase) {
    Clase.CRIPTO -> CRIPTOS.find { if (codigo != null) it.first == codigo else it.second == sigla?.uppercase() || it.first == nombre.trim().lowercase() }?.third
    // las acciones son de otras empresas, aunque se llamen parecido
    Clase.ACCION -> null
    else -> GESTORAS.find { it.first.containsMatchIn(nombre) }?.second
}
