package com.lorenziinfo.lifeleveling.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.lorenziinfo.lifeleveling.R
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.ui.Sys

/** Widget pequeno: nível, Missão Diária, sequência e Gold. */
class LevelWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Game.ensureLoaded(context)
        Game.tick()
        ids.forEach { show(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) {
        Game.ensureLoaded(context)
        show(context, manager, id)
    }

    companion object {
        /** Redesenha todos os widgets do app. */
        fun refresh(context: Context) {
            StatusWidget.refresh(context)
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                manager.getAppWidgetIds(ComponentName(context, LevelWidget::class.java)).forEach { show(context, manager, it) }
            }
        }

        private fun show(context: Context, manager: AppWidgetManager, id: Int) {
            val (w, h) = WidgetArt.size(manager, id, 293, 104)
            manager.updateAppWidget(id, views(context, w, h))
        }

        internal fun views(context: Context, w: Int, h: Int): RemoteViews =
            RemoteViews(context.packageName, R.layout.widget_level).apply {
                setInt(R.id.w_root, "setBackgroundResource", 0)
                setViewVisibility(R.id.w_loading, View.GONE)
                setImageViewBitmap(R.id.w_frame, WidgetArt.frame(context, w, h, Sys.Blue))
                setImageViewBitmap(R.id.w_hud, WidgetArt.levelHud(context, w))
                setContentDescription(R.id.w_hud, "${Game.data.player.name}, nível ${Game.data.player.level}")
                setOnClickPendingIntent(R.id.w_root, StatusWidget.openApp(context, 5))
            }
    }
}
