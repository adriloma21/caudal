package com.suscripciones.calendario.cobros

import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Un libro de Excel mínimo: texto (String), fechas (LocalDate), importes en céntimos (Long) y números tal cual (BigDecimal). Un .xlsx es un ZIP con XML dentro. */
class HojaExcel(val nombre: String, val columnas: List<Pair<String, Int>>, val filas: List<List<Any?>>)
const val TIPO_EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Todo lo cobrado hasta hoy, y lo que ya se haya marcado como pagado por adelantado. */
private fun pasados(sub: Suscripcion, hoy: LocalDate): List<Cobro> =
    cobrosEntre(sub, sub.tramos[0].desde, (sub.marcas.keys + hoy).max(), hoy).filter { it.dia <= hoy || it.estado == Estado.PAGADO }

fun hojasDe(subs: List<Suscripcion>, hoy: LocalDate): List<HojaExcel> {
    val porNombre = subs.sortedWith { a, b -> alfabeto.compare(a.nombre, b.nombre) }
    return listOf(
        HojaExcel("Suscripciones", listOf("Nombre" to 22, "Categoría" to 16, "Estado" to 14, "Importe" to 12, "Precio completo" to 16, "Se cobra" to 16, "Media al mes" to 14, "Próximo cobro" to 15, "Caduca" to 12, "Cuenta" to 28, "Web para cancelar" to 34, "Notas" to 40, "Precio en su moneda" to 20), porNombre.map { s ->
            val t = s.tramo; val acabada = caducada(s, hoy); val prueba = enPrueba(s, hoy)
            val estado = if (acabada) "Caducada" else if (prueba) "Prueba gratis" else when (s.situacion) { Situacion.ACTIVA -> "Activa"; Situacion.PAUSADA -> "En pausa"; Situacion.CANCELADA -> "Cancelada" }
            listOf(
                s.nombre, s.categoria.nombre, estado, t.centimos, t.reparto?.total ?: t.centimos, if (t.tipo == Tipo.UNICO) textoDuracion(t.cada) else textoFrecuencia(t.cada),
                if (estado == "Activa") Math.round(alMes(t)) else null, proximoCobro(s, hoy)?.dia, caducidad(s), s.cuenta, s.web, s.notas, t.divisa?.let { enDivisa(it.total ?: it.centimos, it.codigo) },
            )
        }),
        HojaExcel("Pagos", listOf("Fecha" to 12, "Suscripción" to 24, "Categoría" to 18, "Importe" to 12, "Estado" to 12), porNombre.flatMap { pasados(it, hoy) }.sortedByDescending { it.dia }.map { c ->
            listOf(c.dia, c.sub.nombre, c.sub.categoria.nombre, c.centimos, when (c.estado) { Estado.PAGADO -> "Pagado"; Estado.PENDIENTE -> "Pendiente"; Estado.FALLIDO -> "Falló"; Estado.CADUCA -> "" })
        }),
    )
}

// fuera lo que XML no admite, o Excel daría el archivo por dañado
private val PROHIBIDO = Regex("[\\u0000-\\u0008\\u000b\\u000c\\u000e-\\u001f\\ufffe\\uffff]")
private fun limpiar(s: String) = s.replace(PROHIBIDO, "").replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")
private fun columna(i: Int) = 'A' + i
private fun texto(donde: String, s: String, estilo: Int) = """<c r="$donde" s="$estilo" t="inlineStr"><is><t xml:space="preserve">${limpiar(s)}</t></is></c>"""
/** Excel cuenta los días desde el 30 de diciembre de 1899. */
internal fun numeroDeDia(dia: LocalDate) = dia.toEpochDay() - LocalDate.of(1899, 12, 30).toEpochDay()
private fun celda(donde: String, c: Any?) = when (c) {
    null, "" -> ""
    is LocalDate -> """<c r="$donde" s="2"><v>${numeroDeDia(c)}</v></c>"""
    is Long -> """<c r="$donde" s="3"><v>${if (c == 0L) "0" else BigDecimal.valueOf(c, 2).stripTrailingZeros().toPlainString()}</v></c>"""
    is BigDecimal -> """<c r="$donde" s="0"><v>${c.stripTrailingZeros().toPlainString()}</v></c>"""
    else -> texto(donde, c.toString(), 0)
}

