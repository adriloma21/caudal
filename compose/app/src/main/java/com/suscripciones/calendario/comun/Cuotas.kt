package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.AlAno
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.alAno
import com.suscripciones.calendario.cobros.bajas
import com.suscripciones.calendario.cobros.coste
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.enDivisa
import com.suscripciones.calendario.cobros.enPrueba
import com.suscripciones.calendario.cobros.estadisticasDe
import com.suscripciones.calendario.cobros.fichaDe
import com.suscripciones.calendario.cobros.filaDe
import com.suscripciones.calendario.cobros.gastoMensual
import com.suscripciones.calendario.cobros.largo
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.cobros.lineasDeCambios
import com.suscripciones.calendario.cobros.loPagadoDe
import com.suscripciones.calendario.cobros.notaDelTope
import com.suscripciones.calendario.cobros.pagadoEn
import com.suscripciones.calendario.cobros.pagoYo
import com.suscripciones.calendario.cobros.porDarDeBaja
import com.suscripciones.calendario.cobros.porRepasar
import com.suscripciones.calendario.cobros.previsionDe
import com.suscripciones.calendario.cobros.repasables
import com.suscripciones.calendario.cobros.salidas
import com.suscripciones.calendario.cobros.textoFrecuencia
import com.suscripciones.calendario.cobros.textoReparto
import com.suscripciones.calendario.cobros.topeEscrito
import com.suscripciones.calendario.ui.*
import kotlin.math.roundToLong

/* Lo que se abre desde Cuotas: el repaso, las tarjetas, las estadísticas y el tope. */

private fun Modelo.verla(sub: Suscripcion) = encima(Abierta.Detalle(sub.id))

/* ── el repaso ── */

/** Una pregunta por suscripción y, al acabar, lo que se ahorra con las bajas. */
@Composable
fun RepasoDeSubs(m: Modelo) = Hito("repaso") {
    val subs = m.datos.subs; val hoy = m.hoy
    // las ya vistas en esta vuelta, contestadas o saltadas
    var vistas by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var otraVez by rememberSaveable { mutableStateOf(false) }
    var noLaUso by rememberSaveable { mutableStateOf<String?>(null) }
    val cola = (if (otraVez) repasables(subs) else porRepasar(subs, hoy)).filter { it.id !in vistas }
    val sub = cola.firstOrNull()
    fun visto(s: Suscripcion) { vistas = vistas + s.id; noLaUso = null }
    fun contestar(s: Suscripcion, usa: Boolean, baja: Boolean = false) { visto(s); m.repasar(s.id, usa, baja) }
    LaunchedEffect(sub == null) { if (sub == null && vistas.isNotEmpty()) m.acabarRepaso() }
    when {
        sub == null -> Resumen(m, vistas.isNotEmpty()) { vistas = emptyList(); otraVez = true }
        noLaUso == sub.id -> {
            Baja(m, sub)
            Apilados {
                Principal("Ya la he dado de baja") { contestar(sub, false, baja = true) }
                BotonAncho("Todavía no") { contestar(sub, false) }
                Enlace("Volver a la pregunta") { noLaUso = null }
            }
        }
        else -> {
            Pista("${vistas.size + 1} de ${vistas.size + cola.size}")
            Pregunta(m, sub)
            Apilados {
                Principal("Sí, la uso") { contestar(sub, true) }
                BotonAncho("No la uso") { noLaUso = sub.id }
                Enlace("No lo sé: pasar a la siguiente") { visto(sub) }
            }
        }
    }
}

/** La suscripción por la que se pregunta, con lo que cuesta al año. */
@Composable
private fun Pregunta(m: Modelo, sub: Suscripcion) {
    val t = sub.tramo
    Bloque {
        Encabezado("¿Sigues usando ${sub.nombre}?", sub)
        Respuesta("${AlAno(listOf(sub to alAno(t).roundToLong())).texto} al año", listOfNotNull("${coste(t)} ${textoFrecuencia(t.cada)}", t.reparto?.let { textoReparto(it, t.divisa) }).joinToString(", "))
        Nota(if (enPrueba(sub, m.hoy)) "Está en prueba hasta el ${largo(t.ancla, m.hoy)}: si la cancelas antes, no pagas nada." else loPagadoDe(sub, m.hoy).total?.let { "Llevas pagados $it." })
    }
}

