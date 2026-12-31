package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.fechaCompleta
import com.suscripciones.calendario.cobros.leerImporte
import com.suscripciones.calendario.pantallas.patrimonio.*
import com.suscripciones.calendario.patrimonio.*
import com.suscripciones.calendario.ui.*
import java.time.LocalDate

/* Bancos, deudas, la aportación de cada mes y la meta. */

/** Lo de dentro de cada hoja de Patrimonio, salvo la ficha de una inversión, que se abre de otra manera. */
@Composable
fun HojaDe(h: HojaPatrimonio, m: Mesa) {
    fun activo(id: String) = m.patrimonio.activos.find { it.id == id }
    when (h) {
        is HojaPatrimonio.Inversion -> Unit
        HojaPatrimonio.Buscar -> Buscar(m)
        is HojaPatrimonio.Apuntar -> m.formulario?.let { Apuntar(it, m) }
        is HojaPatrimonio.Precio -> activo(h.id)?.let { PonerPrecio(it, m) }
        HojaPatrimonio.Ventas -> VentasPorAno(m)
        HojaPatrimonio.Traspaso -> ElegirDestino(m)
        HojaPatrimonio.Bancos -> ElegirBanco(m)
        is HojaPatrimonio.Saldo -> PonerSaldo(h, m)
        is HojaPatrimonio.Dividendo -> activo(h.activo)?.let { HojaDividendo(it, h.id, m) }
        is HojaPatrimonio.Mudanza -> activo(h.activo)?.let { HojaMudanza(it, h.id, m) }
        is HojaPatrimonio.Plan -> activo(h.activo)?.let { HojaPlan(it, m) }
        HojaPatrimonio.Objetivo -> HojaObjetivo(m)
        HojaPatrimonio.Meta -> HojaMeta(m)
        HojaPatrimonio.Comparar -> HojaComparar(m)
        HojaPatrimonio.Proyeccion -> HojaProyeccion(m)
        is HojaPatrimonio.Simular -> activo(h.activo)?.let { HojaSimular(it, m) }
        HojaPatrimonio.Inflacion -> HojaInflacion(m)
        HojaPatrimonio.Saldos -> PonerSaldos(m)
        is HojaPatrimonio.Deuda -> HojaDeuda(h, m)
    }
}

/** El resumen de todo, que solo se rehace si cambia algo de lo que sale. */
@Composable
fun resumenDe(m: Mesa): Resumen = remember(m.patrimonio, m.mercado, m.cambios, m.hoy) { resumenDe(m.patrimonio, m.mercado, m.cambios, m.hoy) }

@Composable
internal fun MostrarImportes(m: Mesa) = Principal("Mostrar los importes") { m.tapar(false) }
/** Con los importes ocultos, lo que hay guardado no se enseña ni se cambia: una casilla vacía parecería un cero. */
@Composable
internal fun Tapado(debajo: String, m: Mesa) { ImporteOculto(debajo); MostrarImportes(m) }

private fun Mesa.cambiar(id: String, cambio: (Activo) -> Activo) = guardar { p -> p.copy(activos = p.activos.map { if (it.id == id) cambio(it) else it }) }

/* ── bancos ── */

/** El primer paso: en qué banco está. */
@Composable
private fun ElegirBanco(m: Mesa) {
    Pista("El saldo lo escribes tú. La app no se conecta con tu banco ni te pide sus claves.")
    Rejilla {
        for (b in Banco.entries) Renglon(emblemaDe(b, b.nombre), b.nombre) { m.abrir(HojaPatrimonio.Saldo(b.clave)) }
        Renglon(emblemaDe(null, OTRO_BANCO), OTRO_BANCO, listOf("O dinero en efectivo")) { m.abrir(HojaPatrimonio.Saldo(null)) }
    }
}
private const val OTRO_BANCO = "Otro banco"

