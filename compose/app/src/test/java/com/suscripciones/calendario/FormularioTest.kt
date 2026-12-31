package com.suscripciones.calendario

import com.suscripciones.calendario.cobros.*
import com.suscripciones.calendario.datos.*
import com.suscripciones.calendario.ui.*
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** El formulario en 1.500 estados: lo que se lee, lo que se guarda y lo que cambia al tocar otro tipo, igual que en la app web. */
class FormularioTest {
    private val datos = recurso("formularios.json"); private val hoy = datos["today"].dia()!!
    private val grupos = recurso("completo.json")["groups"].lista()!!.map { leerJson<List<Suscripcion>>(it.objeto()!!["subs"])!! }
    private fun si(e: Any?) = (e as? JsonPrimitive)?.booleanOrNull == true
    private fun tipo(t: String?) = when (t) { "once" -> Tipo.UNICO; "trial" -> Tipo.PRUEBA; else -> Tipo.RENUEVA }
    private fun aspecto(o: JsonObject) = Aspecto(o["brand"].texto(), o["glyph"].texto(), o["color"].texto()!!)
    private fun inicio(o: JsonObject) = Inicio(o["name"].texto()!!, leerJson(o["category"])!!, aspecto(o["look"].objeto()!!))
    private fun sub(c: JsonObject) = c["sub"].entero()?.let { grupos[c["group"].entero()!!.toInt()][it.toInt()] }

    private fun abrir(c: JsonObject): Formulario {
        var f = sub(c)?.let { formularioDe(it, si(c["again"]), hoy) } ?: formularioNuevo(inicio(c["start"].objeto()!!), hoy)
        for ((k, v) in c["preset"].objeto()!!) f = when (k) {
            "name" -> f.copy(nombre = v.texto()!!); "amount" -> f.copy(importe = v.texto()!!); "mine" -> f.copy(parte = v.texto()!!); "code" -> f.copy(moneda = v.texto()!!)
            "category" -> f.copy(categoria = leerJson(v)!!)
            "share" -> f.copy(comparte = if (v == JsonNull) Comparte.NO else v.entero()?.let { n -> Comparte.entries.first { it.personas == n.toInt() } } ?: Comparte.OTRA)
            "choice" -> f.copy(habitual = Habitual.entries.find { it.clave == v.texto() }); "count" -> f.copy(cantidad = v.texto()!!); "unit" -> f.copy(unidad = Unidad.entries.first { it.clave == v.texto()!![0] })
            "kind" -> f.copy(tipo = tipo(v.texto())); "day" -> f.copy(dia = v.dia()!!); "touched" -> f.copy(diaTocado = si(v)); "warned" -> f.copy(avisoTocado = si(v)); "remind" -> f.copy(aviso = v.entero()?.toInt())
            "account" -> f.copy(cuenta = v.texto()!!); "web" -> f.copy(web = v.texto()!!); "note" -> f.copy(notas = v.texto()!!); "tried" -> f.copy(intentos = if (si(v)) 1 else 0)
            else -> error(k)
        }
        return f
    }
    private fun <T> elegir(lista: List<Pair<T, String>>, elegida: T) = lista.flatMap { (v, n) -> if (v == elegida) listOf("*", n) else listOf(n) }
    /** Lo mismo que pinta `Rellenar`, trozo a trozo. */
    private fun textos(f: Formulario, v: VistaFormulario, sinCambio: Boolean): List<String> {
        fun fallo(que: Fallo) = v.fallos[que].takeIf { f.intentos > 0 }
        val propio = f.habitual == null
        return listOfNotNull(
            "=${f.importe}", v.signo, "[${if (f.moneda == EURO) "Euros (€)" else MONEDAS[f.moneda]?.let { "${it.first} (${it.second})" } ?: f.moneda}]", if (f.comparte != Comparte.NO) "Precio completo" else null, v.cambio,
        ) + (if (!v.faltaCambio) emptyList() else if (sinCambio) listOf("No se ha podido consultar el cambio. Revisa la conexión.", "Reintentar") else listOf("Buscando el cambio…")) + listOfNotNull(fallo(Fallo.IMPORTE)) +
            "Tipo" + elegir(TIPOS, f.tipo) + v.etiquetaPeriodo + elegir(Habitual.entries.map { it to it.nombre.replaceFirstChar(Char::uppercase) } + (null to "Personalizado"), f.habitual) +
            (if (propio) listOf(if (f.tipo == Tipo.UNICO) "Durante" else "Cada", "=${f.cantidad}", "[${f.unidad.plural}]") else emptyList()) + listOfNotNull(fallo(Fallo.PERIODO)) +
            "¿La compartes?" + elegir(Comparte.entries.map { it to it.nombre }, f.comparte) + (if (f.comparte == Comparte.OTRA) listOf("Yo pago", "=${f.parte}", v.signo) else emptyList()) +
            listOfNotNull(fallo(Fallo.PARTE), v.tuParte, "Nombre", "=${f.nombre}", fallo(Fallo.NOMBRE), v.etiquetaDia, "=${f.dia}", fallo(Fallo.DIA), v.pistaDia, "Aviso", "[${AVISOS.first { it.first == f.aviso }.second}]", "Categoría", "[${f.categoria.nombre}]",
                "Cuenta", "=${f.cuenta}", "Web para cancelar", "=${f.web}", fallo(Fallo.WEB), "Notas", "=${f.notas}", "No guardes aquí contraseñas ni datos de tarjetas.") +
            (if (f.aspecto.marca != null) emptyList() else listOf("Icono") + DIBUJOS.filter { it.first == f.aspecto.dibujo }.map { "*${it.second}" } + "Color" + COLORES.mapIndexedNotNull { i, c -> if (c == f.aspecto.color) "*Color ${i + 1}" else null }) +
            listOfNotNull(v.nota, v.exceso, v.boton)
    }

