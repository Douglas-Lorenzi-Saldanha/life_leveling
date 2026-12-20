package com.lorenziinfo.lifeleveling.timer

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.lorenziinfo.lifeleveling.MainActivity
import com.lorenziinfo.lifeleveling.R
import com.lorenziinfo.lifeleveling.backup.Backup
import com.lorenziinfo.lifeleveling.data.BillKind
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.health.HealthSync
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import com.lorenziinfo.lifeleveling.data.applyHealth
import com.lorenziinfo.lifeleveling.data.daysToExpiry
import com.lorenziinfo.lifeleveling.data.expiringItems
import com.lorenziinfo.lifeleveling.data.isExpired
import com.lorenziinfo.lifeleveling.data.money

/**
 * Tarefas diárias do Sistema (todo dia às 9h):
 * avisos de vencimento, backup automático, sincronização do relógio
 * e, aos domingos, o relatório da semana.
 */
object Daily {
    const val CHANNEL_ID = "avisos_sistema"

    fun createChannel(context: Context) {
        val ch = NotificationChannel(CHANNEL_ID, "Avisos do Sistema", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Vencimentos, relatório semanal e backup"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(ch)
    }

    private fun pending(context: Context) = PendingIntent.getBroadcast(
        context, 11, Intent(context, DailyReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun schedule(context: Context) {
        val am = context.getSystemService(AlarmManager::class.java)
        var next = LocalDate.now().atTime(9, 0)
        if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(context))
    }

    @SuppressLint("MissingPermission")
    fun notify(context: Context, id: Int, title: String, text: String) {
        if (!canNotify(context)) return
        createChannel(context)
        val open = PendingIntent.getActivity(
            context, 3,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
    }

    /** Avisa sobre contas que vencem hoje ou amanhã. */
    fun billReminder(context: Context) {
        val due = Game.billsDueSoon()
        if (due.isEmpty()) return
        val today = LocalDate.now()
        val lines = due.joinToString("\n") { d ->
            val quando = if (d.dueDate == today) "vence HOJE" else "vence amanhã"
            val parc = if (d.bill.kind == BillKind.PARCELADA) " (${d.index}/${d.total})" else ""
            "• ${d.bill.name}$parc: ${Game.money(d.bill.amount)}, $quando"
        }
        notify(context, 401, "[SISTEMA] Pagamentos próximos", lines)
    }

    /** Avisa sobre alimentos vencidos e que vencem em até 3 dias. */
    fun foodReminder(context: Context) {
        val list = Game.expiringItems(3)
        if (list.isEmpty()) return
        val expired = list.count { Game.isExpired(it) }
        val lines = list.joinToString("\n") { item ->
            val d = Game.daysToExpiry(item) ?: 0
            when {
                d < 0 -> "☠ ${item.name}: VENCIDO há ${-d} dia(s). Não consuma."
                d == 0L -> "⚠ ${item.name}: vence HOJE"
                else -> "⚠ ${item.name}: vence em $d dia(s)"
            }
        }
        val title = if (expired > 0) "[SISTEMA] $expired alimento(s) vencido(s)" else "[SISTEMA] Alimentos perto de vencer"
        notify(context, 403, title, lines)
    }

    fun weeklyReport(context: Context) {
        val r = Game.weekReport()
        val peso = r.weightDelta?.let { (if (it <= 0) " · Peso ▼ " else " · Peso ▲ ") + Game.fmtKg(kotlin.math.abs(it)) } ?: ""
        val text = "XP: +${r.xp} · Missão Diária: ${r.dailyDone}/7 dias · Treinos: ${r.workouts} (${r.workoutMinutes} min) · " +
            "Estudo: ${r.studyMinutes} min · Gastos: ${Game.money(r.spent)}$peso"
        notify(context, 402, "[SISTEMA] Relatório da semana", text)
    }
}

class DailyReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        Game.ensureLoaded(context)
        Backup.init(context)
        CoroutineScope(Dispatchers.Default).launch {
            try {
                // Relógio (só funciona se o Health Connect permitir leitura em segundo plano)
                val t = withTimeoutOrNull(6000) { HealthSync.readToday(context) }
                withContext(Dispatchers.Main) {
                    if (t != null) Game.applyHealth(t.steps, t.activeKcal, t.weightKg)
                    Daily.billReminder(context)
                    Daily.foodReminder(context)
                    if (LocalDate.now().dayOfWeek == DayOfWeek.SUNDAY) Daily.weeklyReport(context)
                }
                Backup.autoIfDue(context)
                withContext(Dispatchers.Main) {
                    Daily.schedule(context)
                    Game.flush()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
