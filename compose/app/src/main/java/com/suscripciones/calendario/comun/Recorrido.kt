package com.suscripciones.calendario.comun

import com.suscripciones.calendario.Abierta
import com.suscripciones.calendario.Excel
import com.suscripciones.calendario.Modelo
import com.suscripciones.calendario.Pestana
import com.suscripciones.calendario.cobros.Aspecto
import com.suscripciones.calendario.cobros.Categoria
import com.suscripciones.calendario.cobros.Inicio
import com.suscripciones.calendario.patrimonio.Apartado
import com.suscripciones.calendario.patrimonio.HojaPatrimonio
import com.suscripciones.calendario.patrimonio.Patrimonio
import com.suscripciones.calendario.ui.APARATO
import com.suscripciones.calendario.ui.COLORES
import com.suscripciones.calendario.ui.HAY_WIDGET

/** Los apartados del tour: cada uno se puede saltar, y desde la bienvenida se va directo a cualquiera. */
enum class Capitulo(val nombre: String, val pestana: Pestana) {
    MES("Mes", Pestana.CALENDARIO), ANADIR("Añadir", Pestana.CALENDARIO), CUOTAS("Cuotas", Pestana.LISTA),
    PATRIMONIO("Patrimonio", Pestana.PATRIMONIO), ANALIZAR("Analizar", Pestana.PATRIMONIO), AJUSTES("Ajustes", Pestana.AJUSTES),
}

/** Una parada del tour. `senala`: los `Hito` que se iluminan juntos. `dentro`: el apartado de Patrimonio. `abre`: lo que tiene que estar abierto. */
class Parada(val capitulo: Capitulo?, val senala: List<String>, val titulo: String, val texto: String, val dentro: Apartado? = null, val abre: Modelo.() -> Unit = {}) {
    val pestana get() = capitulo?.pestana ?: Pestana.CALENDARIO
    /** Se enseña sobre lo tuyo y no sobre el ejemplo. */
    val deVerdad get() = capitulo == Capitulo.AJUSTES
}

