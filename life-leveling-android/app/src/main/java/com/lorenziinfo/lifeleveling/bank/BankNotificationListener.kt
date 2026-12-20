package com.lorenziinfo.lifeleveling.bank

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.addPending

/**
 * Recebe as notificações do celular, mas só olha as dos apps de banco listados em [BankNotif.PACKAGES].
 * Todas as outras são ignoradas na hora e nada delas é lido nem guardado.
 */
class BankNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val bank = BankNotif.PACKAGES[sbn.packageName] ?: return
        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = (extras.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
        val parsed = BankNotif.parse(title, text) ?: return
        Game.ensureLoaded(applicationContext)
        Handler(Looper.getMainLooper()).post {
            if (!Game.data.settings.bankReading) return@post
            Game.addPending(parsed, bank)
            Game.flush()
        }
    }
}
