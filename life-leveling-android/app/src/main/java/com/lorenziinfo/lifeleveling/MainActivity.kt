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
        Game.flush()
        super.onStop()
    }
}
