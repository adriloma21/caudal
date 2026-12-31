package com.suscripciones.calendario

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.cobros.Cambios
import com.suscripciones.calendario.patrimonio.Activo
import com.suscripciones.calendario.patrimonio.Boveda
import com.suscripciones.calendario.patrimonio.Clase
import com.suscripciones.calendario.patrimonio.Clave
import com.suscripciones.calendario.patrimonio.Cuenta
import com.suscripciones.calendario.patrimonio.Deuda
import com.suscripciones.calendario.patrimonio.FormularioInversion
import com.suscripciones.calendario.patrimonio.Hallazgo
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.INDICE
import com.suscripciones.calendario.patrimonio.Ipc
import com.suscripciones.calendario.patrimonio.Mercado
import com.suscripciones.calendario.patrimonio.Mercados
import com.suscripciones.calendario.patrimonio.Mesa
import com.suscripciones.calendario.patrimonio.Movimiento
import com.suscripciones.calendario.patrimonio.Operacion
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.patrimonio.PrecioAMano
import com.suscripciones.calendario.patrimonio.Serie
import com.suscripciones.calendario.patrimonio.SinPrecios
import com.suscripciones.calendario.patrimonio.TipoDeuda
import com.suscripciones.calendario.patrimonio.VistaPatrimonio
import com.suscripciones.calendario.patrimonio.apuntar
import com.suscripciones.calendario.patrimonio.caducado
import com.suscripciones.calendario.patrimonio.clave
import com.suscripciones.calendario.patrimonio.conDeuda
import com.suscripciones.calendario.patrimonio.conIndice
import com.suscripciones.calendario.patrimonio.conSaldo
import com.suscripciones.calendario.patrimonio.escritoDe
import com.suscripciones.calendario.patrimonio.faltaIndice
import com.suscripciones.calendario.patrimonio.formularioDe
import com.suscripciones.calendario.patrimonio.lugarProbable
import com.suscripciones.calendario.patrimonio.modoDe
import com.suscripciones.calendario.patrimonio.pedirIpc
import com.suscripciones.calendario.patrimonio.precioDelDia
import com.suscripciones.calendario.patrimonio.sinOperacion
import com.suscripciones.calendario.patrimonio.tocaSaldos
import com.suscripciones.calendario.patrimonio.vistaDe
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Lo que Patrimonio necesita del modelo de la app. */
interface Casa {
    val hoy: LocalDate; val cambios: Cambios?; val cuenta: String?
    /** En Drive hay una copia que este aparato aún no sabe abrir. */
    val copiaPorRecuperar: Boolean
    fun recuperarCopia()
    /** El patrimonio ha cambiado: la copia y el recordatorio de los saldos tienen que recogerlo. */
    fun alCambiar()
    /** Ha llegado el de una copia: el recordatorio de los saldos tiene que recogerlo. */
    fun alRestaurar()
    val avisarSaldos: Boolean; val saldosAplazados: LocalDate?
    fun aplazarSaldos()
    /** Se ha escrito lo que hay en un banco: conviene tener permiso para recordarlo. */
    fun alPonerSaldo()
    /** Se está mirando el patrimonio: conviene ver si hay algo nuevo en Drive. */
    fun alMirar()
    fun pedirCambios()
    fun abrir(h: HojaPatrimonio); fun cerrar()
    /** Una hoja ya está bajando: otro toque la repetiría. */
    val cerrando: Boolean
    fun fallo(texto: String)
}

/** Lo que hay al abrir la bóveda. Se lee fuera de la pantalla. */
class LoGuardado(val patrimonio: Patrimonio, val mercado: Mercado, val tapado: Boolean)

/** El patrimonio en marcha. Solo existe una vez abierta la bóveda, para que nunca se guarde ni se suba uno vacío por no haber leído todavía. */
class ModeloPatrimonio(private val casa: Casa, private val boveda: Boveda, abierto: LoGuardado, private val ambito: CoroutineScope, private val aparato: Aparato, private val mercados: Mercados = Mercados(), private val consultas: Mercados = Mercados()) : Mesa {
    override var patrimonio by mutableStateOf(abierto.patrimonio); private set
    override var mercado by mutableStateOf(abierto.mercado); private set
    override val cambios get() = casa.cambios; override val hoy get() = casa.hoy; override val cuenta get() = casa.cuenta
    override val vista = VistaPatrimonio()
    override var actualizando by mutableStateOf(false); private set
    override var sinPrecios by mutableStateOf(false); private set
    override var tapado by mutableStateOf(abierto.tapado); private set
    override var formulario by mutableStateOf<FormularioInversion?>(null); private set
    override var hallazgos by mutableStateOf<List<Hallazgo>?>(null); private set
    override var buscando by mutableStateOf(false); private set
    override var sinBusqueda by mutableStateOf(false); private set
    override var ipc by mutableStateOf<Ipc?>(null); private set
    private var pidiendoIpc: Job? = null