/** «No la uso»: la baja hay que hacerla en el servicio, y aquí solo se apunta. */
@Composable
private fun Baja(m: Modelo, sub: Suscripcion) {
    Encabezado("Dala de baja en ${sub.nombre}")
    Normal("Caudal no puede hacerlo por ti: no se conecta con ${sub.nombre} ni con ningún servicio. La baja la haces tú en su web o con la empresa, y aquí solo se apunta.")
    Pista(sub.cuenta?.let { "La tienes con la cuenta $it." })
    fichaDe(sub, null, m.hoy).enlace?.let { (texto, web) -> AbrirWeb(texto, web) }
}

/** Lo ahorrado con las bajas y lo que falta por dar de baja. */
@Composable
private fun Resumen(m: Modelo, recienHecho: Boolean, alRepetir: () -> Unit) {
    val subs = m.datos.subs; val hoy = m.hoy; val hechas = bajas(subs); val pendientes = porDarDeBaja(subs); val proximo = m.proximoRepaso
    if (recienHecho) Encabezado("Repaso hecho")
    if (hechas.subs.isEmpty()) Parrafo("Todavía no has dado ninguna de baja. Cuando lo hagas, aquí verás cuánto te ahorras.")
    else Tarjeta { Cifra("${hechas.texto} al año", encima = "Con ${if (hechas.subs.size == 1) "la que diste" else "las ${hechas.subs.size} que diste"} de baja te ahorras") }
    if (pendientes.subs.isNotEmpty()) Seccion("Te faltan por dar de baja") {
        Pista("Se siguen cobrando. Si las das de baja, te ahorras ${pendientes.texto} al año.")
        for ((s, n) in pendientes.subs) FilaDe(s, listOf("Dijiste que no la usas"), dinero(n), "al año") { m.verla(s) }
    }
    if (hechas.subs.isNotEmpty()) Seccion("Dadas de baja") {
        for ((s, n) in hechas.subs) FilaDe(s, s.pausas.filter { it.hasta == null }.takeLast(1).map { "Desde el ${largo(it.desde, hoy)}" }, dinero(n), "al año") { m.verla(s) }
    }
    if (m.datos.ajustes.repasoCada == 0) Pista("No se te pregunta solo. Puedes repasarlas desde Cuotas cuando quieras.")
    else if (proximo != null && proximo > hoy) Pista("Se te volverá a preguntar hacia el ${largo(proximo, hoy)}. Se cambia en Ajustes, en Avisos.")
    if (repasables(subs).isNotEmpty()) Botones { Boton("Repasarlas otra vez", alTocar = alRepetir) }
}

/** Arriba de Cuotas, cuando toca. */
@Composable
fun AvisoRepaso(m: Modelo) {
    val n = porRepasar(m.datos.subs, m.hoy).size
    Aviso(null, "Toca repasar tus suscripciones", if (n == 1) "¿Sigues usando la que tienes?" else "¿Sigues usando las $n? Es una pregunta por cada una.", "Repasar", { m.abrir(Abierta.Hoja.REPASO) }, "Ahora no", m::aplazarRepaso)
}

/** Lo que se dice en la entrada al repaso, o null si no hay nada que repasar. */
fun lineaDelRepaso(subs: List<Suscripcion>): String? {
    val hechas = bajas(subs)
    return if (hechas.subs.isNotEmpty()) "Con las bajas te ahorras ${hechas.texto} al año" else "¿Las sigues usando todas?".takeIf { repasables(subs).isNotEmpty() }
}

/* ── tarjetas y cuentas ── */

/** Qué se paga con cada tarjeta o cuenta, y cuánto saldrá de cada una en los próximos días. */
@Composable
fun Pagos(m: Modelo) = Hito("pagos") {
    val grupos = remember(m.datos.subs, m.hoy) { salidas(m.datos.subs, m.hoy) }
    if (grupos.isEmpty()) return@Hito Parrafo("No hay ninguna suscripción por cobrar.")
    Cifra(dinero(grupos.sumOf { it.total }), debajo = "salen en los próximos 30 días")
    if (grupos.all { it.nombre == null }) Pista("Aún no has dicho con qué pagas ninguna. Toca una, pulsa Editar y rellena «Se paga con».")
    for (g in grupos) Seccion(g.nombre ?: "Sin indicar", dinero(g.total)) {
        for (l in g.lineas) filaDe(l.sub, m.hoy).let { f -> FilaDe(f.sub, listOf(f.cuando), recibo(l.sub) ?: f.precio, f.detalle, apagada = f.apagada) { m.verla(f.sub) } }
    }
    val (tuyas, ajenas) = grupos.flatMap { g -> g.lineas.map { it.sub } }.filter { it.tramo.reparto != null }.partition { it.pagoYo }
    if (tuyas.isNotEmpty()) Pista("En las compartidas que pagas tú cuenta el recibo entero: los demás te devuelven su parte después.")
    if (ajenas.isNotEmpty()) Pista("De ${if (tuyas.isEmpty()) "las" else "las demás"} que compartes cuenta solo tu parte.")
}
/** Si es compartida y la pagas tú, lo que sale es el recibo entero. */
private fun recibo(sub: Suscripcion): String? = sub.tramo.reparto?.takeIf { sub.pagoYo }?.let { r -> sub.tramo.divisa?.let { enDivisa(it.total ?: it.centimos, it.codigo) } ?: dinero(r.total) }

