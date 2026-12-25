package com.lorenziinfo.lifeleveling.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.lorenziinfo.lifeleveling.MainActivity
import com.lorenziinfo.lifeleveling.R
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.ui.AppTheme
import com.lorenziinfo.lifeleveling.data.gold
import com.lorenziinfo.lifeleveling.data.money
import com.lorenziinfo.lifeleveling.data.showMoney

/** Widget da tela inicial: nível, Missão Diária, sequência e Gold. */
class LevelWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Game.ensureLoaded(context)
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        fun refresh(context: Context) {
            StatusWidget.refresh(context)
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, LevelWidget::class.java))
                if (ids.isEmpty()) return
                val v = views(context)
                ids.forEach { manager.updateAppWidget(it, v) }
            }
        }

        private fun bar(done: Int, total: Int, size: Int = 10): String {
            if (total <= 0) return "▱".repeat(size)
            val filled = (done * size / total).coerceIn(0, size)
            return "▰".repeat(filled) + "▱".repeat(size - filled)
        }

        private fun views(context: Context): RemoteViews {
            val d = Game.data
            val p = d.player
            val theme = AppTheme.from(Game.effectiveTheme())
            val daily = Game.dailyToday(d)
            val done = daily.count { Game.isDone(it) }
            val penalties = d.quests.count { it.penalty && it.lastDone == null }

            return RemoteViews(context.packageName, R.layout.widget_level).apply {
                setTextColor(R.id.w_title, theme.accent.toArgb())
                setTextViewText(R.id.w_player, "${p.name} · Nv ${p.level} · Rank ${Game.rank(p.level)} ${Game.prestigeStars(p)}".trim())
                setTextColor(R.id.w_player, theme.text.toArgb())
                setTextViewText(
                    R.id.w_daily,
                    if (penalties > 0) "⚠ $penalties penalidade(s) ativa(s)"
                    else "Missão Diária $done/${daily.size}  ${bar(done, daily.size)}"
                )
                setTextColor(R.id.w_daily, if (penalties > 0) 0xFFFF5C7A.toInt() else if (done == daily.size) 0xFF4ADE80.toInt() else theme.accent.toArgb())
                setTextViewText(R.id.w_streak, "🔥 ${p.streak} dia(s)")
                setTextViewText(R.id.w_gold, "🪙 ${Game.showMoney(Game.gold())}")
                setTextColor(R.id.w_gold, theme.highlight.toArgb())
                val open = PendingIntent.getActivity(
                    context, 5, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                setOnClickPendingIntent(R.id.w_root, open)
            }
        }
    }
}
