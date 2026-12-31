package com.suscripciones.calendario

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.suscripciones.calendario.cobros.LineaWidget
import com.suscripciones.calendario.cobros.Pieza
import com.suscripciones.calendario.cobros.Suscripcion
import com.suscripciones.calendario.cobros.diaCorto
import com.suscripciones.calendario.cobros.dinero
import com.suscripciones.calendario.cobros.lineasWidget
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.fuera.Toque
import com.suscripciones.calendario.fuera.abrir
import com.suscripciones.calendario.ui.SIN_COLOR
import com.suscripciones.calendario.ui.pintarFicha
import com.suscripciones.calendario.ui.pintarLogo
import com.suscripciones.calendario.ui.tintaSobre
import com.suscripciones.calendario.ui.vivoDe
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlin.concurrent.thread

/** El widget de próximos cobros. No cambiar el nombre de la clase: por él encuentra Android los que ya están puestos. */
class ChargesWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, gestor: AppWidgetManager, ids: IntArray) = aparte(c)
    override fun onAppWidgetOptionsChanged(c: Context, gestor: AppWidgetManager, id: Int, opciones: Bundle) = aparte(c)
    override fun onReceive(c: Context, i: Intent) { super.onReceive(c, i); if (i.action == OTRO_DIA) aparte(c) }
    override fun onDisabled(c: Context) = c.getSystemService(AlarmManager::class.java).cancel(otroDia(c))
    private fun aparte(c: Context) { val fin = goAsync(); thread { try { refrescar(c.applicationContext) } finally { fin?.finish() } } }

    companion object {
        private const val OTRO_DIA = "com.suscripciones.calendario.NEW_DAY"
        private const val MAXIMO = 8
        private fun otroDia(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, ChargesWidget::class.java).setAction(OTRO_DIA), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        @Synchronized
        fun refrescar(c: Context) {
            val gestor = AppWidgetManager.getInstance(c); val ids = gestor.getAppWidgetIds(ComponentName(c, ChargesWidget::class.java))
            if (ids.isEmpty()) return
            val subs = Almacen(CajaDelMovil(c)).mirar()?.subs; val hoy = LocalDate.now()
            val lineas = lineasWidget(subs.orEmpty(), hoy); val iconos = HashMap<String, Bitmap>()
            val vacio = if (subs == null) "Abre la app para ver aquí tus cobros." else if (subs.isEmpty()) "Añade tu primera suscripción." else "No hay más cobros a la vista."
            fun icono(id: String) = iconos.getOrPut(id) { subs!!.first { it.id == id }.let { pintarFicha(c, it.aspecto, it.nombre, 96) } }
            for (id in ids) gestor.updateAppWidget(id, medidas(gestor.getAppWidgetOptions(id)) { ancho, alto -> dibujar(c, lineas, vacio, hoy, { id -> subs!!.first { it.id == id } }, ::icono, ancho, alto) })
            // a medianoche «Mañana» pasa a ser «Hoy»; sin despertar el móvil
            val medianoche = hoy.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            c.getSystemService(AlarmManager::class.java).setWindow(AlarmManager.RTC, medianoche + 1000, 10 * 60_000, otroDia(c))
        }

        private fun medidas(o: Bundle, dibujar: (Float, Float) -> RemoteViews): RemoteViews {
            @Suppress("DEPRECATION") val tamanos = if (Build.VERSION.SDK_INT >= 31) o.getParcelableArrayList<SizeF>(AppWidgetManager.OPTION_APPWIDGET_SIZES) else null
            if (Build.VERSION.SDK_INT >= 31 && !tamanos.isNullOrEmpty()) return RemoteViews(tamanos.associateWith { dibujar(it.width, it.height) })
            // en vertical, Android da el ancho mínimo y el alto máximo
            return dibujar(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250).toFloat(), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180).toFloat())
        }

        private fun dibujar(c: Context, lineas: List<LineaWidget>, vacio: String, hoy: LocalDate, sub: (String) -> Suscripcion, icono: (String) -> Bitmap, ancho: Float, alto: Float): RemoteViews {
            val v = RemoteViews(c.packageName, R.layout.widget)
            v.setOnClickPendingIntent(android.R.id.background, abrir(c)); v.removeAllViews(R.id.widget_rows)
            v.setTextViewText(R.id.widget_total, dinero(lineas.filter { YearMonth.from(it.dia) == YearMonth.from(hoy) }.sumOf { it.centimos }))
            val letra = maxOf(1f, c.resources.configuration.fontScale)
            // el primero, a todo color; debajo, si caben, lo que queda por pagar y los siguientes
            val libre = alto - 16 - (28 + 70 * letra); val altoTotal = 14 + 18 * letra
            val caben = if (libre < altoTotal) 0 else ((libre - altoTotal) / maxOf(46f, 36 * letra)).toInt().coerceIn(0, MAXIMO)
            // en estrecho no caben los dos: la fecha importa más que el precio
            val estrecho = ancho < 210
            fun cuandoEs(l: LineaWidget) = cuando(l.dia, hoy).let { dia -> when (l.pieza) { Pieza.CADUCA -> "Caduca ${dia.lowercase()}"; Pieza.PRUEBA -> "Fin de prueba ${dia.lowercase()}"; Pieza.FALLIDO -> "Falló · $dia"; Pieza.PENDIENTE -> dia } }
            val primera = lineas.firstOrNull()
            v.setViewVisibility(R.id.widget_hero, if (primera == null) View.GONE else View.VISIBLE)
            if (primera != null) {
                val s = sub(primera.sub); val fondo = vivoDe(s.aspecto) ?: SIN_COLOR; val tinta = tintaSobre(fondo)
                v.setInt(R.id.widget_hero_back, "setColorFilter", fondo.toArgb()); v.setImageViewBitmap(R.id.widget_hero_icon, pintarLogo(c, s.aspecto, s.nombre, 72, tinta))
                for (id in listOf(R.id.widget_hero_title, R.id.widget_hero_price, R.id.widget_hero_when)) v.setTextColor(id, tinta.toArgb())
                v.setTextViewText(R.id.widget_hero_title, primera.nombre); v.setTextViewText(R.id.widget_hero_when, cuandoEs(primera))
                v.setTextViewText(R.id.widget_hero_price, if (primera.pieza == Pieza.CADUCA) "Caduca" else dinero(primera.centimos)); v.setTextViewTextSize(R.id.widget_hero_price, TypedValue.COMPLEX_UNIT_SP, if (estrecho) 21f else 30f)
                v.setOnClickPendingIntent(R.id.widget_hero, abrir(c, Toque.UnCobro(primera.sub, primera.dia)))
            }
            v.setViewVisibility(R.id.widget_sum, if (primera == null || libre < altoTotal) View.GONE else View.VISIBLE)
            v.setTextViewText(R.id.widget_label, if (estrecho) "Quedan" else c.getString(R.string.widget_left))
            for (l in lineas.drop(1).take(caben)) v.addView(R.id.widget_rows, RemoteViews(c.packageName, R.layout.widget_row).apply {
                val sinPrecio = l.pieza == Pieza.CADUCA
                setTextViewText(R.id.widget_title, l.nombre); setTextViewText(R.id.widget_when, cuandoEs(l))
                setTextViewText(R.id.widget_price, if (sinPrecio) "" else dinero(l.centimos)); setViewVisibility(R.id.widget_price, if (estrecho || sinPrecio) View.GONE else View.VISIBLE)
                setImageViewBitmap(R.id.widget_icon, icono(l.sub)); setOnClickPendingIntent(R.id.widget_row, abrir(c, Toque.UnCobro(l.sub, l.dia)))
            })
            v.setViewVisibility(R.id.widget_empty, if (lineas.isEmpty()) View.VISIBLE else View.GONE); v.setTextViewText(R.id.widget_empty, vacio)
            return v
        }
        private fun cuando(dia: LocalDate, hoy: LocalDate) = when (dia) { hoy -> "Hoy"; hoy.plusDays(1) -> "Mañana"; else -> diaCorto(dia) + if (dia.year == hoy.year) "" else " ${dia.year}" }
    }
}
