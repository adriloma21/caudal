package com.suscripciones.calendario.comun

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.cobros.AVISOS
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Comparte
import com.suscripciones.calendario.cobros.DIAS_POSIBLES
import com.suscripciones.calendario.cobros.Fallo as Falta
import com.suscripciones.calendario.cobros.Formulario as LoEscrito
import com.suscripciones.calendario.cobros.Habitual
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.cobros.QuienPaga
import com.suscripciones.calendario.cobros.Rapida
import com.suscripciones.calendario.cobros.TIPOS
import com.suscripciones.calendario.cobros.Tipo
import com.suscripciones.calendario.cobros.Unidad
import com.suscripciones.calendario.cobros.borradorDe
import com.suscripciones.calendario.cobros.camposDeNombre
import com.suscripciones.calendario.cobros.conNombre
import com.suscripciones.calendario.cobros.formasDePago
import com.suscripciones.calendario.cobros.vistaDe
import com.suscripciones.calendario.ui.*
import com.suscripciones.calendario.ui.Fallo
import com.suscripciones.calendario.ui.Formulario

/** Las escritas a mano, que no están entre los servicios. */
internal fun propiasDe(marcadas: List<Inicio>): List<Inicio> = marcadas.filter { it !in SERVICIOS }

/** El primer paso de una nueva: elegir el servicio o crear una propia. Se eligen de una en una o se marcan varias. */
@Composable
fun Buscador(m: Modelo) {
    var texto by remember { mutableStateOf("") }; val hallados = remember(texto) { buscarServicios(texto) }
    val marcadas = m.marcadas; val nombre = texto.trim()
    fun tocar(s: Inicio) = if (m.marcadas == null) m.nueva(s) else m.marcar(s)
    // «Crear» añade la escrita a las marcadas; para quitarla está su casilla
    fun crear() {
        val propia = Inicio(texto.trim(), Categoria.OTROS, Aspecto(dibujo = "card", color = COLORES[0]))
        if (propia !in m.marcadas.orEmpty()) tocar(propia)
        texto = ""
    }
    ElegirServicio(
        texto, { texto = it }, { if (texto.isNotBlank()) { buscarServicios(texto).firstOrNull()?.let(::tocar) ?: crear(); texto = "" } },
        varias = if (marcadas == null) Pulsador("Añadir varias de golpe", "lista") { m.elegirVarias(true) } else Pulsador("Volver a elegir de una en una", "cerrar") { m.elegirVarias(false) },
        propia = when {
            nombre.isNotEmpty() -> Pulsador("Crear «$nombre»", alTocar = ::crear)
            marcadas == null -> Pulsador("Crear una propia", alTocar = ::crear)
            // sin nombre no se puede marcar: en la lista de varias no habría dónde ponérselo
            else -> Pulsador("Para una propia, escribe su nombre arriba", puede = false) { }
        },
        // las propias ya marcadas van delante, para verlas y poder quitarlas
        servicios = propiasDe(marcadas.orEmpty()).map { it to true } + hallados.map { it to marcadas?.contains(it) }, alElegir = ::tocar,
        seguir = marcadas?.let { Pulsador(if (it.isEmpty()) "Toca las que tengas" else "Seguir con ${it.size}", puede = it.isNotEmpty(), alTocar = m::seguirConLasMarcadas) },
    )
}

private val CADAS = Habitual.entries.map { it to "Cada ${it.nombre}" }

/** Las marcadas en el buscador, con lo único que no se puede adivinar de cada una. */
@Composable
fun Varias(m: Modelo) = Formulario(if (m.varias.size == 1) "Añadir suscripción" else "Añadir ${m.varias.size} suscripciones", alMandar = m::guardarVarias) {
    Pista("Pon lo que pagas y el día del cobro. Si ya lo pagaste, el día en que lo pagaste. Lo demás lo cambias después tocando cada una.")
    m.varias.forEachIndexed { i, r ->
        key(r.inicio) {
            val mal = m.intentosVarias > 0 && borradorDe(r, m.hoy) == null; val nombre = r.inicio.nombre
            // sobre lo último escrito: dos pulsaciones seguidas no deben pisarse
            fun cambiar(t: Rapida.() -> Rapida) { m.varias.getOrNull(i)?.let { m.escribirRapida(i, it.t()) } }
            Quitable(r.inicio, { m.quitarRapida(i) }) {
                Juntos {
                    Casilla(r.importe, "Importe de $nombre", "0,00", "€", TipoCasilla.IMPORTE, mal) { cambiar { copy(importe = it) } }
                    Elegir("Cada cuánto se cobra $nombre", CADAS, r.cada) { cambiar { copy(cada = it) } }
                }
                if (mal) Fallo("Escribe un importe, por ejemplo 12,99")
                CampoDia("Fecha de pago", r.dia, m.hoy, DIAS_POSIBLES) { cambiar { copy(dia = it) } }
            }
        }
    }
}

private val FRECUENCIAS: List<Pair<Habitual?, String>> = Habitual.entries.map { it to it.nombre.replaceFirstChar(Char::uppercase) } + (null to "Personalizado")
private val COMPARTE = Comparte.entries.map { it to it.nombre }
private val PAGADORES: List<Pair<QuienPaga?, String>> = QuienPaga.entries.map { it to it.nombre }
private val UNIDADES = Unidad.entries.map { it to it.plural }
private val CATEGORIAS = Categoria.entries.map { it to it.nombre }

