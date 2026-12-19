package com.lorenziinfo.lifeleveling.photo

import android.graphics.Bitmap
import android.graphics.Color
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sqrt

/**
 * Filtros de desenho feitos no próprio celular (sem internet, sem IA):
 *  - suavização "Kuwahara" (vira pintura com áreas de cor lisas),
 *  - cores chapadas (cel shading),
 *  - contornos de traço,
 *  - e a iluminação de cada tema.
 */
object PhotoFilters {

    enum class Style(val label: String, val description: String) {
        ORIGINAL("Original", "A foto sem filtro"),
        ANIME("Anime", "Contorno de traço e cores lisas e vivas"),
        SISTEMA("Sistema", "Iluminado pela luz azul da janela do Sistema"),
        MONARCA("Monarca", "Sombras roxas e contorno forte"),
        MANGA("Mangá", "Preto e branco com retícula, como página impressa"),
        ANIME_IA("Anime IA", "Inteligência artificial redesenha como anime (alguns segundos)")
    }

    const val SIZE = 512

    /** Aplica o estilo (exceto o de IA, que fica em [AnimeAI]). */
    fun apply(src: Bitmap, style: Style): Bitmap {
        val bmp = Bitmap.createScaledBitmap(src, SIZE, SIZE, true)
        if (style == Style.ORIGINAL) return bmp
        val n = SIZE * SIZE
        val px = IntArray(n)
        bmp.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)
        val r = FloatArray(n) { Color.red(px[it]) / 255f }
        val g = FloatArray(n) { Color.green(px[it]) / 255f }
        val b = FloatArray(n) { Color.blue(px[it]) / 255f }

        kuwahara(r, g, b, 4)
        val lum = FloatArray(n) { 0.299f * r[it] + 0.587f * g[it] + 0.114f * b[it] }
        val out = IntArray(n)

