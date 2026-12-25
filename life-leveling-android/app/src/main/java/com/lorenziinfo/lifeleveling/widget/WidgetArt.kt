package com.lorenziinfo.lifeleveling.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.WidgetQuests
import com.lorenziinfo.lifeleveling.data.gold
import com.lorenziinfo.lifeleveling.data.showMoney
import com.lorenziinfo.lifeleveling.ui.SYS_ICONS
import com.lorenziinfo.lifeleveling.ui.Sys
import com.lorenziinfo.lifeleveling.ui.icon

/**
 * Desenha as janelas do Sistema para os widgets, com o mesmo visual das telas
 * (SystemPanel, SystemTitle, SystemBar e SysIcon). Widgets não rodam Compose,
 * então aqui é tudo Canvas. Medidas em dp.
 */
internal object WidgetArt {
    /** Espaço entre a borda do widget e o conteúdo (igual ao padding dos layouts). */
    const val PAD_H = 15
    const val PAD_V = 13

    private val glowOn: Boolean get() = !Game.data.settings.a11y.highContrast

    /** Tamanho do widget em dp (celular em pé). */
    fun size(manager: AppWidgetManager, id: Int, defW: Int, defH: Int): Pair<Int, Int> {
        val o = manager.getAppWidgetOptions(id)
        val w = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH) ?: 0
        val h = o?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT) ?: 0
        return (if (w > 0) w.coerceIn(180, 500) else defW) to (if (h > 0) h.coerceIn(80, 600) else defH)
    }

    private inline fun bitmap(context: Context, w: Int, h: Int, draw: Canvas.() -> Unit): Bitmap {
        val k = context.resources.displayMetrics.density
        val b = Bitmap.createBitmap((w * k).toInt().coerceAtLeast(1), (h * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        Canvas(b).apply { scale(k, k); draw() }
        return b
    }

    // ------------------------------------------------------------- peças

    private fun fill(c: Color) = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = c.toArgb() }
    private fun stroke(c: Color, w: Float) = fill(c).apply { style = Paint.Style.STROKE; strokeWidth = w }

    private fun cutRect(r: RectF, cut: Float) = Path().apply {
        moveTo(r.left + cut, r.top); lineTo(r.right - cut, r.top); lineTo(r.right, r.top + cut)
        lineTo(r.right, r.bottom - cut); lineTo(r.right - cut, r.bottom); lineTo(r.left + cut, r.bottom)
        lineTo(r.left, r.bottom - cut); lineTo(r.left, r.top + cut); close()
    }

    private fun font(weight: Int, mono: Boolean = false): Typeface {
        val base = if (mono) Typeface.MONOSPACE else Typeface.DEFAULT
        return if (Build.VERSION.SDK_INT >= 28) Typeface.create(base, weight, false)
        else Typeface.create(base, if (weight >= 600) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun text(c: Color, size: Float, weight: Int = 400, mono: Boolean = false, spacing: Float = 0f, glow: Color? = null, radius: Float = 4f) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = c.toArgb(); textSize = size; typeface = font(weight, mono); letterSpacing = spacing
            isSubpixelText = true
            if (glow != null && glowOn) setShadowLayer(radius, 0f, 0f, glow.copy(alpha = 0.8f).toArgb())
        }

    /** Escreve na linha de base [y]; se passar de [max], diminui um pouco a letra e, em último caso, corta com reticências. */
    private fun Canvas.write(s: String, x: Float, y: Float, p: TextPaint, max: Float = Float.MAX_VALUE) {
        val min = p.textSize * 0.8f
        while (p.measureText(s) > max && p.textSize > min) p.textSize -= 0.5f
        val t = if (p.measureText(s) <= max) s else TextUtils.ellipsize(s, p, max.coerceAtLeast(0f), TextUtils.TruncateAt.END).toString()
        drawText(t, x, y, p)
    }

    private fun Canvas.icon(name: String, x: Float, y: Float, size: Float, glow: Color) {
        val path = PathParser().parsePathString(SYS_ICONS[name] ?: SYS_ICONS.getValue("caixa")).toPath().asAndroidPath()
        save()
        translate(x, y); scale(size / 960f, size / 960f); translate(0f, 960f)
        if (glowOn) listOf(0.10f to 95f, 0.22f to 52f, 0.5f to 24f).forEach { (a, w) ->
            drawPath(path, stroke(glow.copy(alpha = a), w).apply { strokeJoin = Paint.Join.ROUND })
        }
        drawPath(path, fill(Sys.Text))
        restore()
    }

    /** Barra em cápsula, como a de HP e XP da tela de Status. */
    private fun Canvas.bar(x: Float, y: Float, w: Float, h: Float, value: Float, c: Color) {
        val r = RectF(x, y, x + w, y + h)
        if (glowOn) drawRoundRect(r, h, h, stroke(c.copy(alpha = 0.18f), 3f))
        drawRoundRect(r, h, h, stroke(Sys.Text.copy(alpha = 0.85f), 1.1f))
        val v = if (value.isNaN()) 0f else value.coerceIn(0f, 1f)
        if (v <= 0f) return
        val inW = w - 5f
        val f = RectF(x + 2.5f, y + 2.5f, x + 2.5f + maxOf(inW * v, h - 5f), y + h - 2.5f)
        if (glowOn) drawRoundRect(f, h, h, stroke(c.copy(alpha = 0.3f), 2f))
        drawRoundRect(f, h, h, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(f.left, 0f, f.right, 0f, c.toArgb(), lerp(c, Color.White, 0.55f).toArgb(), Shader.TileMode.CLAMP)
        })
    }

    /** Título da janela: quadrado com "!" e o nome centralizado na faixa. */
    private fun Canvas.title(s: String, w: Float, a: Color) {
        val box = RectF(0.7f, 0.7f, 20.7f, 20.7f)
        drawRoundRect(box, 4f, 4f, fill(a.copy(alpha = 0.12f)))
        drawRoundRect(box, 4f, 4f, stroke(a, 1.2f))
        write("!", 10.7f, 15.6f, text(a, 13f, 900, glow = a).apply { textAlign = Paint.Align.CENTER })
        val r = RectF(27f, 0.7f, w - 0.7f, 20.7f)
        val path = cutRect(r, 5f)
        drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(r.left, 0f, r.right, 0f, intArrayOf(a.copy(alpha = 0.05f).toArgb(), a.copy(alpha = 0.20f).toArgb(), a.copy(alpha = 0.05f).toArgb()), null, Shader.TileMode.CLAMP)
        })
        drawPath(path, stroke(a.copy(alpha = 0.75f), 1f))
        write(s, r.centerX(), 15f, text(Sys.Text, 12f, 700, spacing = 0.23f, glow = a, radius = 3.5f).apply { textAlign = Paint.Align.CENTER })
    }

    /** Divisória com o título no meio; a sequência de dias fica à direita. */
    private fun Canvas.divider(s: String, y: Float, w: Float, a: Color, streak: Int) {
        val sp = text(Sys.Orange, 11f, 700)
        val st = "$streak"
        val sw = sp.measureText(st)
        write(st, w - sw, y + 11.5f, sp)
        icon("fogo", w - sw - 15f, y + 1f, 13f, Sys.Orange)
        val end = w - sw - 20f
        val p = text(a, 11f, 700, spacing = 0.13f, glow = a, radius = 3f)
        val tw = p.measureText(s)
        val x = (end - tw) / 2
        write(s, x, y + 11.5f, p)
        fun line(x1: Float, x2: Float, c1: Int, c2: Int) = drawRect(x1, y + 7f, x2, y + 8f, Paint().apply { shader = LinearGradient(x1, 0f, x2, 0f, c1, c2, Shader.TileMode.CLAMP) })
        if (x > 10f) {
            line(0f, x - 6f, 0, a.toArgb())
            line(x + tw + 5f, end, a.toArgb(), 0)
        }
    }

    private fun Canvas.avatar(y: Float, s: Float) {
        val r = RectF(0f, y, s, y + s)
        drawRect(r, fill(Sys.PanelDark))
        val photo = runCatching { Game.avatarFile().takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) } }.getOrNull()
        if (photo != null) {
            val side = minOf(photo.width, photo.height)
            val l = (photo.width - side) / 2; val t = (photo.height - side) / 2
            drawBitmap(photo, Rect(l, t, l + side, t + side), r, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        } else icon("status", s * 0.15f, y + s * 0.15f, s * 0.7f, Sys.Blue)
        drawRect(r, stroke(Sys.BlueDim, 1f))
        val p = stroke(Sys.Blue, 2f); val l = s * 0.24f
        fun corner(x: Float, cy: Float, dx: Int, dy: Int) { drawLine(x - dx, cy, x + dx * l, cy, p); drawLine(x, cy - dy, x, cy + dy * l, p) }
        corner(1f, y + 1f, 1, 1); corner(s - 1f, y + 1f, -1, 1); corner(1f, y + s - 1f, 1, -1); corner(s - 1f, y + s - 1f, -1, -1)
    }

    // ------------------------------------------------------- partes prontas

    /** Janela do Sistema: cantos chanfrados, borda dupla com brilho e degradê. */
    fun frame(context: Context, w: Int, h: Int, a: Color): Bitmap = bitmap(context, w, h) {
        val r = RectF(4f, 4f, w - 4f, h - 4f)
        val o = cutRect(r, 12f)
        if (glowOn) {
            drawPath(o, stroke(a.copy(alpha = 0.10f), 8f))
            drawPath(o, stroke(a.copy(alpha = 0.22f), 4f))
        }
        drawPath(o, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, r.top, 0f, r.bottom, intArrayOf(lerp(Sys.Panel, a, 0.10f).toArgb(), Sys.Panel.toArgb(), Sys.PanelDark.toArgb()), null, Shader.TileMode.CLAMP)
        })
        drawPath(o, stroke(a.copy(alpha = 0.95f), 1.5f))
        drawPath(cutRect(RectF(r.left + 4f, r.top + 4f, r.right - 4f, r.bottom - 4f), 9f), stroke(a.copy(alpha = 0.35f), 0.8f))
    }

    // O Status é a prioridade: ocupa quase tudo e as quests usam o que sobrar embaixo.
    const val ROW = 25
    private const val DIVIDER = 18

    /** Widget alto (4x4): foto maior, HP e XP em linhas inteiras e atributos grandes. */
    fun tall(h: Int) = h >= 320
    private fun statusHeight(h: Int) = if (tall(h)) 232 else 142
    /** Quantas linhas de quest cabem (0 = só o Status). */
    fun questRows(h: Int) = ((h - 2 * PAD_V - statusHeight(h) - DIVIDER) / ROW).coerceAtLeast(0)
    fun hudHeight(h: Int) = statusHeight(h) + if (questRows(h) > 0) DIVIDER else 0

    /** Título, foto, nível, HP, XP, atributos e a divisória da lista. */
    fun statusHud(context: Context, widgetW: Int, widgetH: Int, list: WidgetQuests): Bitmap {
        val wi = widgetW - 2 * PAD_H
        val w = wi.toFloat()
        return bitmap(context, wi, hudHeight(widgetH)) {
            val d = Game.data
            val p = d.player
            val big = tall(widgetH)
            title("STATUS", w, Sys.Blue)

            // foto, nome, título, rank e nível
            val photo = if (big) 72f else 44f
            val tx = photo + 10f
            avatar(27f, photo)
            val level = text(Sys.Blue, if (big) 40f else 28f, 900, glow = Sys.Blue)
            val lw = maxOf(level.measureText("${p.level}"), 34f)
            write("NÍVEL", w, if (big) 40f else 36f, text(Sys.Muted, if (big) 11f else 9f, spacing = 0.15f).apply { textAlign = Paint.Align.RIGHT })
            write("${p.level}", w - 1f, if (big) 77f else 62f, level.apply { textAlign = Paint.Align.RIGHT })
            val max = w - tx - lw - 8f
            write("${p.name} ${Game.prestigeStars(p)}".trim(), tx, if (big) 48f else 40f, text(Sys.Text, if (big) 21f else 15f, 700), max)
            val tp = text(Sys.Purple, if (big) 13.5f else 11f)
            val job = "Título: ${Game.displayTitle()}"
            write(if (tp.measureText(job) <= max) job else Game.displayTitle(), tx, if (big) 69f else 54f, tp, max)
            write("Rank ${Game.rank(p.level)} · Poder ${Game.totalPower(p)}", tx, if (big) 89f else 68f, text(Sys.Gold, if (big) 13.5f else 11f, 700), max)

            // HP e XP
            val need = Game.xpToNext(p.level)
            val hpColor = if (d.hp > 30) Sys.Red else Sys.Orange
            if (big) {
                fun line(y: Float, ic: String, label: String, v: Float, s: String, c: Color) {
                    icon(ic, 0f, y, 18f, c)
                    write(label, 23f, y + 13.3f, text(Sys.Text, 12f, 900, glow = c, radius = 3f))
                    val vp = text(Sys.Text, 11f, mono = true)
                    val vw = vp.measureText(s)
                    bar(46f, y + 2f, w - 46f - vw - 8f, 14f, v, c)
                    write(s, w - vw, y + 13f, vp)
                }
                line(107f, "hp", "HP", d.hp / Game.MAX_HP.toFloat(), "${d.hp}/${Game.MAX_HP}", hpColor)
                line(129f, "xp", "XP", p.xp.toFloat() / need, "${p.xp}/$need", Sys.Blue)
            } else {
                val half = (w - 10f) / 2
                fun gauge(x: Float, ic: String, v: Float, s: String, c: Color) {
                    val vp = text(Sys.Text, 9f, mono = true)
                    val vw = vp.measureText(s)
                    icon(ic, x, 76f, 14f, c)
                    bar(x + 18f, 78f, half - 18f - vw - 5f, 10f, v, c)
                    write(s, x + half - vw, 86.3f, vp)
                }
                gauge(0f, "hp", d.hp / Game.MAX_HP.toFloat(), "${d.hp}/${Game.MAX_HP}", hpColor)
                gauge(half + 10f, "xp", p.xp.toFloat() / need, "${p.xp}/$need", Sys.Blue)
            }

            // atributos: um quadro para cada, com ícone, valor e progresso até o próximo ponto
            val gap = 4f
            val cw = (w - 4 * gap) / 5
            val top = if (big) 154f else 96f
            val ch = if (big) 74f else 43f
            Stat.entries.forEachIndexed { i, s ->
                val x = i * (cw + gap)
                val cx = x + cw / 2
                val box = RectF(x + 0.5f, top, x + cw - 0.5f, top + ch)
                drawRoundRect(box, 4f, 4f, fill(Sys.Blue.copy(alpha = 0.07f)))
                drawRoundRect(box, 4f, 4f, stroke(Sys.Blue.copy(alpha = 0.45f), 0.9f))
                val v = "${p.stats[s] ?: 1}"
                val lp = text(Sys.Blue, if (big) 12f else 10f, 700, mono = true).apply { textAlign = Paint.Align.CENTER }
                if (big) {
                    icon(s.icon, cx - 11f, top + 5f, 22f, Sys.Blue)
                    write(v, cx, top + 46f, text(Sys.Text, 20f, 900, glow = Sys.Blue, radius = 3f).apply { textAlign = Paint.Align.CENTER })
                    write(s.short, cx, top + 59f, lp)
                } else {
                    val vp = text(Sys.Text, if (v.length > 2) 14f else 17f, 900, glow = Sys.Blue, radius = 3f)
                    val vw = vp.measureText(v)
                    val x0 = cx - (16f + 3f + vw) / 2
                    icon(s.icon, x0, top + 4f, 16f, Sys.Blue)
                    write(v, x0 + 19f, top + 18f, vp)
                    write(s.short, cx, top + 31f, lp)
                }
                val f = ((p.statXp[s] ?: 0).toFloat() / Game.statXpToNext(p.stats[s] ?: 1)).coerceIn(0f, 1f)
                val by = top + ch - (if (big) 9f else 8f)
                val r = RectF(x + 5f, by, x + cw - 5f, by + (if (big) 5f else 4f))
                drawRoundRect(r, 2f, 2f, fill(Sys.PanelDark))
                if (f > 0f) drawRoundRect(RectF(r.left, r.top, r.left + maxOf(r.width() * f, 3f), r.bottom), 2f, 2f, fill(Sys.Purple))
                drawRoundRect(r, 2f, 2f, stroke(Sys.BlueDim, 0.8f))
            }
            if (questRows(widgetH) > 0) divider(list.title, statusHeight(widgetH) + 1f, w, if (list.dailyCleared) Sys.Green else Sys.Blue, p.streak)
        }
    }

    /** Caixa de marcar, igual à das quests no app. */
    fun check(context: Context, done: Boolean, c: Color): Bitmap = bitmap(context, 20, 20) {
        val r = RectF(1.5f, 1.5f, 18.5f, 18.5f)
        if (done) drawRoundRect(r, 3.5f, 3.5f, fill(c.copy(alpha = 0.2f)))
        drawRoundRect(r, 3.5f, 3.5f, stroke(c, 1.4f))
        if (done) drawPath(Path().apply { moveTo(5.5f, 10.4f); lineTo(8.8f, 13.7f); lineTo(14.6f, 6.8f) }, stroke(c, 2f).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })
    }

    /** Conteúdo do widget pequeno: nível, Missão Diária, sequência e Gold. */
    fun levelHud(context: Context, widgetW: Int): Bitmap {
        val wi = widgetW - 2 * PAD_H
        val w = wi.toFloat()
        return bitmap(context, wi, 74) {
            val d = Game.data
            val p = d.player
            val daily = Game.dailyToday(d)
            val done = daily.count { Game.isDone(it) }
            val penalties = d.quests.count { it.penalty && !Game.isDone(it) }
            val a = if (penalties > 0) Sys.Red else if (daily.isNotEmpty() && done == daily.size) Sys.Green else Sys.Blue
            val right = "Nv ${p.level} · Rank ${Game.rank(p.level)}"
            val rp = text(Sys.Blue, 13f, 900, glow = Sys.Blue, radius = 3f)
            val rw = rp.measureText(right)
            write(right, w - rw - 1f, 14f, rp)
            write("${p.name} ${Game.prestigeStars(p)}".trim(), 0f, 14f, text(Sys.Text, 15f, 700), w - rw - 10f)
            divider(if (penalties > 0) "PENALIDADE ATIVA" else "MISSÃO DIÁRIA $done/${daily.size}", 20f, w, a, p.streak)
            bar(1f, 39f, w - 2f, 11f, if (daily.isEmpty()) 0f else done.toFloat() / daily.size, if (penalties > 0) Sys.Red else Sys.Green)
            icon("gold", 0f, 57f, 15f, Sys.Gold)
            write(Game.showMoney(Game.gold()), 20f, 69f, text(Sys.Gold, 13f, 700), w - 20f)
        }
    }
}
