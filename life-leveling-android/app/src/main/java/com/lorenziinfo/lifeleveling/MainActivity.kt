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
        setContent {
            LifeLevelingTheme {
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        Game.tick()
    }

    override fun onStop() {
        Game.flush()
        super.onStop()
    }
}