    override val copiaPorRecuperar get() = casa.copiaPorRecuperar
    override fun recuperarCopia() = casa.recuperarCopia()
    /** Lo que llega de una copia: se guarda y, si no se puede, se deja lo de antes. */
    suspend fun poner(p: Patrimonio) {
        val antes = patrimonio; patrimonio = p
        if (!withContext(aparato.disco) { boveda.guardar(p) }) {
            // si se quedara aquí pero no en el móvil, al volver a abrir lo viejo parecería un cambio y se subiría encima
            if (patrimonio === p) patrimonio = antes
            throw IOException("no se ha podido guardar")
        }
        casa.alRestaurar(); limpiar(); actualizar()
    }

    private fun cambiar(p: Patrimonio) {
        if (p == patrimonio) return
        patrimonio = p
        // directo al hilo que guarda: una corrutina se cancelaría al cerrar la app
        aparato.enDisco { if (boveda.guardar(p)) ambito.launch { casa.alCambiar() } else casa.fallo("No se ha podido guardar el último cambio de Patrimonio.") }
    }
    private fun cambiar(a: Activo) = cambiar(patrimonio.copy(activos = patrimonio.activos.map { if (it.id == a.id) a else it }))
    private fun nuevoId() = UUID.randomUUID().toString()

    /** Al entrar en la pestaña. */
    fun alMirar() { if (caducado(mercado, System.currentTimeMillis()) || faltan()) actualizar(); casa.alMirar() }
    private fun faltan() = patrimonio.activos.any { a -> a.clave.let { it != null && it !in mercado.cotizaciones } }
    private var otra = false
    /** Ya se ha abierto la comparación con el índice mundial: desde entonces se pregunta también por él. */
    private var compara = false
    override fun actualizar() {
        val suyas = patrimonio.activos.mapNotNull { a -> a.clave?.let { c -> c to (a.operaciones.minOfOrNull { it.dia } ?: hoy) } }.groupBy({ it.first }, { it.second }).mapValues { it.value.min() }
        val claves = (if (compara || INDICE in mercado.series) conIndice(suyas, patrimonio) else suyas) - aparato.preciosFijos
        if (claves.isEmpty()) return
        // lo apuntado mientras se pregunta no puede quedarse sin precio
        if (actualizando) { otra = true; return }
        actualizando = true
        ambito.launch {
            try {
                val viejo = mercado; var cambiosPedidos = false
                // cada precio se enseña según llega; lo que se borre entre tanto no vuelve
                val alLlegar = { parcial: Mercado ->
                    ambito.launch {
                        mercado = soloLoQueQueda(parcial)
                        if (!cambiosPedidos && parcial.cotizaciones.values.any { it.divisa != "EUR" }) { cambiosPedidos = true; casa.pedirCambios() }
                    }
                    Unit
                }
                val nuevo = withContext(aparato.red) { mercados.poner(claves, viejo, alLlegar) }
                mercado = nuevo; sinPrecios = false
                aparato.enDisco { boveda.guardarMercado(nuevo) }; limpiar()
                if (nuevo.cotizaciones.values.any { it.divisa != "EUR" }) casa.pedirCambios()
            } catch (_: SinPrecios) { sinPrecios = true } finally { actualizando = false }
            if (otra) { otra = false; actualizar() }
        }
    }
    override fun tapar(si: Boolean) {
        tapado = si
        aparato.enDisco { if (!boveda.guardarTapado(si)) casa.fallo("No se ha podido recordar si los importes están ocultos.") }
    }

