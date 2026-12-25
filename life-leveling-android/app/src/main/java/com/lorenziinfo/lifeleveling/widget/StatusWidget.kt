package com.lorenziinfo.lifeleveling.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import com.lorenziinfo.lifeleveling.MainActivity
import com.lorenziinfo.lifeleveling.R
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.ui.AppTheme

/** Widget "Status": a janela de status do Jogador na tela inicial (foto, nível, HP, XP e atributos). */
class StatusWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        Game.ensureLoaded(context)
        ids.forEach { manager.updateAppWidget(it, views(context)) }
    }

    companion object {
        fun refresh(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, StatusWidget::class.java))
                if (ids.isEmpty()) return
                val v = views(context)
                ids.forEach { manager.updateAppWidget(it, v) }
            }
        }

        private val STAT_IDS = mapOf(
            Stat.FORCA to Triple(R.id.ws_forca_label, R.id.ws_forca_value, R.id.ws_forca_bar),
            Stat.AGILIDADE to Triple(R.id.ws_agilidade_label, R.id.ws_agilidade_value, R.id.ws_agilidade_bar),
            Stat.VITALIDADE to Triple(R.id.ws_vitalidade_label, R.id.ws_vitalidade_value, R.id.ws_vitalidade_bar),
            Stat.INTELIGENCIA to Triple(R.id.ws_inteligencia_label, R.id.ws_inteligencia_value, R.id.ws_inteligencia_bar),
            Stat.DISCIPLINA to Triple(R.id.ws_disciplina_label, R.id.ws_disciplina_value, R.id.ws_disciplina_bar)
        )

        /** Foto do Jogador com os cantos cortados (estilo das janelas do Sistema). */
        private fun avatar(): Bitmap? = runCatching {
            val f = Game.avatarFile()
            if (!f.exists()) return null
            val src = BitmapFactory.decodeFile(f.path) ?: return null
            val size = 160
            val scaled = Bitmap.createScaledBitmap(src, size, size, true)
            val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(out)
            val cut = size * 0.14f
            val path = Path().apply {
                moveTo(cut, 0f); lineTo(size - cut, 0f); lineTo(size.toFloat(), cut); lineTo(size.toFloat(), size - cut)
                lineTo(size - cut, size.toFloat()); lineTo(cut, size.toFloat()); lineTo(0f, size - cut); lineTo(0f, cut); close()
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            c.drawPath(path, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            c.drawBitmap(scaled, 0f, 0f, paint)
            out
        }.getOrNull()

        private fun views(context: Context): RemoteViews {
            val d = Game.data
            val p = d.player
            val theme = AppTheme.from(Game.effectiveTheme())
            val need = Game.xpToNext(p.level)
            val daily = Game.dailyToday(d)
            val done = daily.count { Game.isDone(it) }
            return RemoteViews(context.packageName, R.layout.widget_status).apply {
                setTextColor(R.id.ws_title, theme.accent.toArgb())
                setTextViewText(R.id.ws_name, "${p.name} ${Game.prestigeStars(p)}".trim())
                setTextColor(R.id.ws_name, theme.text.toArgb())
                setTextViewText(R.id.ws_job, "Título: ${Game.displayTitle()}")
                setTextViewText(R.id.ws_level, "${p.level}")
                setTextColor(R.id.ws_level, theme.accent.toArgb())
                setTextViewText(R.id.ws_rank, "Rank ${Game.rank(p.level)}")
                avatar()?.let { setImageViewBitmap(R.id.ws_avatar, it) }

                setProgressBar(R.id.ws_hp_bar, Game.MAX_HP, d.hp.coerceIn(0, Game.MAX_HP), false)
                setTextViewText(R.id.ws_hp_text, "${d.hp}/${Game.MAX_HP}")
                setProgressBar(R.id.ws_xp_bar, need, p.xp.coerceIn(0, need), false)
                setTextViewText(R.id.ws_xp_text, "${p.xp}/$need")

                Stat.entries.forEach { s ->
                    val (label, value, bar) = STAT_IDS.getValue(s)
                    val v = p.stats[s] ?: 1
                    val next = Game.statXpToNext(v)
                    setTextViewText(label, s.short)
                    setTextViewText(value, "$v")
                    setProgressBar(bar, next, (p.statXp[s] ?: 0).coerceIn(0, next), false)
                }

                val penalties = d.quests.count { it.penalty && it.lastDone == null }
                setTextViewText(
                    R.id.ws_footer,
                    when {
                        penalties > 0 -> "⚠ $penalties penalidade(s) ativa(s) · 🔥 ${p.streak}"
                        p.freePoints > 0 -> "Missão Diária $done/${daily.size} · ${p.freePoints} ponto(s) livre(s)"
                        else -> "Missão Diária $done/${daily.size} · 🔥 ${p.streak} dia(s)"
                    }
                )
                setTextColor(R.id.ws_footer, if (penalties > 0) 0xFFFF5C7A.toInt() else if (daily.isNotEmpty() && done == daily.size) 0xFF4ADE80.toInt() else theme.accent.toArgb())
                val open = PendingIntent.getActivity(
                    context, 6, Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                setOnClickPendingIntent(R.id.ws_root, open)
            }
        }
    }
}
