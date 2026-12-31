package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.Deuda
import com.suscripciones.calendario.cobros.Estado
import com.suscripciones.calendario.cobros.Ficha
import com.suscripciones.calendario.cobros.Marca
import com.suscripciones.calendario.cobros.Movimiento
import com.suscripciones.calendario.cobros.QuienPaga
import com.suscripciones.calendario.cobros.Situacion
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.anoDe
import com.suscripciones.calendario.cobros.cobrar
import com.suscripciones.calendario.cobros.cobrosEntre
import com.suscripciones.calendario.cobros.deudasDe
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.diaPorPagar
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.fichaDe
import com.suscripciones.calendario.cobros.largo
import com.suscripciones.calendario.cobros.loPagadoDe
import com.suscripciones.calendario.cobros.mensajePara
import com.suscripciones.calendario.cobros.pagoYo
import com.suscripciones.calendario.cobros.proximoCobro
import com.suscripciones.calendario.ui.*
import java.time.LocalDate

/* La ficha de una suscripción. El móvil la pone en una columna y la web en dos; la cabecera la pinta cada uno. */

/** Lo que va arriba, sobre el color. `aviso`: de qué cobro es el botón, si hay que decirlo. `pagar`: apuntarlo o deshacerlo. */
class Cabecera(val ficha: Ficha, val aviso: String?, val fallo: Boolean, val pagar: Pulsador?, private val arriba: LocalDate?) {
    /** Lo que ya se puede hacer arriba no se repite. */
    fun sinRepetir(x: Movimiento) = if (x.cobro.dia == arriba) x.copy(marcas = x.marcas - Marca.PAGADO - Marca.DESHACER) else x
}

@Composable
fun cabeceraDe(m: Modelo, sub: Suscripcion, dia: LocalDate?): Cabecera {
    val hoy = m.hoy; val ficha = remember(sub, dia, hoy) { fichaDe(sub, dia, hoy) }
    // el mismo cobro mientras la ficha esté abierta: si saltase al siguiente, un doble toque pagaría dos
    val porPagar = remember(sub.id, dia) { diaPorPagar(sub, dia, hoy) }
    val cobro = remember(sub, porPagar, hoy) { porPagar?.let { cobrosEntre(sub, it, it, hoy).firstOrNull() } }
    val proximo = remember(sub, hoy) { proximoCobro(sub, hoy)?.dia }
    var antes by remember(sub.id, dia) { mutableStateOf<Estado?>(null) }
    if (cobro == null) return Cabecera(ficha, null, false, null, null)
    val cual = largo(cobro.dia, hoy); val fallo = cobro.estado == Estado.FALLIDO; val previo = antes
    val pagar = when {
        cobro.estado != Estado.PAGADO -> Pulsador(if (fallo) "Al final se pagó" else "Ya está pagado", fuerte = true) { antes = cobro.estado; m.apuntar(sub, cobro.dia, Marca.PAGADO) }
        previo != null -> Pulsador("Pagado. Deshacer") { antes = null; m.apuntar(sub, cobro.dia, if (previo == Estado.FALLIDO) Marca.FALLIDO else Marca.DESHACER) }
        else -> null
    }
    // el botón es de este cobro: se dice cuál si no es el que ya pone arriba
    val aviso = if (fallo) "El cobro del $cual falló" else "Cobro del $cual".takeIf { pagar != null && cobro.dia != proximo }
    return Cabecera(ficha, aviso, fallo, pagar, cobro.dia.takeIf { pagar != null })
}

/** Lo que se puede hacer con ella y cómo va. */
@Composable
fun ComoVa(m: Modelo, sub: Suscripcion, c: Cabecera) {
    val f = c.ficha; val hoy = m.hoy
    Hito("ficha-acciones") { Acciones(f.acciones.map { a -> Pulsador(a.texto, a.icono) { m.hacer(sub, a) } }) }
    f.elegido?.let { Seccion("Este cobro") { UnCobro(m, sub, c.sinRepetir(it)) } }
    LaGente(m, sub)
    val p = remember(sub, hoy) { loPagadoDe(sub, hoy) }
    Seccion("Lo que llevas pagado") { p.total?.let { Cifra(it) }; Pista(p.detalle); p.ahorro?.let { Nota(it) } }
    remember(sub, hoy) { anoDe(sub, hoy) }?.let { a ->
        Hito("ficha-ano") { Seccion(a.titulo) { DoceMeses(a, sub.aspecto); if (a.casillas.any { it.estado == Estado.FALLIDO }) Nota("Con borde rojo, los que fallaron.") } }
    }
    Pista(f.nota)
    f.enlace?.let { (texto, web) -> AbrirWeb(texto, web) }
    if (sub.cuenta != null || sub.pago != null || sub.notas != null) Seccion("Tus datos") {
        sub.cuenta?.let { cuenta ->
            var copiado by remember(cuenta) { mutableStateOf("Copiar") }; val sistema = sistema()
            LineaCon(listOf(Pulsador(copiado) { copiado = if (sistema.copiar(cuenta)) "Copiado" else "No se ha podido" })) { Grupo("Cuenta", cuenta) }
        }
        sub.pago?.let { LineaCon(emptyList()) { Grupo("Se paga con", it) } }
        sub.notas?.let { LineaCon(emptyList()) { Grupo("Notas", it) } }
    }
}