/** Una cuenta en «Lo que tengo». */
@Composable
fun FilaCuenta(c: Cuenta, parte: Double?, m: Mesa) {
    val b = bancoDe(c.banco)
    Renglon(
        emblemaDe(b, nombreDe(c)), nombreDe(c),
        listOfNotNull(
            listOfNotNull(c.nombre?.takeIf { b != null }, "Saldo ${cuandoEs(c.dia, m.hoy)}", parte?.let(::peso)).joinToString(" · "),
            interesAlMes(c.saldo, c.tae)?.let { "Te da unos ${euros(it, m.tapado)} al mes" },
        ),
        euros(c.saldo, m.tapado),
    ) { m.abrir(HojaPatrimonio.Saldo(c.banco, c.id)) }
}

/** Escribir cuánto hay, o ponerlo al día. */
@Composable
private fun PonerSaldo(h: HojaPatrimonio.Saldo, m: Mesa) {
    val c = m.patrimonio.cuentas.find { it.id == h.id }; val b = bancoDe(h.banco)
    var nombre by rememberSaveable(h) { mutableStateOf(c?.nombre.orEmpty()) }
    val titulo = b?.nombre ?: nombre.ifBlank { OTRO_BANCO }
    Cartel(emblemaDe(b, titulo), titulo)
    if (c != null && m.tapado) return Tapado("lo que hay ahora", m)
    var escrito by rememberSaveable(h) { mutableStateOf(c?.let { comoSeEscribe(it.saldo) }.orEmpty()) }
    var interes by rememberSaveable(h) { mutableStateOf(c?.tae?.let(::escrita).orEmpty()) }
    var probado by rememberSaveable(h) { mutableStateOf(false) }
    fun sinNombre() = b == null && nombre.isBlank()
    fun taeMal() = interes.isNotBlank() && leerTae(interes) == null
    Formulario(if (c == null) "Añadir" else "Guardar saldo", alMandar = {
        probado = true
        val saldo = leerSaldo(escrito)
        if (saldo != null && !sinNombre() && !taeMal()) m.ponerSaldo(c?.id, h.banco, nombre, saldo, leerTae(interes)?.takeIf { it.signum() > 0 })
    }) {
        val saldo = leerSaldo(escrito)
        Importe(escrito, "Saldo en euros", "lo que hay ahora", "Escribe el saldo, por ejemplo 1.250,30".takeIf { probado && saldo == null }) { escrito = it }
        Campos {
            Campo("Nombre", nombre, if (b == null) "Mi banco" else "Opcional: nómina, ahorro…", "Ponle un nombre".takeIf { probado && sinNombre() }) { nombre = it }
            Campo("Interés (TAE %)", interes, "Si da: 2,02", "Escribe la TAE de 0 a 20, por ejemplo 2,02".takeIf { taeMal() }, 8, teclado = Teclado.DECIMAL) { interes = it }
            Nota(interesAlMes(saldo ?: 0, leerTae(interes))?.let { "Da unos ${euros(it, m.tapado)} al mes, antes de impuestos. El saldo no cambia solo." })
        }
    }
    if (c != null) Borrable("Quitar", "Se quitará ${nombreDe(c)}${c.nombre?.takeIf { b != null }?.let { " ($it)" }.orEmpty()} de tu patrimonio. No se puede deshacer.") { m.borrar(c) }
}

/** Arriba de Patrimonio, cuando algún saldo lleva un mes sin ponerse al día. */
@Composable
fun AvisoSaldos(m: Mesa) {
    if (m.tocanSaldos) Aviso(
        Emblema.Accion("banco"), "Toca actualizar tus saldos", "El más antiguo es ${cuandoEs(m.patrimonio.cuentas.minOf { it.dia }, m.hoy)}",
        "Actualizar saldos", { m.abrir(HojaPatrimonio.Saldos) }, "Ahora no", m::aplazarSaldos,
    )
}