    override var traspasando by mutableStateOf(false); private set
    override fun traspasarA(a: Activo?) { if (a != null) apuntarEn(a, Movimiento.ENTRADA) else { abrir(HojaPatrimonio.Buscar); traspasando = true } }
    override fun abrir(h: HojaPatrimonio) {
        if (h == HojaPatrimonio.Buscar) { traspasando = false; espera?.cancel(); hallazgos = null; buscando = false; sinBusqueda = false }
        if (h == HojaPatrimonio.Inflacion) mirarInflacion()
        casa.abrir(h)
        if (h == HojaPatrimonio.Comparar) { compara = true; if (faltaIndice(patrimonio, mercado) || caducado(mercado, System.currentTimeMillis())) actualizar() }
    }
    private fun mirarInflacion() {
        if (pidiendoIpc?.isActive != true) pidiendoIpc = ambito.launch { withContext(aparato.red) { pedirIpc() }?.let { ipc = it } }
    }
    override fun cerrar() = casa.cerrar()

    private var espera: Job? = null
    override fun buscar(texto: String) {
        espera?.cancel(); sinBusqueda = false
        val q = texto.trim()
        if (q.length < 2) { hallazgos = null; buscando = false; return }
        buscando = true
        espera = ambito.launch {
            delay(450)
            // si entre tanto se ha escrito otra cosa, esto se cancela y lo encontrado ya no cuenta
            val r = withContext(aparato.red) { try { mercados.buscar(q) } catch (_: SinPrecios) { null } }
            if (r == null) sinBusqueda = true
            hallazgos = r; buscando = false
        }
    }
    /** Precios de días que no hay en `mercado`: de lo que aún no se tiene o de antes de la primera compra. No se guardan. */
    private var aparte by mutableStateOf<Map<Clave, Serie>>(emptyMap()); private var mirando: Job? = null
    override val serieDelFormulario: Serie? get() {
        val f = formulario; val clave = f?.clave ?: return null
        return listOfNotNull(mercado.series[clave], aparte[clave]).firstOrNull { precioDelDia(it, f.dia) != null }
    }
    private fun mirarEseDia() {
        mirando?.cancel(); val f = formulario; val clave = f?.clave
        if (clave == null || f.dia > hoy || serieDelFormulario != null) return
        mirando = ambito.launch {
            delay(400)
            // con otro `Mercados`: el de siempre creería que esos días ya están guardados
            val s = withContext(aparato.red) { try { consultas.poner(mapOf(clave to f.dia), Mercado()).series[clave] } catch (_: SinPrecios) { null } }
            if (s != null) aparte = aparte + (clave to s)
        }
    }
    private fun rellenar(titulo: String, f: FormularioInversion) { formulario = f; mirarEseDia(); casa.abrir(HojaPatrimonio.Apuntar(titulo)) }
    override fun elegir(h: Hallazgo) {
        val ya = patrimonio.activos.find { it.clave == h.clave }
        // solo los fondos se traspasan
        val tipo = if (traspasando && (ya?.clase ?: h.clase) == Clase.FONDO) Movimiento.ENTRADA else Movimiento.COMPRA
        if (ya != null) apuntarEn(ya, tipo) else rellenar(if (tipo == Movimiento.ENTRADA) "Nuevo traspaso" else "Nueva compra", FormularioInversion(hallazgo = h, tipo = tipo, modo = modoDe(h.clase), nombre = h.nombre, clase = h.clase, dia = hoy, sitio = escritoDe(if (h.clase == Clase.CRIPTO) lugarProbable(patrimonio, null, tipo) else null)))
    }
    override fun elegirPropio(nombre: String) =
        if (traspasando) rellenar("Nuevo traspaso", FormularioInversion(nombre = nombre.trim(), clase = Clase.FONDO, tipo = Movimiento.ENTRADA, modo = modoDe(Clase.FONDO), dia = hoy))
        else rellenar("Nueva compra", FormularioInversion(nombre = nombre.trim(), clase = Clase.OTRO, dia = hoy))
    override fun apuntarEn(a: Activo, tipo: Movimiento, corrige: Operacion?) =
        rellenar(if (corrige != null) "Corregir" else if (tipo == Movimiento.VENTA) "Vender" else if (tipo == Movimiento.ENTRADA) "Nuevo traspaso" else if (tipo == Movimiento.REGALO) "Nuevo regalo" else "Comprar más", formularioDe(a, tipo, hoy, corrige, patrimonio))
    override fun escribir(f: FormularioInversion) { val otroDia = f.dia != formulario?.dia; formulario = f; if (otroDia) mirarEseDia() }
    override fun guardarFormulario() {
        val f = formulario ?: return
        if (casa.cerrando) return
        if (vistaDe(f, hoy, "").operacion == null) { formulario = f.copy(intentos = f.intentos + 1); return }
        cambiar(apuntar(patrimonio, f, hoy, ::nuevoId)); casa.cerrar(); actualizar()
    }
    override fun borrar(a: Activo, o: Operacion): Boolean {
        val queda = sinOperacion(patrimonio, a, o.id) ?: return false
        cambiar(queda); limpiar()
        // sin operaciones no queda nada que enseñar
        if (queda.activos.none { it.id == a.id }) casa.cerrar()
        return true
    }
    override fun borrar(a: Activo) { cambiar(patrimonio.copy(activos = patrimonio.activos.filter { it.id != a.id })); limpiar(); casa.cerrar() }
    /** Los precios guardados de lo que ya no se tiene dirían que se tuvo. */
    private fun limpiar() {
        val limpio = soloLoQueQueda(mercado)
        if (limpio === mercado) return
        mercado = limpio; aparato.enDisco { boveda.guardarMercado(limpio) }
    }
    /** `m` tal cual si no le sobra nada. */
    private fun soloLoQueQueda(m: Mercado): Mercado {
        val quedan = patrimonio.activos.mapNotNull { it.clave }.toSet() + listOfNotNull(INDICE.takeIf { patrimonio.activos.isNotEmpty() })
        if (m.cotizaciones.keys.all { it in quedan } && m.series.keys.all { it in quedan }) return m
        return m.copy(cotizaciones = m.cotizaciones.filterKeys { it in quedan }, series = m.series.filterKeys { it in quedan })
    }
    override fun guardar(cambio: (Patrimonio) -> Patrimonio) { cambiar(cambio(patrimonio)); limpiar() }
    override fun ponerSaldo(id: String?, banco: String?, nombre: String?, saldo: Long, tae: BigDecimal?) {
        if (casa.cerrando) return
        val cuentas = patrimonio.cuentas; val c = conSaldo(cuentas.find { it.id == id }, id ?: nuevoId(), banco, nombre?.trim()?.ifEmpty { null }, saldo, tae, hoy)
        cambiar(patrimonio.copy(cuentas = if (id == null) cuentas + c else cuentas.map { if (it.id == id) c else it })); casa.cerrar(); casa.alPonerSaldo()
    }
    override val tocanSaldos get() = casa.avisarSaldos && tocaSaldos(patrimonio.cuentas, casa.saldosAplazados).let { it != null && it <= hoy }
    override fun aplazarSaldos() = casa.aplazarSaldos()
    override fun ponerSaldos(saldos: Map<String, Long>) {
        if (casa.cerrando) return
        cambiar(patrimonio.copy(cuentas = patrimonio.cuentas.map { c -> saldos[c.id]?.let { conSaldo(c, c.id, c.banco, c.nombre, it, c.tae, hoy) } ?: c })); casa.cerrar()
        if (saldos.isNotEmpty()) casa.alPonerSaldo()
    }
    override fun borrar(c: Cuenta) { cambiar(patrimonio.copy(cuentas = patrimonio.cuentas.filter { it.id != c.id })); casa.cerrar() }
    override fun ponerDeuda(id: String?, tipo: TipoDeuda, nombre: String?, pendiente: Long) {
        if (casa.cerrando) return
        val deudas = patrimonio.deudas; val d = conDeuda(deudas.find { it.id == id }, id ?: nuevoId(), tipo, nombre?.trim()?.ifEmpty { null }, pendiente, hoy)
        cambiar(patrimonio.copy(deudas = if (id == null) deudas + d else deudas.map { if (it.id == id) d else it })); casa.cerrar()
    }
    override fun borrar(d: Deuda) { cambiar(patrimonio.copy(deudas = patrimonio.deudas.filter { it.id != d.id })); casa.cerrar() }
    override fun ponerPrecio(a: Activo, precio: BigDecimal) { if (casa.cerrando) return; cambiar(a.copy(aMano = PrecioAMano(hoy, precio))); casa.cerrar() }
}
