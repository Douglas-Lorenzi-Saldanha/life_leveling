package com.lorenziinfo.lifeleveling.timer

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.lorenziinfo.lifeleveling.MainActivity
import com.lorenziinfo.lifeleveling.R
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.TimerPhase
import com.lorenziinfo.lifeleveling.data.TimerState
import com.lorenziinfo.lifeleveling.ui.formatMs

/**
 * Mantém o timer vivo com uma notificação fixa (como um app de música),
 * para o MIUI não fechar o app no meio do bloco.
 */
class TimerService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var lastKey = ""

    private val loop = object : Runnable {
        @SuppressLint("MissingPermission")
        override fun run() {
            Game.ensureLoaded(this@TimerService)
            Game.tick()
            val t = Game.data.timer
            if (t.phase == TimerPhase.PARADO) {
                ServiceCompat.stopForeground(this@TimerService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                stopSelf()
                return
            }
            val key = "${t.phase}-${t.paused}-${t.endAt}"
            if (key != lastKey) {
                lastKey = key
                if (canNotify(this@TimerService)) {
                    NotificationManagerCompat.from(this@TimerService).notify(NOTIF_ID, build(t))
                }
            }
            handler.postDelayed(this, 1000)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Game.ensureLoaded(this)
        createChannel(this)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else 0
        ServiceCompat.startForeground(this, NOTIF_ID, build(Game.data.timer), type)
        lastKey = ""
        handler.removeCallbacks(loop)
        handler.post(loop)
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        handler.removeCallbacks(loop)
        super.onDestroy()
    }

    private fun build(t: TimerState): Notification {
        val open = PendingIntent.getActivity(
            this, 2,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE
        )
        val phase = if (t.phase == TimerPhase.PAUSA) "PAUSA" else "FOCO"
        val b = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setContentIntent(open)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        if (t.paused) {
            b.setContentTitle("⏸ $phase pausado · ${t.label}")
                .setContentText("Restam ${formatMs(t.pausedRemainingMs)}. Toque para continuar.")
                .setShowWhen(false)
        } else {
            b.setContentTitle("$phase · ${t.label}")
                .setContentText(
                    if (t.phase == TimerPhase.PAUSA) "Pausa: levante e beba água. Nada de deitar."
                    else "Foco até o fim. Celular longe."
                )
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
                .setWhen(t.endAt)
                .setShowWhen(true)
        }
        return b.build()
    }

    companion object {
        private const val CHANNEL_ID = "timer_andamento"
        private const val NOTIF_ID = 300

        fun createChannel(context: Context) {
            val channel = NotificationChannel(CHANNEL_ID, "Timer em andamento", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Mostra o tempo restante do bloco"
                setShowBadge(false)
            }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, TimerService::class.java))
        }
    }
}