/** Los cobros que ha tenido y borrarla. */
@Composable
fun SusCobros(m: Modelo, sub: Suscripcion, c: Cabecera) {
    if (c.ficha.cobros.isNotEmpty()) Seccion(c.ficha.titulo) { for (x in c.ficha.cobros) UnCobro(m, sub, c.sinRepetir(x)) }
    key(sub.id) { Borrable("Eliminar", "Se borrará ${sub.nombre} con todo su historial. No se puede deshacer.") { m.eliminar(sub) } }
}

@Composable
private fun UnCobro(m: Modelo, sub: Suscripcion, x: Movimiento) =
    LineaCon(x.marcas.map { Pulsador(it.texto) { m.apuntar(sub, x.cobro.dia, it) } }) { Doble(x.dia, x.estado, mal = x.cobro.estado == Estado.FALLIDO) }

/* ── con quién se comparte ── */

/** Cuántos cobros pendientes se pueden marcar de uno en uno; los más antiguos se marcan con «Me ha pagado». */
private const val SUELTOS = 12

/** De una compartida: quién la paga y, si eres tú, cuánto te debe cada uno, marcar lo que te devuelven y pedirlo. */
@Composable
private fun LaGente(m: Modelo, sub: Suscripcion) {
    // si la paga otra persona, nadie te debe nada
    if (sub.laPago == false) return
    // sin nadie apuntado solo hay algo que decir si hoy se comparte y todavía se puede editar
    if (sub.gente.isEmpty() && (sub.tramo.reparto == null || sub.situacion == Situacion.CANCELADA)) return
    Hito("ficha-gente") {
        if (!sub.pagoYo) Seccion("Quién la paga") {
            Pista("Si la pagas tú, puedes apuntar quién te devuelve su parte.")
            Mitades(QuienPaga.entries.map { q -> Pulsador(q.nombre) { m.cambiarSub(sub.id) { it.copy(laPago = q == QuienPaga.YO) } } })
        } else Seccion("Quién te debe") {
            val deudas = remember(sub, m.hoy) { sub.gente.map { deudasDe(sub, it, m.hoy) } }; val total = deudas.sumOf { it.total }
            if (sub.gente.isEmpty()) { Pista("Pon nombre a quienes la comparten y apunta quién te ha pagado."); Botones { Boton("Poner nombres") { m.corregir(sub) } } }
            else Pista(if (total > 0) "Entre todos, ${dinero(total)}" else "Todos al día")
            sub.gente.forEachIndexed { i, persona -> key(sub.id, i, persona.nombre) { LoQueDebe(m, sub, i, persona.nombre, deudas[i]) } }
        }
    }
}
private val List<Deuda>.total get() = sumOf { it.centimos }

@Composable
private fun LoQueDebe(m: Modelo, sub: Suscripcion, i: Int, nombre: String, suyas: List<Deuda>) {
    val debe = suyas.total; val sistema = sistema()
    // lo último marcado aquí, por si ha sido sin querer
    var marcado by remember { mutableStateOf(emptyList<LocalDate>()) }
    var enviado by remember(debe) { mutableStateOf("Pedírselo") }
    fun apuntar(dias: List<LocalDate>, pagado: Boolean) = m.cambiarSub(sub.id) { cobrar(it, i, dias, pagado) }
    fun pagar(dias: List<LocalDate>) { marcado = dias; apuntar(dias, true) }
    val detalle = when (suyas.size) { 0 -> null; 1 -> "Del cobro del ${largo(suyas[0].dia, m.hoy)}"; else -> "De ${suyas.size} cobros. Toca uno si solo te ha pagado ese." }
    Persona(nombre, dinero(debe).takeIf { debe > 0 }, detalle) {
        if (suyas.size > 1) Botones { for (d in suyas.takeLast(SUELTOS)) Chip(diaCorto(d.dia), "$nombre ha pagado el del ${diaCorto(d.dia)}") { pagar(listOf(d.dia)) } }
        Mitades(buildList {
            if (debe > 0) {
                add(Pulsador(enviado) { sistema.compartir(mensajePara(sub, nombre, suyas, m.hoy)) { enviado = it } })
                add(Pulsador("Me ha pagado", fuerte = true) { pagar(suyas.map { it.dia }) })
            }
            if (marcado.isNotEmpty()) add(Pulsador("Deshacer") { apuntar(marcado, false); marcado = emptyList() })
        })
    }
}