/** La primera es la bienvenida: no señala nada. */
val PARADAS: List<Parada> = listOf(
    Parada(null, emptyList(), "Te enseño Caudal", "Un paseo por toda la app, por apartados: puedes saltarte cualquiera. Lo que verás son datos inventados."),

    Parada(Capitulo.MES, listOf("proximo"), "Lo próximo", "El siguiente cobro y cuándo llega. Con «Ya está pagado» lo apuntas de un toque."),
    Parada(Capitulo.MES, listOf("calendario"), "El calendario", "Cada cobro, en su día. Arrastra sobre varios días para sumarlos."),
    Parada(Capitulo.MES, listOf("ficha-acciones"), "La ficha", "Toca un cobro y se abre. Desde aquí la editas, la pausas o la das de baja.") { abrir(Abierta.Detalle("series")) },
    Parada(Capitulo.MES, listOf("ficha-gente"), "Si la compartes", "Di quién la paga. Si eres tú, pon nombres: verás quién te debe y le preparas el mensaje para pedírselo. Si es otra persona, solo cuenta tu parte.") { abrir(Abierta.Detalle("series")) },
    Parada(Capitulo.MES, listOf("ficha-ano"), "Su historial", "El año de un vistazo. También lo que llevas pagado, tus notas y cada cobro, para marcarlo o corregirlo.") { abrir(Abierta.Detalle("series")) },

    Parada(Capitulo.ANADIR, listOf("mas"), "Añadir", "Con este botón apuntas una suscripción. En Patrimonio, una compra."),
    Parada(Capitulo.ANADIR, listOf("varias"), "Elige el servicio", "Búscalo o crea uno propio. Con «Añadir varias de golpe» marcas las que tengas y las rellenas juntas.") { abrir(Abierta.Hoja.BUSCAR) },
    Parada(Capitulo.ANADIR, listOf("precio"), "El precio", "En euros o en otra moneda. Debajo: si se renueva, es un pago único o una prueba gratis, cada cuánto y si la compartes.") { nueva(ejemploDeAlta()) },
    Parada(Capitulo.ANADIR, listOf("detalles"), "Los detalles", "El día del cobro, cuántos días antes te avisa y la categoría. Más abajo, con qué lo pagas, tu cuenta, la web para cancelar y notas.") { nueva(ejemploDeAlta()) },

    Parada(Capitulo.CUOTAS, listOf("cuotas", "cuotas-mapa"), "Cuánto pagas", "Al mes, al año y en qué se va."),
    Parada(Capitulo.CUOTAS, listOf("cuotas-mas"), "Para controlarlo", "Un tope al mes, las estadísticas y lo que te viene en los próximos 12 meses. Y todas, por fecha y por categoría."),
    Parada(Capitulo.CUOTAS, listOf("pagado"), "Estadísticas", "Lo que has pagado cada mes y cada año, por categoría y por suscripción, y las subidas de precio.") { abrir(Abierta.Hoja.ESTADISTICAS) },
    Parada(Capitulo.CUOTAS, listOf("tope"), "Tope al mes", "Di cuánto quieres gastar como mucho y verás cuánto te queda o si te has pasado.") { abrir(Abierta.Hoja.TOPE) },
    Parada(Capitulo.CUOTAS, listOf("repaso"), "El repaso", "Cada pocos meses te pregunta, una a una, si las sigues usando, con lo que cuestan al año. Al acabar ves lo que ahorras con las bajas.") { abrir(Abierta.Hoja.REPASO) },
    Parada(Capitulo.CUOTAS, listOf("pagos"), "Tarjetas y cuentas", "Qué pagas con cada una y cuánto saldrá en 30 días. Si cambias de tarjeta, ya sabes qué actualizar.") { abrir(Abierta.Hoja.PAGOS) },

    Parada(Capitulo.PATRIMONIO, listOf("patrimonio"), "Todo lo que tienes", "Inversiones y bancos sumados. El ojo esconde las cifras. Se abre siempre con tu huella o PIN.", dentro = Apartado.RESUMEN),
    Parada(Capitulo.PATRIMONIO, listOf("evolucion"), "Cómo ha ido", "La gráfica de todo, o solo de tus inversiones, en el plazo que elijas.", dentro = Apartado.RESUMEN),
    Parada(Capitulo.PATRIMONIO, listOf("meta"), "Tu meta", "Cuánto quieres tener y para cuándo. Te dice a qué ritmo vas.", dentro = Apartado.RESUMEN),
    Parada(Capitulo.PATRIMONIO, listOf("parcelas"), "Lo que tengo", "Fondos, ETF, acciones y criptos: más grande cuanto más vale. Los precios se ponen al día solos.", dentro = Apartado.TENGO),
    Parada(Capitulo.PATRIMONIO, listOf("inversion"), "Cada inversión", "Apunta compras y ventas. Debajo: cómo va, dividendos, la aportación de cada mes y cuánto sacarías si vendes hoy.", dentro = Apartado.TENGO) { ensenar(HojaPatrimonio.Inversion("e1")) },
    Parada(Capitulo.PATRIMONIO, listOf("bancos"), "Bancos", "El dinero de tus cuentas. El saldo lo pones tú, y una vez al mes te lo puede recordar.", dentro = Apartado.TENGO),
    Parada(Capitulo.PATRIMONIO, listOf("deudas"), "Lo que debes", "Apunta tu hipoteca o tus préstamos y se restan del total. Sin deudas, todo se queda igual.", dentro = Apartado.TENGO),

    Parada(Capitulo.ANALIZAR, listOf("analizar"), "Analizar", "Las cuentas que se miran de vez en cuando. Aquí están también las ventas por año y los traspasos entre fondos.", dentro = Apartado.ANALIZAR),
    Parada(Capitulo.ANALIZAR, listOf("reparto"), "Tu reparto", "Di cuánto quieres en cada inversión y te dice dónde meter el próximo dinero.", dentro = Apartado.ANALIZAR) { ensenar(HojaPatrimonio.Objetivo) },
    Parada(Capitulo.ANALIZAR, listOf("proyeccion"), "Cómo puede crecer", "Cuánto podrías tener dentro de unos años, según lo que metas y lo que ganen.", dentro = Apartado.ANALIZAR) { ensenar(HojaPatrimonio.Proyeccion) },
    Parada(Capitulo.ANALIZAR, listOf("comparar"), "Comparar con el mundo", "Qué tendrías si el mismo dinero lo hubieras metido en el índice mundial.", dentro = Apartado.ANALIZAR) { ensenar(HojaPatrimonio.Comparar) },
    Parada(Capitulo.ANALIZAR, listOf("inflacion"), "La inflación", "Cuánto pierde en un año el dinero que se queda quieto en el banco.", dentro = Apartado.ANALIZAR) { ensenar(HojaPatrimonio.Inflacion) },

    Parada(Capitulo.AJUSTES, listOf("aspecto", "avisos"), "Tema y avisos", "Claro u oscuro, y a qué hora te avisa antes de cada cobro.$HAY_WIDGET"),
    Parada(Capitulo.AJUSTES, listOf("bloqueo"), "Bloqueo", "Pide tu huella o PIN al abrir la app."),
    Parada(Capitulo.AJUSTES, listOf("excel"), "A Excel", "Llévate tus pagos, y tu patrimonio, a una hoja de cálculo."),
    Parada(Capitulo.AJUSTES, listOf("copia"), "Copia de seguridad", "Tus datos solo están en este ${APARATO}. Activa la copia para no perderlos. En Ajustes puedes repetir este tour."),
)

/** La que se enseña a medio rellenar: inventada, como todo el ejemplo. */
private fun ejemploDeAlta() = Inicio("Revista", Categoria.OTROS, Aspecto(dibujo = "news", color = COLORES[0]))

/** La primera parada del apartado que sigue al de `paso`, o null si era el último. */
fun siguienteCapitulo(paso: Int): Int? = (paso + 1..PARADAS.lastIndex).firstOrNull { PARADAS[it].capitulo != PARADAS[paso].capitulo }
/** «Cuotas · 2 de 5». */
fun porDondeVa(paso: Int): String? = PARADAS[paso].capitulo?.let { c -> val suyas = PARADAS.indices.filter { PARADAS[it].capitulo == c }; "${c.nombre} · ${suyas.indexOf(paso) + 1} de ${suyas.size}" }