/** Todos los bancos seguidos, cada uno con lo que había escrito, para cambiar solo lo que haya cambiado. */
@Composable
private fun PonerSaldos(m: Mesa) {
    val cuentas = m.patrimonio.cuentas.sortedByDescending { it.saldo }
    @Composable fun fila(c: Cuenta, fallo: String?, saldo: @Composable () -> Unit) =
        Dentro(emblemaDe(bancoDe(c.banco), nombreDe(c)), nombreDe(c), listOfNotNull(c.nombre?.takeIf { bancoDe(c.banco) != null }, "Saldo ${cuandoEs(c.dia, m.hoy)}"), { Fallo(fallo) }, saldo)
    if (m.tapado) {
        Filas { for (c in cuentas) key(c.id) { fila(c, null) { Puntos() } } }
        return MostrarImportes(m)
    }
    // solo lo que se ha tocado: lo demás es lo que hay guardado
    var cambiados by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    var probado by rememberSaveable { mutableStateOf(false) }
    fun escrito(c: Cuenta) = cambiados[c.id] ?: comoSeEscribe(c.saldo)
    Pista("Cambia lo que haya cambiado: al guardar, quedan con la fecha de hoy. Si alguno no lo has mirado, déjalo vacío y se queda como estaba.")
    Formulario("Guardar saldos", alMandar = {
        probado = true
        val escritos = cuentas.filter { escrito(it).isNotBlank() }
        val leidos = escritos.mapNotNull { c -> leerSaldo(escrito(c))?.let { c.id to it } }.toMap()
        if (leidos.size == escritos.size) m.ponerSaldos(leidos)
    }) {
        Filas {
            for (c in cuentas) key(c.id) {
                val valor = escrito(c); val mal = probado && valor.isNotBlank() && leerSaldo(valor) == null
                fila(c, "Escribe el saldo, por ejemplo 1.250,30".takeIf { mal }) {
                    Casilla(valor, "Saldo de ${nombreDe(c)}${c.nombre?.let { " $it" }.orEmpty()}, en euros", "Sin cambiar", "€", TipoCasilla.IMPORTE, mal, c == cuentas.last()) { cambiados = cambiados + (c.id to it) }
                }
            }
        }
    }
}

/* ── deudas ── */

/** Una deuda en «Lo que tengo». */
@Composable
fun FilaDeuda(d: Deuda, m: Mesa) = Renglon(
    Emblema.Accion(when (d.tipo) { TipoDeuda.HIPOTECA -> "home"; TipoDeuda.PRESTAMO -> "card"; TipoDeuda.OTRA -> "moneda" }), nombreDe(d),
    listOf(listOfNotNull(d.tipo.nombre.takeIf { d.nombre != null }, "Anotado ${cuandoEs(d.dia, m.hoy).removePrefix("de ").removePrefix("del ")}").joinToString(" · ")),
    if (d.pendiente == 0L) "Pagada" else euros(d.pendiente, m.tapado),
) { m.abrir(HojaPatrimonio.Deuda(d.id)) }

/** Apuntar una deuda o poner al día lo que queda. */
@Composable
private fun HojaDeuda(h: HojaPatrimonio.Deuda, m: Mesa) {
    val d = m.patrimonio.deudas.find { it.id == h.id }
    if (d != null && m.tapado) return Tapado("lo que te queda por pagar", m)
    var tipo by rememberSaveable(h) { mutableStateOf(d?.tipo ?: TipoDeuda.HIPOTECA) }
    var nombre by rememberSaveable(h) { mutableStateOf(d?.nombre.orEmpty()) }
    var escrito by rememberSaveable(h) { mutableStateOf(d?.let { comoSeEscribe(it.pendiente) }.orEmpty()) }
    var probado by rememberSaveable(h) { mutableStateOf(false) }
    Formulario(if (d == null) "Añadir" else "Guardar", alMandar = { probado = true; leerSaldo(escrito)?.let { m.ponerDeuda(d?.id, tipo, nombre, it) } }) {
        Opciones(TipoDeuda.entries.map { it to it.nombre }, tipo) { tipo = it }
        Importe(escrito, "Lo que queda por pagar, en euros", "lo que te queda por pagar", "Escribe la cantidad, por ejemplo 85.000".takeIf { probado && leerSaldo(escrito) == null }) { escrito = it }
        Campos {
            Campo("Nombre", nombre, "Opcional: piso, coche…") { nombre = it }
            Nota("Se resta de tu total. Vuelve a escribirlo cuando vayas pagando: lo de antes se recuerda. Cuando la termines, pon 0.")
        }
    }
    if (d != null) Borrable("Quitar", "Se quitará ${nombreDe(d)} también de la gráfica de antes, como si nunca la hubieras debido. Si ya la has pagado, mejor pon 0.") { m.borrar(d) }
}

