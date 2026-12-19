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

/**
 * Agenda avisos no fim do bloco de foco e no fim da pausa,
 * para tocar mesmo com o app fechado ou a tela apagada.
 */
object TimerAlarm {
    const val CHANNEL_ID = "timer_sistema"
    private const val REQ_FOCUS_END = 1
    private const val REQ_BREAK_END = 2

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL_ID, "Timer de foco", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Avisa quando um bloco de foco ou uma pausa termina"
            enableVibration(true)
        }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    /** Agenda o fim do foco e, em seguida, o fim da pausa. */
    fun scheduleBlock(context: Context, focusEndAt: Long, breakMs: Long, label: String) {
        set(context, REQ_FOCUS_END, focusEndAt, "[SISTEMA] Bloco concluído", "$label: hora da pausa. Levante e beba água.")
        set(context, REQ_BREAK_END, focusEndAt + breakMs, "[SISTEMA] Pausa encerrada", "Volte e inicie o próximo bloco.")
    }

    fun scheduleBreakEnd(context: Context, breakEndAt: Long) {
        cancelOne(context, REQ_FOCUS_END)
        set(context, REQ_BREAK_END, breakEndAt, "[SISTEMA] Pausa encerrada", "Volte e inicie o próximo bloco.")
    }

    fun cancel(context: Context) {
        cancelOne(context, REQ_FOCUS_END)
        cancelOne(context, REQ_BREAK_END)
    }

    private fun intent(context: Context, req: Int, title: String = "", text: String = ""): PendingIntent {
        val i = Intent(context, TimerAlarmReceiver::class.java)
            .putExtra("title", title)
            .putExtra("text", text)
            .putExtra("id", req)
        return PendingIntent.getBroadcast(
            context, req, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** Aviso avulso (ex.: fim do jejum). */
    fun scheduleNotice(context: Context, req: Int, at: Long, title: String, text: String) = set(context, req, at, title, text)

    fun cancelNotice(context: Context, req: Int) = cancelOne(context, req)

    private fun set(context: Context, req: Int, at: Long, title: String, text: String) {
        val am = context.getSystemService(AlarmManager::class.java)
        val pi = intent(context, req, title, text)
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

    private fun cancelOne(context: Context, req: Int) {
        context.getSystemService(AlarmManager::class.java).cancel(intent(context, req))
    }
}

class TimerAlarmReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        TimerAlarm.createChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return

        val open = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, TimerAlarm.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(intent.getStringExtra("title") ?: "[SISTEMA]")
            .setContentText(intent.getStringExtra("text") ?: "")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        NotificationManagerCompat.from(context).notify(100 + intent.getIntExtra("id", 0), notification)
    }
}
