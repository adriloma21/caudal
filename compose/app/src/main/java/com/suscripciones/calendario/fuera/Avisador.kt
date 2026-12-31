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
import com.suscripciones.calendario.cobros.proximoAvisoDeRepaso
import com.suscripciones.calendario.cobros.tocaRepaso
import com.suscripciones.calendario.datos.Datos
import com.suscripciones.calendario.patrimonio.Boveda
import com.suscripciones.calendario.patrimonio.CifradorDelMovil
import com.suscripciones.calendario.patrimonio.proximoAvisoDeSaldos
import com.suscripciones.calendario.patrimonio.sobraElAvisoDeSaldos
import com.suscripciones.calendario.datos.Almacen
import com.suscripciones.calendario.CajaDelMovil
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.concurrent.thread

/** Da los avisos que tocan y deja puesta una sola alarma, la del siguiente. */
object Avisador {
    // el mismo canal que la app web: lo que se cambiara de él en Android sigue igual
    private const val CANAL = "charges"
    private const val VISTO = "visto"; private const val PREGUNTADO = "preguntado"
    private const val CANAL_SALDOS = "balances"; private const val SALDOS_AVISADO = "saldos-avisado"
    private const val CANAL_REPASO = "review"; private const val REPASO_AVISADO = "repaso-avisado"
    // los de los cobros empiezan en 1000
    private const val ID_SALDOS = 1; private const val ID_REPASO = 2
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
        // quien solo usa Patrimonio puede no haber guardado nada de lo demás
        val datos = Almacen(CajaDelMovil(c)).mirar() ?: Datos(); val prefs = prefs(c); val reloj = c.getSystemService(AlarmManager::class.java)
        val alarma = PendingIntent.getBroadcast(c, 0, Intent(c, ReceptorAvisos::class.java).setAction("aviso"), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        if (!avisar(c).areNotificationsEnabled()) { reloj.cancel(alarma); prefs.edit().remove(VISTO).commit(); return }
        val zona = ZoneId.systemDefault(); val ya = System.currentTimeMillis(); val ahora = LocalDateTime.ofInstant(Instant.ofEpochMilli(ya), zona)
        // si se atrasa el reloj del móvil, lo visto no puede quedar en el futuro
        val visto = LocalDateTime.ofInstant(Instant.ofEpochMilli(minOf(prefs.getLong(VISTO, ya), ya)), zona)
        avisar(c).createNotificationChannel(NotificationChannel(CANAL, "Próximos cobros", NotificationManager.IMPORTANCE_HIGH))
        for (a in avisosPorDar(datos.subs, visto, ahora, datos.ajustes.hora)) avisar(c).notify(a.id, dibujar(c, a))
        prefs.edit().putLong(VISTO, ya).commit()
        // una sola alarma: la de lo que llegue antes, un cobro, los saldos o el repaso
        val deSaldos = saldos(c, datos, ahora)
        val siguiente = listOfNotNull(planearAvisos(datos.subs, ahora.toLocalDate(), ahora, datos.ajustes.hora).firstOrNull()?.cuando, deSaldos, repaso(c, datos, ahora, deSaldos)).minOrNull()
        if (siguiente == null) reloj.cancel(alarma)
        else reloj.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, siguiente.atZone(zona).toInstant().toEpochMilli(), alarma)
    }
    /**
     * Recuerda que se pongan al día los bancos si ya toca, y dice cuándo volver a mirar. El patrimonio se abre solo para
     * saber de cuándo es cada saldo: en el aviso no sale ninguna cantidad ni ningún banco.
     */
    private fun saldos(c: Context, datos: Datos, ahora: LocalDateTime): LocalDateTime? {
        val cuentas = if (datos.ajustes.avisarSaldos) Boveda(CajaDelMovil(c), CifradorDelMovil("patrimonio")).leer().patrimonio.cuentas else emptyList()
        val prefs = prefs(c); val hoy = ahora.toLocalDate()
        val avisado = prefs.getString(SALDOS_AVISADO, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        fun proximo(ultimo: LocalDate?) = proximoAvisoDeSaldos(cuentas, datos.ajustes.hora, hoy, ultimo, datos.saldosAplazados)
        // puestos al día, aplazado o apagado: el que estuviera a la vista sobra
        if (sobraElAvisoDeSaldos(cuentas, datos.saldosAplazados, hoy)) avisar(c).cancel(ID_SALDOS)
        val toca = proximo(avisado) ?: return null
        if (toca > ahora) return toca
        avisar(c).createNotificationChannel(NotificationChannel(CANAL_SALDOS, "Saldos del banco", NotificationManager.IMPORTANCE_DEFAULT))
        avisar(c).notify(ID_SALDOS, Notification.Builder(c, CANAL_SALDOS)
            .setSmallIcon(R.drawable.ic_stat_gota).setColor(0xFF101214.toInt()).setContentTitle("Actualiza tus saldos").setContentText("Hace un mes o más que no los pones al día.")
            .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(abrirSaldos(c)).build())
        prefs.edit().putString(SALDOS_AVISADO, "$hoy").commit()
        return proximo(hoy)
    }
    /**
     * Pregunta por las suscripciones si ya toca, sin juntarse con el aviso de los saldos (`deSaldos`: cuándo es el siguiente),
     * y dice cuándo volver a mirar. En el aviso no sale ningún nombre ni ninguna cantidad.
     */
    private fun repaso(c: Context, datos: Datos, ahora: LocalDateTime, deSaldos: LocalDateTime?): LocalDateTime? {
        val prefs = prefs(c); val hoy = ahora.toLocalDate()
        fun fecha(clave: String) = prefs.getString(clave, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        val toca = tocaRepaso(datos.subs, datos.ajustes.repasoCada, datos.repasoDesde, datos.repasoAplazado)
        // ya hecho, aplazado o apagado: el que estuviera a la vista sobra
        if (toca == null || toca > hoy) avisar(c).cancel(ID_REPASO)
        if (toca == null) return null
        val saldos = listOfNotNull(fecha(SALDOS_AVISADO), deSaldos?.toLocalDate())
        fun proximo(avisado: LocalDate?) = proximoAvisoDeRepaso(toca, datos.ajustes.repasoCada, datos.ajustes.hora, hoy, avisado, saldos)
        val cuando = proximo(fecha(REPASO_AVISADO))
        if (cuando > ahora) return cuando
        avisar(c).createNotificationChannel(NotificationChannel(CANAL_REPASO, "Repaso de suscripciones", NotificationManager.IMPORTANCE_DEFAULT))
        avisar(c).notify(ID_REPASO, Notification.Builder(c, CANAL_REPASO)
            .setSmallIcon(R.drawable.ic_stat_gota).setColor(0xFF101214.toInt()).setContentTitle("¿Las sigues usando todas?").setContentText("Toca repasar tus suscripciones.")
            .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(abrirRepaso(c)).build())
        prefs.edit().putString(REPASO_AVISADO, "$hoy").commit()
        return proximo(hoy)
    }
    private fun dibujar(c: Context, a: Aviso): Notification = Notification.Builder(c, CANAL)
        .setSmallIcon(R.drawable.ic_stat_gota).setColor(0xFF101214.toInt()).setContentTitle(a.titulo).setContentText(a.texto).setStyle(Notification.BigTextStyle().bigText(a.texto))
        .setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setContentIntent(abrirCobro(c, a.sub, a.dia))
        .apply { if (a.cobro) addAction(Notification.Action.Builder(null as Icon?, "Pagado", abrirCobro(c, a.sub, a.dia, a.id)).build()) }.build()
    /** Android no lo quita solo al tocar uno de sus botones. */
    fun quitar(c: Context, id: Int) = avisar(c).cancel(id)
}

private const val ACCION_SALDOS = "saldos"
private fun abrirSaldos(c: Context): PendingIntent =
    PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).setAction(ACCION_SALDOS).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
/** Se ha tocado el aviso de los saldos. */
fun esDeSaldos(i: Intent) = i.action == ACCION_SALDOS && i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

private const val ACCION_REPASO = "repaso"
private fun abrirRepaso(c: Context): PendingIntent =
    PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java).setAction(ACCION_REPASO).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
/** Se ha tocado el aviso del repaso. */
fun esDeRepaso(i: Intent) = i.action == ACCION_REPASO && i.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

/** La alarma de un aviso y lo que obliga a ponerla otra vez: reiniciar, actualizar la app o cambiar la hora del móvil. */
class ReceptorAvisos : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val fin = goAsync()
        thread { try { Avisador.poner(c.applicationContext); ChargesWidget.refrescar(c.applicationContext) } finally { fin.finish() } }
    }
}

/** Lo que se tocó fuera de la app. `pagado`: el aviso cuyo botón se tocó. */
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
