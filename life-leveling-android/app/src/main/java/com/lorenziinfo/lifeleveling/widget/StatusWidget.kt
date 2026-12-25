package com.lorenziinfo.lifeleveling.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.lorenziinfo.lifeleveling.MainActivity
import com.lorenziinfo.lifeleveling.R
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Quest
import com.lorenziinfo.lifeleveling.data.completeFromWidget
import com.lorenziinfo.lifeleveling.data.widgetQuests
import com.lorenziinfo.lifeleveling.ui.Sys

/** Widget "Status": a janela de status e a Missão Diária (depois dela, as outras quests). */
open class StatusWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Game.ensureLoaded(context)
        Game.tick() // virada de dia com o app parado
        ids.forEach { show(context, manager, it) }
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle?) {
        Game.ensureLoaded(context)
        show(context, manager, id)
    }

    companion object {
        private const val ROW = 25

        fun refresh(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                listOf(StatusWidget::class.java, StatusWidgetLarge::class.java).forEach { c ->
                    manager.getAppWidgetIds(ComponentName(context, c)).forEach { show(context, manager, it) }
                }
            }
        }

        private fun show(context: Context, manager: AppWidgetManager, id: Int) {
            val (w, h) = WidgetArt.size(manager, id, 293, if (large(manager, id)) 358 else 260)
            manager.updateAppWidget(id, views(context, w, h))
        }

        private fun large(manager: AppWidgetManager, id: Int) =
            manager.getAppWidgetInfo(id)?.provider?.className == StatusWidgetLarge::class.java.name

        internal fun views(context: Context, w: Int, h: Int): RemoteViews {
            val list = Game.widgetQuests()
            val p = Game.data.player
            return RemoteViews(context.packageName, R.layout.widget_status).apply {
                setInt(R.id.ws_root, "setBackgroundResource", 0)
                setViewVisibility(R.id.ws_loading, View.GONE)
                setImageViewBitmap(R.id.ws_frame, WidgetArt.frame(context, w, h, Sys.Blue))
                setImageViewBitmap(R.id.ws_hud, WidgetArt.statusHud(context, w, h, list))
                setContentDescription(R.id.ws_hud, "${p.name}, nível ${p.level}, HP ${Game.data.hp} de ${Game.MAX_HP}. ${list.title}")
                setOnClickPendingIntent(R.id.ws_root, openApp(context, 6))

                removeAllViews(R.id.ws_rows)
                val fit = ((h - 2 * WidgetArt.PAD_V - WidgetArt.hudHeight(h)) / ROW).coerceAtLeast(1)
                val quests = list.quests
                // se não couber tudo, a última linha diz quantas faltam
                val shown = if (quests.size > fit) quests.take(fit - 1) else quests
                shown.forEach { addView(R.id.ws_rows, questRow(context, it)) }
                when {
                    quests.size > shown.size -> addView(R.id.ws_rows, message(context, "+${quests.size - shown.size} quest(s) no app", Sys.Muted))
                    quests.isEmpty() && list.dailyCleared -> addView(R.id.ws_rows, message(context, "Missão concluída! Volte amanhã.", Sys.Green))
                    quests.isEmpty() -> addView(R.id.ws_rows, message(context, "Nenhuma quest ativa. Toque para criar.", Sys.Muted))
                }
            }
        }

        private fun questRow(context: Context, q: Quest): RemoteViews {
            val done = Game.isDone(q)
            val name = q.title.removePrefix("PENALIDADE: ")
            return RemoteViews(context.packageName, R.layout.widget_quest_row).apply {
                val box = if (done) Sys.Green else if (q.penalty) Sys.Red else Sys.Blue
                setImageViewBitmap(R.id.wq_check, WidgetArt.check(context, done, box))
                setTextViewText(R.id.wq_title, if (q.times > 1) "$name (${Game.questCount(q)}/${q.times})" else name)
                setTextColor(R.id.wq_title, (if (done) Sys.Muted else if (q.penalty) Sys.Red else Sys.Text).toArgb())
                setTextViewText(R.id.wq_xp, "+${q.difficulty.xp} XP")
                setTextColor(R.id.wq_xp, (if (done) Sys.Muted else Sys.Gold).toArgb())
                setContentDescription(R.id.wq_check, if (done) "Concluída: $name" else "Concluir: $name")
                if (!done) setOnClickPendingIntent(
                    R.id.wq_check,
                    PendingIntent.getBroadcast(
                        context, 7,
                        Intent(context, WidgetActionReceiver::class.java).setData(Uri.parse("lifeleveling://quest/${q.id}")),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                )
            }
        }

        private fun message(context: Context, s: String, c: Color) =
            RemoteViews(context.packageName, R.layout.widget_quest_row).apply {
                setViewVisibility(R.id.wq_check, View.GONE)
                setViewVisibility(R.id.wq_xp, View.GONE)
                setTextViewText(R.id.wq_title, s)
                setTextColor(R.id.wq_title, c.toArgb())
            }

        internal fun openApp(context: Context, code: Int): PendingIntent = PendingIntent.getActivity(
            context, code, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }
}

/** O mesmo widget em 4x4: foto maior, progresso dos atributos e mais quests. */
class StatusWidgetLarge : StatusWidget()

/** Toque na caixa de uma quest do widget: conclui e salva na hora. */
class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.data?.lastPathSegment?.toLongOrNull() ?: return
        Game.ensureLoaded(context)
        Game.tick()
        Game.completeFromWidget(id)
        Game.flush() // grava e redesenha os widgets
    }
}