/** El formulario de una suscripción: nueva, corregida o renovada. */
@Composable
fun Rellenar(m: Modelo) {
    val f = m.formulario ?: return; val hoy = m.hoy; val subs = m.datos.subs; val tope = m.datos.ajustes.tope
    val v = remember(f, subs, tope, m.cambios, hoy) { vistaDe(f, subs, tope, m.cambios, hoy) }
    fun error(que: Falta) = v.fallos[que]?.takeIf { f.intentos > 0 }
    // sobre lo último escrito: dos pulsaciones seguidas no deben pisarse
    fun cambiar(t: LoEscrito.() -> LoEscrito) { m.formulario?.let { m.escribir(it.t()) } }

    Formulario(v.boton, alMandar = m::guardarFormulario) {
        Hito("precio") {
            Precio(f, v, error(Falta.IMPORTE) != null, listOfNotNull(v.cambio, "Buscando el cambio…".takeIf { v.faltaCambio && !m.sinCambios }), { cambiar { copy(moneda = it) } }) { cambiar { copy(importe = it) } }
            if (v.faltaCambio && m.sinCambios) { Fallo("No se ha podido consultar el cambio. Revisa la conexión."); Boton("Reintentar", alTocar = m::pedirCambios) }
            Fallo(error(Falta.IMPORTE))
        }
        Seccion("Tipo") { Opciones(TIPOS, f.tipo) { cambiar { con(it, hoy) } } }
        Seccion(v.etiquetaPeriodo) {
            Opciones(FRECUENCIAS, f.habitual) { cambiar { copy(habitual = it) } }
            if (f.habitual == null) Juntos(if (f.tipo == Tipo.UNICO) "Durante" else "Cada") {
                Casilla(f.cantidad, "Cantidad", "", "", TipoCasilla.NUMERO, error(Falta.PERIODO) != null) { cambiar { copy(cantidad = it) } }
                Elegir("Unidad", UNIDADES, f.unidad) { cambiar { copy(unidad = it) } }
            }
            Fallo(error(Falta.PERIODO))
        }
        Seccion("¿La compartes?") {
            Opciones(COMPARTE, f.comparte) { cambiar { copy(comparte = it) } }
            if (f.comparte == Comparte.OTRA) Juntos("Mi parte") { Casilla(f.parte, "Tu parte", "0,00", v.signo, TipoCasilla.IMPORTE, error(Falta.PARTE) != null) { cambiar { copy(parte = it) } } }
            Fallo(error(Falta.PARTE)); Nota(v.tuParte)
        }
        if (f.comparte != Comparte.NO) Seccion("¿Quién la paga?") {
            Opciones(PAGADORES, f.paga) { cambiar { copy(paga = it) } }
            val nombres = camposDeNombre(f)
            if (nombres.isNotEmpty()) Nota("¿Quién te devuelve su parte? Es opcional: con nombres, apuntas quién te ha pagado.")
            nombres.forEachIndexed { i, nombre -> Campo("Persona ${i + 1}", nombre, "Nombre", maximo = 30) { cambiar { conNombre(i, it) } } }
            if (nombres.isNotEmpty() && f.comparte == Comparte.OTRA) Nota("Lo que no pagas tú se reparte a partes iguales entre quienes apuntes.")
            if (f.paga == QuienPaga.OTRO && !f.sub?.gente.isNullOrEmpty()) Nota("Al guardar se borran los nombres apuntados y lo que te debían.")
        }
        Hito("detalles") {
            Campos {
                Campo("Nombre", f.nombre, "Mi gimnasio", error(Falta.NOMBRE)) { cambiar { copy(nombre = it) } }
                Pareja {
                    CampoDia(v.etiquetaDia, f.dia, hoy, DIAS_POSIBLES, error(Falta.DIA)) { cambiar { copy(dia = it, diaTocado = true) } }
                    CampoElegir("Aviso", AVISOS, f.aviso) { cambiar { copy(aviso = it, avisoTocado = true) } }
                }
                Nota(v.pistaDia)
                CampoElegir("Categoría", CATEGORIAS, f.categoria) { cambiar { copy(categoria = it) } }
            }
        }
        Campos {
            Campo("Se paga con", f.pago, "Visa, nómina…", maximo = 30) { cambiar { copy(pago = it) } }
            val usadas = remember(subs, hoy) { formasDePago(subs, hoy) }; val elegida = usadas.find { it.equals(f.pago.trim(), ignoreCase = true) }.orEmpty()
            // los nombres ya usados, para no tener que volver a escribirlos; tocar el elegido lo quita
            if (usadas.isNotEmpty()) Opciones(usadas.map { it to it }, elegida) { cambiar { copy(pago = if (it == elegida) "" else it) } }
            Pareja {
                Campo("Cuenta", f.cuenta, "Correo o usuario", maximo = 80, teclado = Teclado.CORREO) { cambiar { copy(cuenta = it) } }
                Campo("Web para cancelar", f.web, "Opcional", error(Falta.WEB), 500, Teclado.ENLACE) { cambiar { copy(web = it) } }
            }
            CampoLargo("Notas", f.notas, "Permanencia, número de socio…", 500) { cambiar { copy(notas = it) } }
            Nota("No guardes aquí contraseñas ni datos de tarjetas.")
        }
        if (f.aspecto.marca == null) {
            Seccion("Icono") { Dibujos(f.aspecto.dibujo) { cambiar { copy(aspecto = aspecto.copy(dibujo = it)) } } }
            Seccion("Color") { Colores(f.aspecto.color) { cambiar { copy(aspecto = aspecto.copy(color = it)) } } }
        }
        Pista(v.nota)
        Fallo(v.exceso)
    }
}
