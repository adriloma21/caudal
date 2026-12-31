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
import com.suscripciones.calendario.CajaDelMovil
import com.suscripciones.calendario.ChargesWidget
import com.suscripciones.calendario.MainActivity
import com.suscripciones.calendario.R
import com.suscripciones.calendario.patrimonio.CifradorDelMovil
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.concurrent.thread

/** Los `id` no cambian: lo que cada uno haya elegido en los ajustes de Android sigue igual. */
private enum class Canal(val id: String, val nombre: String, val importancia: Int) {
    COBROS("charges", "Próximos cobros", NotificationManager.IMPORTANCE_HIGH), SALDOS("balances", "Saldos del banco", NotificationManager.IMPORTANCE_DEFAULT),
    REPASO("review", "Repaso de suscripciones", NotificationManager.IMPORTANCE_DEFAULT),
}
private fun canalDe(t: Toque) = when (t) { is Toque.UnCobro -> Canal.COBROS; Toque.Saldos -> Canal.SALDOS; Toque.Repaso -> Canal.REPASO }

/** Da los avisos que tocan y deja puesta una sola alarma, la del siguiente. */
object Avisador {
    private const val PREGUNTADO = "preguntado"; private const val APUNTES = "avisos"
    private fun prefs(c: Context) = c.getSharedPreferences(APUNTES, Context.MODE_PRIVATE)
    private fun avisar(c: Context) = c.getSystemService(NotificationManager::class.java)

    fun permiso(c: Context, puedePreguntar: Boolean): Permiso = when {
        avisar(c).areNotificationsEnabled() -> Permiso.SI
        Build.VERSION.SDK_INT < 33 || (prefs(c).getBoolean(PREGUNTADO, false) && !puedePreguntar) -> Permiso.NO
        else -> Permiso.PREGUNTAR
    }
    fun preguntado(c: Context) = prefs(c).edit().putBoolean(PREGUNTADO, true).apply()

    private class DelMovil(private val c: Context) : Bandeja {
        override fun quitar(id: Int) = avisar(c).cancel(id)
        override fun dar(id: Int, titulo: String, texto: String, lleva: Toque, sePaga: Boolean) {
            val canal = canalDe(lleva)
            avisar(c).createNotificationChannel(NotificationChannel(canal.id, canal.nombre, canal.importancia))
            val aviso = Notification.Builder(c, canal.id).setSmallIcon(R.drawable.ic_stat_gota).setColor(0xFF101214.toInt()).setContentTitle(titulo).setContentText(texto).setStyle(Notification.BigTextStyle().bigText(texto))
                .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(abrir(c, lleva))
            if (sePaga && lleva is Toque.UnCobro) aviso.addAction(Notification.Action.Builder(null as Icon?, "Pagado", abrir(c, lleva.copy(pagado = id))).build())
            avisar(c).notify(id, aviso.build())
        }
    }
    /** Se puede llamar siempre que algo cambie: solo da los que han tocado desde la última vez. */
    @Synchronized
    fun poner(c: Context) {
        val siguiente = darAvisos(CajaDelMovil(c), CifradorDelMovil("patrimonio"), CajaDelMovil(c, APUNTES), if (avisar(c).areNotificationsEnabled()) DelMovil(c) else null, LocalDateTime.now())
        val reloj = c.getSystemService(AlarmManager::class.java)
        val alarma = PendingIntent.getBroadcast(c, 0, Intent(c, ReceptorAvisos::class.java).setAction("aviso"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (siguiente == null) reloj.cancel(alarma)
        else reloj.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, siguiente.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), alarma)
    }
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

private const val DE_SALDOS = "saldos"; private const val DE_REPASO = "repaso"
/** Abre la app donde diga `t`. La acción distingue un toque de otro. */
fun abrir(c: Context, t: Toque? = null): PendingIntent {
    val i = Intent(c, MainActivity::class.java).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    when (t) {
        null -> i.action = "abrir"
        Toque.Saldos -> i.action = DE_SALDOS
        Toque.Repaso -> i.action = DE_REPASO
        is Toque.UnCobro -> { i.setAction("cobro:${t.sub}|${t.dia}|${t.pagado != null}").putExtra("sub", t.sub).putExtra("dia", "${t.dia}"); t.pagado?.let { i.putExtra("pagado", it) } }
    }
    return PendingIntent.getActivity(c, 0, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
}
fun toqueDe(i: Intent): Toque? = when (i.action) {
    DE_SALDOS -> Toque.Saldos
    DE_REPASO -> Toque.Repaso
    else -> i.getStringExtra("sub")?.let { sub ->
        runCatching { LocalDate.parse(i.getStringExtra("dia")) }.getOrNull()?.let { Toque.UnCobro(sub, it, if (i.hasExtra("pagado")) i.getIntExtra("pagado", 0) else null) }
    }
}