/* ── la aportación de cada mes ── */

private val DIAS_DEL_MES = (1..31).map { it to "El día $it" }

/** Abre la compra con lo de la aportación ya escrito. */
private fun Mesa.apuntarAportacion(a: Activo, plan: Plan, toca: LocalDate) {
    apuntarEn(a, Movimiento.COMPRA)
    formulario?.let { escribir(it.conAportacion(plan.euros, toca, a.clave?.let { c -> mercado.series[c] })) }
}

/** Poner, cambiar o quitar la aportación de cada mes. */
@Composable
private fun HojaPlan(a: Activo, m: Mesa) {
    val plan = a.plan
    Fuerte(a.nombre)
    if (plan != null && m.tapado) return Tapado("cada mes", m)
    var escrito by rememberSaveable(a.id) { mutableStateOf(plan?.let { comoSeEscribe(it.euros) }.orEmpty()) }
    var dia by rememberSaveable(a.id) { mutableStateOf(plan?.diaDelMes ?: m.hoy.dayOfMonth) }
    var probado by rememberSaveable(a.id) { mutableStateOf(false) }
    Formulario("Guardar aviso", alMandar = { probado = true; leerImporte(escrito)?.let { cuanto -> m.cambiar(a.id) { it.conPlan(cuanto, dia, m.hoy) }; m.cerrar() } }) {
        Importe(escrito, "Cuánto quieres poner cada mes", "cada mes", "Escribe cuánto, por ejemplo 150".takeIf { probado && leerImporte(escrito) == null }) { escrito = it }
        CampoElegir("Qué día", DIAS_DEL_MES, dia) { dia = it }
        Pista("Ese día aparecerá un aviso en Patrimonio para que apuntes la compra. En los meses más cortos, el último día. La app no compra nada ni mueve tu dinero.")
    }
    if (plan != null) Peligro("Quitar el aviso") { m.cambiar(a.id) { it.copy(plan = null) }; m.cerrar() }
}

/** En la ficha de una inversión: su aportación, o cómo ponerla. */
@Composable
internal fun SeccionPlan(a: Activo, m: Mesa) {
    val plan = a.plan ?: return Bloque { Ir("calendario", "Aportación cada mes", "Que te avise el día que toca comprar") { m.abrir(HojaPatrimonio.Plan(a.id)) } }
    val pendiente = aportacionPendiente(a, m.hoy)
    Seccion("Aportación cada mes") {
        Dato("Cada mes", euros(plan.euros, m.tapado), "El día ${plan.diaDelMes}")
        if (pendiente != null) Dato("Sin apuntar", fechaCompleta(pendiente)) else Dato("La próxima", fechaCompleta(proximaAportacion(plan, m.hoy)))
        Botones {
            if (pendiente != null) Boton("Apuntar compra") { m.apuntarAportacion(a, plan, pendiente) }
            Boton("Cambiar aviso") { m.abrir(HojaPatrimonio.Plan(a.id)) }
        }
    }
}

/** Arriba de Patrimonio, solo cuando toca aportar. */
@Composable
fun AvisoAportaciones(m: Mesa) {
    for ((a, toca) in remember(m.patrimonio, m.hoy) { aportacionesPendientes(m.patrimonio, m.hoy) }) key(a.id) {
        a.plan?.let { plan ->
            Aviso(
                emblemaDe(a), "Toca aportar ${if (m.tapado) "" else "${euros(plan.euros)} "}a ${a.nombre}", cuandoToca(toca, m.hoy),
                "Apuntar compra", { m.apuntarAportacion(a, plan, toca) }, "Este mes no", { m.cambiar(a.id) { it.copy(plan = plan.copy(saltado = toca)) } },
                "Sale rellena aproximada: compruébala antes de guardar.",
            )
        }
    }
}

/* ── la meta ── */

@Composable
private fun avanceDe(meta: Meta, r: Resumen, m: Mesa): Pair<Avance, Ritmo?> {
    val ritmo = remember(m.patrimonio, m.hoy) { ritmoDeAhorro(m.patrimonio, m.hoy) }
    return avanceDe(meta, r.valor + m.patrimonio.enBancos, ritmo, m.hoy) to ritmo
}

