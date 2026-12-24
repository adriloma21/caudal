package com.suscripciones.calendario.patrimonio

/** Cómo abrevia Yahoo los nombres de los fondos para que quepan. */
private val ENTERAS = mapOf(
    "Glb" to "Global", "Glbl" to "Global", "Em" to "Emerging", "Emerg" to "Emerging", "Mkts" to "Markets", "Mkt" to "Market", "EmergMkts" to "Emerging Markets", "Dev" to "Developed", "Wld" to "World",
    "Jpn" to "Japan", "Eurp" to "Europe", "Euroz" to "Eurozone", "€pean" to "European", "€z" to "Eurozone", "Pac" to "Pacific",
    "Stk" to "Stock", "Stks" to "Stocks", "Eq" to "Equity", "Idx" to "Index", "Indx" to "Index", "Small-Cp" to "Small-Cap", "Mid-Cp" to "Mid-Cap", "BrdTrnstn" to "Broad Transition",
    "Bd" to "Bond", "Bds" to "Bonds", "Govt" to "Government", "Gov" to "Government", "Trs" to "Treasury", "Invm" to "Investment", "Grd" to "Grade", "IG" to "Investment Grade", "Crdt" to "Credit", "Corp" to "Corporate", "InfLnk" to "Inflation-Linked", "Yr" to "Year",
    "Inv" to "Investor", "Instl" to "Institutional",
)
/** Tras la moneda, qué clase de participación es: ahí «€» es la moneda y no parte del nombre. */
private val PARTICIPACION = setOf("Acc", "Inc", "Dis", "Dist")

/** «Vanguard Em Mkts Stk Idx € Acc» → «Vanguard Emerging Markets Stock Index EUR Acc». Solo fondos y ETF: en una empresa, «Inv» puede ser su nombre. */
internal fun nombreEntero(nombre: String, clase: Clase): String {
    if (clase != Clase.FONDO && clase != Clase.ETF) return nombre
    val palabras = nombre.split(' ')
    return palabras.mapIndexed { i, p ->
        val moneda = i == palabras.lastIndex || palabras[i + 1] in PARTICIPACION
        when { p == "€" -> if (moneda) "EUR" else "Euro"; p == "$" -> "USD"; p == "H" && i > 0 && palabras[i - 1] in setOf("EUR", "€") -> "Hedged"; else -> ENTERAS[p] ?: p }
    }.joinToString(" ")
}