private const val XML = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>\n"
private const val MAIN = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
private const val REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"
private const val PKG = "http://schemas.openxmlformats.org/package/2006"
private const val TIPO = "application/vnd.openxmlformats-officedocument.spreadsheetml"
private fun xmlDe(h: HojaExcel) = buildString {
    append(XML, """<worksheet xmlns="$MAIN"><sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews><cols>""")
    h.columnas.forEachIndexed { i, (_, ancho) -> append("""<col min="${i + 1}" max="${i + 1}" width="$ancho" customWidth="1"/>""") }
    append("""</cols><sheetData><row r="1">"""); h.columnas.forEachIndexed { i, (titulo) -> append(texto("${columna(i)}1", titulo, 1)) }; append("</row>")
    h.filas.forEachIndexed { y, fila -> append("""<row r="${y + 2}">"""); fila.forEachIndexed { i, c -> append(celda("${columna(i)}${y + 2}", c)) }; append("</row>") }
    append("""</sheetData><autoFilter ref="A1:${columna(h.columnas.size - 1)}${h.filas.size + 1}"/></worksheet>""")
}
private val ESTILOS = XML + """<styleSheet xmlns="$MAIN"><numFmts count="1"><numFmt numFmtId="164" formatCode="#,##0.00\ &quot;€&quot;"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/></font><font><b/><sz val="11"/><name val="Calibri"/></font></fonts>""" +
    """<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills><borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>""" +
    """<cellXfs count="4">${listOf(0 to 0, 0 to 1, 14 to 0, 164 to 0).joinToString("") { (n, f) -> """<xf numFmtId="$n" fontId="$f" fillId="0" borderId="0" xfId="0" applyNumberFormat="1" applyFont="1"/>""" }}</cellXfs></styleSheet>"""

/** Los archivos que van dentro del .xlsx. */
internal fun partesDe(hojas: List<HojaExcel>): List<Pair<String, String>> {
    fun <T> List<T>.cada(f: (Int, T) -> String) = mapIndexed { i, x -> f(i + 1, x) }.joinToString("")
    return listOf(
        "[Content_Types].xml" to """$XML<Types xmlns="$PKG/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="$TIPO.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="$TIPO.styles+xml"/>${hojas.cada { n, _ -> """<Override PartName="/xl/worksheets/sheet$n.xml" ContentType="$TIPO.worksheet+xml"/>""" }}</Types>""",
        "_rels/.rels" to """$XML<Relationships xmlns="$PKG/relationships"><Relationship Id="rId1" Type="$REL/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
        "xl/workbook.xml" to """$XML<workbook xmlns="$MAIN" xmlns:r="$REL"><sheets>${hojas.cada { n, h -> """<sheet name="${limpiar(h.nombre)}" sheetId="$n" r:id="rId$n"/>""" }}</sheets></workbook>""",
        "xl/_rels/workbook.xml.rels" to """$XML<Relationships xmlns="$PKG/relationships">${hojas.cada { n, _ -> """<Relationship Id="rId$n" Type="$REL/worksheet" Target="worksheets/sheet$n.xml"/>""" }}<Relationship Id="rId${hojas.size + 1}" Type="$REL/styles" Target="styles.xml"/></Relationships>""",
        "xl/styles.xml" to ESTILOS,
    ) + hojas.mapIndexed { i, h -> "xl/worksheets/sheet${i + 1}.xml" to xmlDe(h) }
}
fun libroDe(subs: List<Suscripcion>, hoy: LocalDate): ByteArray = empaquetar(hojasDe(subs, hoy))
/** Esas hojas, ya en un archivo .xlsx. */
fun empaquetar(hojas: List<HojaExcel>): ByteArray = ByteArrayOutputStream().also { salida ->
    ZipOutputStream(salida).use { z -> for ((nombre, contenido) in partesDe(hojas)) { z.putNextEntry(ZipEntry(nombre)); z.write(contenido.toByteArray()); z.closeEntry() } }
}.toByteArray()