/* ── lo pagado y lo que viene ── */

/** Lo pagado cada mes de un año, en qué y qué ha cambiado de precio. */
@Composable
fun LasEstadisticas(m: Modelo) {
    val subs = m.datos.subs; val hoy = m.hoy
    var ano by rememberSaveable { mutableStateOf(hoy.year) }; var mes by rememberSaveable { mutableStateOf<Int?>(null) }
    val e = remember(subs, ano, mes, hoy) { estadisticasDe(subs, ano, mes, hoy) }
    // lo que pesa cada una respecto a la que más, para su barra
    val partes = remember(subs, ano, mes, hoy) { pagadoEn(subs, ano, mes, hoy).subs.let { l -> l.map { it.second.toFloat() / l[0].second } } }
    val cambios = remember(subs, hoy) { lineasDeCambios(subs, hoy) }
    Hito("pagado") {
        PasarAno(ano, (if (e.hayAntes) ano - 1 else ano)..(if (e.hayDespues) ano + 1 else ano)) { ano = it; mes = null }
        Respuesta(e.total, e.rotulo)
        if (e.barras.isNotEmpty()) Meses(e.barras, e.maximo, mes) { mes = it }
    }
    if (e.vacio != null) Parrafo(e.vacio)
    else {
        Seccion("Por categoría") { for ((c, cuanto, parte) in e.categorias) BarraCon(c.nombre, cuanto, parte) }
        Seccion("Por suscripción") { e.subs.forEachIndexed { i, (sub, cuanto) -> FilaDe(sub, emptyList(), cuanto, barra = partes[i]) { m.verla(sub) } } }
    }
    Seccion("Cambios de precio") {
        if (cambios.isEmpty()) Pista("Ninguna ha cambiado de precio. Cuando una suba, edita su importe y quedará apuntado aquí.")
        for (c in cambios) FilaDe(c.sub, listOf(c.precios, c.desde), c.sentido, c.porcentaje) { m.verla(c.sub) }
    }
}

/** Las cuotas de los doce meses que vienen, plegadas hasta que se piden. */
@Composable
fun LoQueViene(m: Modelo) {
    val p = remember(m.datos.subs, m.hoy) { previsionDe(m.datos.subs, m.hoy) } ?: return
    Plegable("calendario", "Próximos 12 meses", "${p.total} en cuotas, mes a mes") {
        Pista(p.resto)
        // los meses con pagos que no son de cada mes se ven en el color fuerte
        for (x in p.meses) BarraCon(x.nombre, x.total, x.lleno, if (x.sueltos.isEmpty()) Realce.FLOJO else Realce.FUERTE, x.sueltos.map { "Incluye $it" })
        if (p.conPruebas) Pista("Cuenta también las pruebas gratis, por si no las cancelas.")
    }
}

/* ── el tope ── */

/** Poner, cambiar o quitar el tope al mes. */
@Composable
fun Topar(m: Modelo) {
    val tope = m.datos.ajustes.tope
    var importe by rememberSaveable { mutableStateOf(topeEscrito(tope)) }; var probado by rememberSaveable { mutableStateOf(false) }
    // al quitarlo, el botón se queda mientras baja la hoja
    val habia = rememberSaveable { tope != null }
    fun valor() = leerImporte(importe)?.takeIf { it > 0 }
    Formulario("Guardar tope", alMandar = { probado = true; valor()?.let(m::ponerTope) }) {
        Hito("tope") { Importe(importe, "Tope al mes en euros", "al mes", "Escribe un importe, por ejemplo 50".takeIf { probado && valor() == null }) { importe = it } }
        Pista(remember(m.datos.subs, m.hoy) { notaDelTope(gastoMensual(m.datos.subs, m.hoy)) })
    }
    if (habia) Peligro("Quitar tope") { m.ponerTope(null) }
}
