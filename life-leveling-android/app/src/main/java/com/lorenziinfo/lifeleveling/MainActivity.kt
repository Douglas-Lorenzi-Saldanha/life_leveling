package com.lorenziinfo.lifeleveling

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.timer.Reminder
import com.lorenziinfo.lifeleveling.timer.TimerAlarm
import com.lorenziinfo.lifeleveling.ui.AppRoot
import com.lorenziinfo.lifeleveling.ui.LifeLevelingTheme

class MainActivity : ComponentActivity() {
    private val failHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /** Modo foco rígido: se ainda estiver fora do app (com a tela ligada), o bloco falha. */
    private val failCheck = object : Runnable {
        override fun run() {
            val t = Game.data.timer
            if (!(t.strict && t.phase == com.lorenziinfo.lifeleveling.data.TimerPhase.FOCO && !t.paused)) return
            val pm = getSystemService(android.os.PowerManager::class.java)
            if (!pm.isInteractive) {
                // Tela desligada (celular guardado) não conta: confere de novo depois.
                failHandler.postDelayed(this, 5000)
                return
            }
            Game.failFocus()
            com.lorenziinfo.lifeleveling.timer.Daily.notify(
                this@MainActivity, 404, "[SISTEMA] Bloco de foco falhou", "Você saiu do app durante o foco. Volte e comece outro bloco."
            )
        }
    }

    override fun onStart() {
        super.onStart()
        failHandler.removeCallbacks(failCheck)
        androidx.core.app.NotificationManagerCompat.from(this).cancel(404)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Game.init(this)
        TimerAlarm.createChannel(this)
        Reminder.createChannel(this)
        com.lorenziinfo.lifeleveling.timer.Daily.createChannel(this)
        setContent {
            LifeLevelingTheme {
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Game.tick()
        // Backup automático também ao abrir o app (caso o MIUI tenha bloqueado o aviso das 9h)
        Thread { com.lorenziinfo.lifeleveling.backup.Backup.autoIfDue(applicationContext) }.start()
    }

    override fun onStop() {
        val t = Game.data.timer
        if (t.strict && t.phase == com.lorenziinfo.lifeleveling.data.TimerPhase.FOCO && !t.paused) {
            val pm = getSystemService(android.os.PowerManager::class.java)
            if (pm.isInteractive) {
                com.lorenziinfo.lifeleveling.timer.Daily.notify(
                    this, 404, "[SISTEMA] Volte em 10 segundos!", "Modo foco rígido: sair do app faz o bloco falhar."
                )
            }
            failHandler.postDelayed(failCheck, 10_000)
        }
        Game.flush()
        super.onStop()
    }
}