/** En el resumen: cómo va la meta, o cómo ponerla. */
@Composable
fun TarjetaMeta(r: Resumen, m: Mesa) {
    val abrir = { m.abrir(HojaPatrimonio.Meta) }
    val meta = m.patrimonio.meta ?: return Ir("moneda", "Ponte una meta", "Cuánto quieres tener y para cuándo", abrir)
    val (a, ritmo) = avanceDe(meta, r, m)
    // los importes y lo que habría que apartar salen al tocarla
    Tocable("Ver tu meta", abrir) { BarraDeAvance(meta.nombre ?: "Tu meta", a.parte, "${a.tanto}\u00a0%"); Normal(cuandoSeLlega(a, ritmo)) }
}

@Composable
private fun HojaMeta(m: Mesa) {
    val meta = m.patrimonio.meta
    if (meta != null) Como(meta, m)
    // cómo va se sigue viendo, en tanto por ciento
    if (meta != null && m.tapado) return MostrarImportes(m)
    var nombre by rememberSaveable { mutableStateOf(meta?.nombre.orEmpty()) }
    var escrito by rememberSaveable { mutableStateOf(meta?.let { comoSeEscribe(it.euros) }.orEmpty()) }
    var fecha by rememberSaveable { mutableStateOf(meta?.fecha) }
    var probado by rememberSaveable { mutableStateOf(false) }
    Formulario(if (meta == null) "Ponerme esta meta" else "Guardar", alMandar = {
        probado = true
        leerImporte(escrito)?.let { cuanto -> val nueva = Meta(cuanto, fecha, nombre.trim().ifEmpty { null }); m.guardar { it.copy(meta = nueva) }; m.cerrar() }
    }) {
        Importe(escrito, "Cuánto quieres tener, en euros", "lo que quieres llegar a tener", "Escribe la cantidad, por ejemplo 30.000".takeIf { probado && leerImporte(escrito) == null }) { escrito = it }
        Campos {
            Campo("Nombre", nombre, "Opcional: entrada del piso…") { nombre = it }
            // una fecha que ya pasó se sigue viendo, para cambiarla
            CampoDia("Para cuándo", fecha, m.hoy, minOf(fecha ?: m.hoy, m.hoy.plusDays(1))..maxOf(fecha ?: m.hoy, m.hoy.plusYears(50))) { fecha = it }
            if (fecha != null) Enlace("Sin fecha") { fecha = null }
        }
    }
    if (meta != null) Borrable("Quitar la meta", "Se quitará tu meta. Tu patrimonio no cambia.", "Quitar") { m.guardar { it.copy(meta = null) }; m.cerrar() }
}

/** Cómo va la meta que ya está puesta. */
@Composable
private fun Como(meta: Meta, m: Mesa) {
    val r = resumenDe(m); val (a, ritmo) = avanceDe(meta, r, m)
    Bloque {
        BarraDeAvance(meta.nombre ?: "Tu meta", a.parte, "${a.tanto}\u00a0%")
        Pista("${euros(a.total, m.tapado)} de ${euros(meta.euros, m.tapado)}")
        Normal(cuandoSeLlega(a, ritmo))
        Nota(paraLlegar(meta, a, m.tapado))
        if (!a.conseguida) Dato("Te falta", euros(a.falta, m.tapado))
        if (ritmo != null) Dato("Apartas de media", "${euros(ritmo.alMes, m.tapado)} al mes", "En ${if (ritmo.meses == 12) "el último año" else "los últimos ${ritmo.meses} meses"}")
        Nota(
            (if (m.patrimonio.deudas.isEmpty()) "Cuenta todo tu patrimonio." else "Cuenta lo que tienes en inversiones y bancos, sin restar lo que debes: la meta es lo que quieres juntar.") +
                " Lo que apartas sale de lo que has metido en inversiones y de cómo han cambiado tus bancos; lo que suban o bajen las inversiones no entra en el cálculo." + sinPrecio(r),
        )
    }
}

internal fun sinPrecio(r: Resumen) = if (r.sinPrecio.isEmpty()) "" else " No cuenta ${inversiones(r.sinPrecio.size)} sin precio."