        when (style) {
            Style.ANIME, Style.SISTEMA, Style.MONARCA -> {
                val edges = lines(lum, thick = style == Style.MONARCA)
                cel(r, g, b)
                val celLum = FloatArray(n) { 0.299f * r[it] + 0.587f * g[it] + 0.114f * b[it] }
                val glow = if (style == Style.SISTEMA) gauss(FloatArray(n) { ((celLum[it] - 0.6f) * 2.5f).coerceIn(0f, 1f) }, 6) else null
                for (i in 0 until n) {
                    val x = i % SIZE
                    val y = i / SIZE
                    val vig = vignette(x, y)
                    var rr = r[i]; var gg = g[i]; var bb = b[i]
                    val l = celLum[i]
                    when (style) {
                        Style.SISTEMA -> {
                            val d = duo(l, 0x040A1E, 0x1E78DC, 0xC8F0FF)
                            val gl = glow!![i] * 0.6f
                            rr = (0.45f * rr + 0.55f * d[0] + gl * 0.2f) * vig
                            gg = (0.45f * gg + 0.55f * d[1] + gl * 0.6f) * vig
                            bb = (0.45f * bb + 0.55f * d[2] + gl * 1.0f) * vig
                        }
                        Style.MONARCA -> {
                            val ml = (((l - 0.1f) * 1.15f).coerceIn(0f, 1f)).let { Math.pow(it.toDouble(), 1.2).toFloat() }
                            val d = duo(ml, 0x08030F, 0x6E3CC8, 0xEBE1FF)
                            val v = vig * vig
                            rr = (0.25f * rr + 0.75f * d[0]) * v
                            gg = (0.25f * gg + 0.75f * d[1]) * v
                            bb = (0.25f * bb + 0.75f * d[2]) * v
                        }
                        else -> Unit
                    }
                    val k = 1f - edges[i] * 0.95f
                    out[i] = rgb(rr * k, gg * k, bb * k)
                }
            }
            Style.MANGA -> {
                val edges = lines(lum, thick = false)
                val smooth = gauss(lum, 1)
                val cell = 6f
                for (i in 0 until n) {
                    val x = i % SIZE
                    val y = i / SIZE
                    // grade de retícula girada 45°
                    val u = (x + y) / 1.4142f
                    val v = (x - y) / 1.4142f
                    val cu = (u % cell + cell) % cell - cell / 2f
                    val cv = (v % cell + cell) % cell - cell / 2f
                    val dist = sqrt(cu * cu + cv * cv)
                    val l = smooth[i]
                    val white = when {
                        l > 0.58f -> true
                        l > 0.36f -> dist > 1.3f
                        l > 0.17f -> dist > 2.3f
                        else -> false
                    }
                    val t = if (white) 1f else 0.06f
                    val k = 1f - edges[i]
                    out[i] = rgb(t * k, t * k, t * k)
                }
            }
            else -> Unit
        }
        return Bitmap.createBitmap(out, SIZE, SIZE, Bitmap.Config.ARGB_8888)
    }

    // ------------------------------------------------------------- etapas

    private fun rgb(r: Float, g: Float, b: Float): Int = Color.rgb(
        (r.coerceIn(0f, 1f) * 255).toInt(), (g.coerceIn(0f, 1f) * 255).toInt(), (b.coerceIn(0f, 1f) * 255).toInt()
    )

    private fun vignette(x: Int, y: Int): Float {
        val dx = x - SIZE / 2f
        val dy = y - SIZE / 2f
        return 1f - 0.6f * ((dx * dx + dy * dy) / (SIZE * SIZE / 2f))
    }

    /** Gradiente de 3 cores pela luminosidade (escuro → meio → claro). */
    private fun duo(l: Float, dark: Int, mid: Int, light: Int): FloatArray {
        fun c(v: Int, s: Int) = ((v shr s) and 0xFF) / 255f
        val (a, bC, t) = if (l < 0.5f) Triple(dark, mid, l / 0.5f) else Triple(mid, light, (l - 0.5f) / 0.5f)
        return floatArrayOf(
            c(a, 16) + (c(bC, 16) - c(a, 16)) * t,
            c(a, 8) + (c(bC, 8) - c(a, 8)) * t,
            c(a, 0) + (c(bC, 0) - c(a, 0)) * t
        )
    }

    /** Tabela de somas (imagem integral) para calcular médias de áreas rapidamente. */
    private fun integral(x: FloatArray): DoubleArray {
        val w = SIZE + 1
        val s = DoubleArray(w * w)
        for (y in 0 until SIZE) {
            var row = 0.0
            for (xx in 0 until SIZE) {
                row += x[y * SIZE + xx]
                s[(y + 1) * w + xx + 1] = s[y * w + xx + 1] + row
            }
        }
        return s
    }

    private fun box(s: DoubleArray, y0: Int, x0: Int, y1: Int, x1: Int): Double {
        val w = SIZE + 1
        return s[y1 * w + x1] - s[y0 * w + x1] - s[y1 * w + x0] + s[y0 * w + x0]
    }

    /** Kuwahara: para cada pixel, usa a média do quadrante mais uniforme (efeito pintura). */
    private fun kuwahara(r: FloatArray, g: FloatArray, b: FloatArray, rad: Int) {
        val n = SIZE * SIZE
        val lum = FloatArray(n) { 0.299f * r[it] + 0.587f * g[it] + 0.114f * b[it] }
        val l2 = FloatArray(n) { lum[it] * lum[it] }
        val iL = integral(lum); val iL2 = integral(l2)
        val iR = integral(r); val iG = integral(g); val iB = integral(b)
        val offs = arrayOf(intArrayOf(-rad, -rad), intArrayOf(-rad, 0), intArrayOf(0, -rad), intArrayOf(0, 0))
        for (y in 0 until SIZE) for (x in 0 until SIZE) {
            var best = Double.MAX_VALUE
            var br = 0.0; var bg = 0.0; var bb = 0.0
            for (o in offs) {
                val y0 = (y + o[0]).coerceIn(0, SIZE); val x0 = (x + o[1]).coerceIn(0, SIZE)
                val y1 = (y + o[0] + rad + 1).coerceIn(0, SIZE); val x1 = (x + o[1] + rad + 1).coerceIn(0, SIZE)
                val cnt = ((y1 - y0) * (x1 - x0)).toDouble()
                if (cnt <= 0) continue
                val m = box(iL, y0, x0, y1, x1) / cnt
                val v = box(iL2, y0, x0, y1, x1) / cnt - m * m
                if (v < best) {
                    best = v
                    br = box(iR, y0, x0, y1, x1) / cnt
                    bg = box(iG, y0, x0, y1, x1) / cnt
                    bb = box(iB, y0, x0, y1, x1) / cnt
                }
            }
            val i = y * SIZE + x
            r[i] = br.toFloat(); g[i] = bg.toFloat(); b[i] = bb.toFloat()
        }
    }

    private fun boxBlur(x: FloatArray, rad: Int): FloatArray {
        val s = integral(x)
        return FloatArray(SIZE * SIZE) { i ->
            val y = i / SIZE; val xx = i % SIZE
            val y0 = max(0, y - rad); val x0 = max(0, xx - rad)
            val y1 = min(SIZE, y + rad + 1); val x1 = min(SIZE, xx + rad + 1)
            (box(s, y0, x0, y1, x1) / ((y1 - y0) * (x1 - x0))).toFloat()
        }
    }

    private fun gauss(x: FloatArray, rad: Int): FloatArray = boxBlur(boxBlur(boxBlur(x, rad), rad), rad)

    /** Contornos: onde a luminosidade muda bruscamente vira traço preto. */
    private fun lines(lum: FloatArray, thick: Boolean): FloatArray {
        val g = gauss(lum, 1)
        val e = FloatArray(SIZE * SIZE)
        for (y in 1 until SIZE - 1) for (x in 1 until SIZE - 1) {
            val i = y * SIZE + x
            val gx = g[i + 1] - g[i - 1]
            val gy = g[i + SIZE] - g[i - SIZE]
            val m = sqrt(gx * gx + gy * gy)
            e[i] = ((m - 0.16f) / 0.08f).coerceIn(0f, 1f)
        }
        return if (thick) boxBlur(e, 1).also { for (i in it.indices) it[i] = (it[i] * 2f).coerceIn(0f, 1f) } else e
    }

    /** Cores chapadas: poucos níveis de brilho e saturação reforçada. */
    private fun cel(r: FloatArray, g: FloatArray, b: FloatArray) {
        val hsv = FloatArray(3)
        for (i in r.indices) {
            Color.RGBToHSV((r[i] * 255).toInt(), (g[i] * 255).toInt(), (b[i] * 255).toInt(), hsv)
            hsv[2] = (round(hsv[2] * 5f) / 5f) * 0.82f + 0.18f
            hsv[1] = ((round(hsv[1] * 4f) / 4f) * 1.3f).coerceIn(0f, 1f)
            val c = Color.HSVToColor(hsv)
            r[i] = Color.red(c) / 255f; g[i] = Color.green(c) / 255f; b[i] = Color.blue(c) / 255f
        }
    }
}