    @Test fun comoEnLaWeb() = datos["forms"].lista()!!.forEachIndexed { n, e ->
        val c = e.objeto()!!; val f = abrir(c); val subs = grupos[c["group"].entero()!!.toInt()]
        val cambios = c["rates"].objeto()?.let { leerJson<Cambios>(it)!! }
        val v = vistaDe(f, subs, c["budget"].entero(), cambios, hoy)
        assertEquals("formulario $n", c["text"].lista()!!.map { it.texto() }, textos(f, v, si(c["failed"])))

        val g = c["saved"].objeto()
        if (g == null) assertNull("formulario $n no se guarda", v.borrador)
        else {
            // la misma suscripción, creada con lo que guarda la web y con lo que guarda esta
            val fx = g["fx"].objeto(); val split = g["split"].objeto()
            assertEquals("formulario $n, guardado", Borrador(
                g["name"].texto()!!, leerJson(g["category"])!!, aspecto(g["look"].objeto()!!), g["remind"].entero()?.toInt(), g["cents"].entero()!!, Periodo.de(g["every"].texto()!!), g["day"].dia()!!, tipo(g["kind"].texto()),
                split?.let { Reparto(it["total"].entero()!!, it["people"].entero()?.toInt()) }, fx?.let { Divisa(it["code"].texto()!!, it["cents"].entero()!!, it["total"].entero(), it["rate"].numero()!!, it["day"].dia()!!) }, g["account"].texto(), g["link"].texto(), g["note"].texto(),
            ), v.borrador)
        }
        val ch = c["choose"].objeto()!!; val otro = f.con(tipo(ch["to"].texto()), hoy)
        assertEquals("formulario $n, otro tipo", listOf(tipo(ch["kind"].texto()), ch["day"].dia() ?: f.dia, if ("remind" in ch) ch["remind"].entero()?.toInt() else f.aviso), listOf(otro.tipo, otro.dia, otro.aviso))
    }

    @Test fun mismasListas() {
        fun pares(k: String) = datos[k].lista()!!.map { it.lista()!! }
        assertEquals(pares("remind").map { it[0].entero()?.toInt() to it[1].texto() }, AVISOS)
        assertEquals(pares("categories").map { it[0].texto() to it[1].texto() }, Categoria.entries.map { enJson(it) to it.nombre })
        assertEquals(pares("currencies").map { it[0].texto() to (it[1] as JsonArray).map { t -> t.texto() } }, MONEDAS.map { (k, m) -> k to listOf(m.first, m.second) })
        // los que no estaban en la app antigua
        val nuevos = listOf("Uber Eats")
        for (b in pares("finds")) assertEquals("buscar ${b[0]}", b[1].lista()!!.map { inicio(it.objeto()!!) }, buscarServicios(b[0].texto()!!).filter { it.nombre !in nuevos })
        assertEquals(nuevos, buscarServicios("uber").map { it.nombre })
    }

    @Test fun primeraFuenteQueResponda() = enPrueba {
        val bueno = """{"base":"EUR","date":"2026-12-23","rates":{"USD":1.1}}"""; val pedidas = mutableListOf<String>()
        assertEquals(1.1, consultarCambios { pedidas += it; if (pedidas.size == 1) "<html>" else bueno }!!.porEuro["USD"]!!, 0.0)
        assertEquals(FUENTES, pedidas); assertNull(consultarCambios { null })
    }
}
