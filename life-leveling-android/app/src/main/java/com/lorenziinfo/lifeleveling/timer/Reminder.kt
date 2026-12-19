package com.lorenziinfo.lifeleveling.timer

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.lorenziinfo.lifeleveling.MainActivity
import com.lorenziinfo.lifeleveling.R
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Settings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Lembrete diário da Missão Diária. */
object Reminder {
    const val CHANNEL_ID = "lembrete_diario"

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Lembrete da Missão Diária", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Avisa à noite se a Missão Diária ainda não foi concluída"
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun pending(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context, 10, Intent(context, ReminderReceiver::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    fun schedule(context: Context, settings: Settings) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pending(context)
        am.cancel(pi)
        if (!settings.reminderEnabled) return
        var next = LocalDate.now().atTime(settings.reminderHour, settings.reminderMinute)
        if (!next.isAfter(LocalDateTime.now())) next = next.plusDays(1)
        val at = next.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            }
        } catch (e: SecurityException) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        Game.ensureLoaded(context)
        val text = Game.reminderText()
        if (text != null && canNotify(context)) {
            Reminder.createChannel(context)
            val open = PendingIntent.getActivity(
                context, 1,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_IMMUTABLE
            )
            val n = NotificationCompat.Builder(context, Reminder.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("[SISTEMA] A Missão Diária te espera")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(open)
                .build()
            NotificationManagerCompat.from(context).notify(200, n)
        }
        Reminder.schedule(context, Game.data.settings)
        Game.flush()
    }
}

/** Depois que o celular reinicia, os alarmes somem: este receptor agenda de novo. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Game.ensureLoaded(context)
            Reminder.schedule(context, Game.data.settings)
            Daily.schedule(context)
            Game.flush()
        }
    }
}

fun canNotify(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
