package com.suscripciones.calendario.fuera

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import com.suscripciones.calendario.ChargesWidget
import com.suscripciones.calendario.MainActivity
import com.suscripciones.calendario.R
import com.suscripciones.calendario.cobros.Aviso
import com.suscripciones.calendario.cobros.avisosPorDar
import com.suscripciones.calendario.cobros.planearAvisos
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.datos.CajaDelMovil
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.concurrent.thread

/** PREGUNTAR: todavía se puede pedir. NO: Android ya no deja preguntar, solo cambiarlo en sus ajustes. */
enum class Permiso { SI, NO, PREGUNTAR }

/** Da los avisos que tocan y deja puesta una sola alarma, la del siguiente. */
object Avisador {
    // el mismo canal que la app web: lo que se cambiara de él en Android sigue igual
    private const val CANAL = "charges"
    private const val VISTO = "visto"; private const val PREGUNTADO = "preguntado"
    private fun prefs(c: Context) = c.getSharedPreferences("avisos", Context.MODE_PRIVATE)
    private fun avisar(c: Context) = c.getSystemService(NotificationManager::class.java)

    fun permiso(c: Context, puedePreguntar: Boolean): Permiso = when {
        avisar(c).areNotificationsEnabled() -> Permiso.SI
        Build.VERSION.SDK_INT < 33 || (prefs(c).getBoolean(PREGUNTADO, false) && !puedePreguntar) -> Permiso.NO
        else -> Permiso.PREGUNTAR
    }
    fun preguntado(c: Context) = prefs(c).edit().putBoolean(PREGUNTADO, true).apply()

    /** Se puede llamar siempre que algo cambie: solo da los que han tocado desde la última vez. */
    @Synchronized
    fun poner(c: Context) {
        val datos = Almacen(CajaDelMovil(c)).mirar(); val prefs = prefs(c); val reloj = c.getSystemService(AlarmManager::class.java)
        val alarma = PendingIntent.getBroadcast(c, 0, Intent(c, ReceptorAvisos::class.java).setAction("aviso"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (datos == null || !avisar(c).areNotificationsEnabled()) { reloj.cancel(alarma); prefs.edit().remove(VISTO).commit(); return }
        val zona = ZoneId.systemDefault(); val ya = System.currentTimeMillis(); val ahora = LocalDateTime.ofInstant(Instant.ofEpochMilli(ya), zona)
        // si se atrasa el reloj del móvil, lo visto no puede quedar en el futuro
        val visto = LocalDateTime.ofInstant(Instant.ofEpochMilli(minOf(prefs.getLong(VISTO, ya), ya)), zona)
        avisar(c).createNotificationChannel(NotificationChannel(CANAL, "Próximos cobros", NotificationManager.IMPORTANCE_HIGH))
        for (a in avisosPorDar(datos.subs, visto, ahora, datos.hora)) avisar(c).notify(a.id, dibujar(c, a))
        prefs.edit().putLong(VISTO, ya).commit()
        val siguiente = planearAvisos(datos.subs, ahora.toLocalDate(), ahora, datos.hora).firstOrNull()
        if (siguiente == null) reloj.cancel(alarma)
        else reloj.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, siguiente.cuando.atZone(zona).toInstant().toEpochMilli(), alarma)
    }
    private fun dibujar(c: Context, a: Aviso): Notification = Notification.Builder(c, CANAL)
        .setSmallIcon(R.drawable.ic_stat_calendar).setColor(0xFF101214.toInt()).setContentTitle(a.titulo).setContentText(a.texto).setStyle(Notification.BigTextStyle().bigText(a.texto))
        .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(abrirCobro(c, a.sub, a.dia))
        .apply { if (a.cobro) addAction(Notification.Action.Builder(null as Icon?, "Pagado", abrirCobro(c, a.sub, a.dia, a.id)).build()) }.build()
    /** Android no lo quita solo al tocar uno de sus botones. */
    fun quitar(c: Context, id: Int) = avisar(c).cancel(id)
}

/** La alarma de un aviso y lo que obliga a ponerla otra vez: reiniciar, actualizar la app o cambiar la hora del móvil. */
class ReceptorAvisos : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val fin = goAsync()
        thread { try { Avisador.poner(c.applicationContext); ChargesWidget.refrescar(c.applicationContext) } finally { fin.finish() } }
    }
}

/** Lo que se tocó fuera de la app. `pagado`: el aviso cuyo botón se tocó. */
class Toque(val sub: String, val dia: LocalDate, val pagado: Int?)

/** Abre la app en la ficha de ese cobro, si se indica. La acción distingue un toque de otro. */
fun abrirCobro(c: Context, sub: String? = null, dia: LocalDate? = null, pagado: Int? = null): PendingIntent {
    val i = Intent(c, MainActivity::class.java).setAction("cobro:$sub|$dia|${pagado != null}").setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (sub != null) i.putExtra("sub", sub).putExtra("dia", dia.toString())
    if (pagado != null) i.putExtra("pagado", pagado)
    return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}
fun toqueDe(i: Intent): Toque? {
    // al volver desde «recientes», Android repite el toque anterior
    if (i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    val dia = i.getStringExtra("dia")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    return Toque(i.getStringExtra("sub") ?: return null, dia ?: return null, if (i.hasExtra("pagado")) i.getIntExtra("pagado", 0) else null)
}
