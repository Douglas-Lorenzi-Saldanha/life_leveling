package com.lorenziinfo.lifeleveling

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.RemoteViews
import android.widget.TextView
import com.lorenziinfo.lifeleveling.data.Difficulty
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.GameData
import com.lorenziinfo.lifeleveling.data.Player
import com.lorenziinfo.lifeleveling.data.Quest
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.completeFromWidget
import com.lorenziinfo.lifeleveling.data.widgetQuests
import com.lorenziinfo.lifeleveling.widget.LevelWidget
import com.lorenziinfo.lifeleveling.widget.StatusWidget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

/** Monta os widgets de verdade (RemoteViews.apply), como a tela inicial do celular faz. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [30], application = Application::class, qualifiers = "w393dp-h851dp-xhdpi")
class WidgetRenderTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private val hoje = LocalDate.now().toString()

    private fun q(id: Long, titulo: String, daily: Boolean, feita: Boolean = false, times: Int = 1, stat: Stat = Stat.DISCIPLINA) =
        Quest(id, titulo, stat, Difficulty.D, daily, lastDone = if (feita) hoje else null, times = times)

    private fun estado(vararg quests: Quest, nivel: Int = 4) = GameData(
        player = Player(name = "Douglas", level = nivel, xp = 120, streak = 3), hp = 85, quests = quests.toList(), lastDayChecked = hoje
    )

    @Before
    fun preparar() { Game.ensureLoaded(context) }

    private fun textos(v: View): List<String> = when (v) {
        is TextView -> if (v.visibility == View.VISIBLE) listOf(v.text.toString()) else emptyList()
        is ViewGroup -> (0 until v.childCount).flatMap { textos(v.getChildAt(it)) }
        else -> emptyList()
    }

    private fun montar(nome: String, rv: RemoteViews, w: Int, h: Int): List<String> {
        val v = rv.apply(context, FrameLayout(context))
        val k = context.resources.displayMetrics.density
        val pw = (w * k).toInt(); val ph = (h * k).toInt()
        v.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, pw, ph)
        val b = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888)
        Canvas(b).apply { drawColor(0xFF8FA6D6.toInt()); v.draw(this) }
        File("build/widget-preview").apply { mkdirs() }.resolve("$nome.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return textos(v)
    }

    private val diarias = arrayOf(
        q(1, "Arrumar a cama", true, feita = true), q(2, "Beber água", true, times = 4, stat = Stat.VITALIDADE), q(3, "Estudar 25 minutos", true, stat = Stat.INTELIGENCIA)
    )
    private val outras = arrayOf(q(10, "Trocar o óleo da moto", false), q(11, "Separar os documentos da faculdade para enviar", false))

    @Test
    fun mostraAMissaoDiariaComOQueFaltaEmCima() {
        Game.setDataForTest(estado(*diarias, *outras))
        val t = montar("1_diarias", StatusWidget.views(context, 293, 260), 293, 260)
        assertEquals(listOf("Beber água (0/4)", "Estudar 25 minutos"), t.filterNot { "XP" in it })
    }

    @Test
    fun comAMissaoDiariaConcluidaMostraAsOutras() {
        Game.setDataForTest(estado(*diarias.map { it.copy(lastDone = hoje) }.toTypedArray(), *outras, nivel = 12))
        assertTrue(Game.widgetQuests().dailyCleared)
        val t = montar("2_outras", StatusWidget.views(context, 293, 260), 293, 260)
        assertTrue("Trocar o óleo da moto" in t)
        assertTrue("Arrumar a cama" !in t)
    }

    @Test
    fun marcarPeloWidgetConcluiESegueParaAsOutras() {
        Game.setDataForTest(estado(q(1, "Cama", true), *outras))
        Game.completeFromWidget(1)
        assertTrue(Game.isDone(Game.data.quests.first { it.id == 1L }))
        assertEquals(listOf(10L, 11L), Game.widgetQuests().quests.map { it.id })
    }

    @Test
    fun toqueRepetidoNaoAdiantaQuestQueRepete() {
        Game.setDataForTest(estado(q(5, "Lavar a moto", false).copy(recur = "SEMANAL", dueDate = hoje)))
        Game.completeFromWidget(5)
        val proxima = Game.data.quests.first().dueDate
        Game.completeFromWidget(5)
        assertEquals(proxima, Game.data.quests.first().dueDate)
    }

    @Test
    fun listaSoOQueCabeEFuncionaPequeno() {
        Game.setDataForTest(estado(*(1L..9L).map { q(it, "Quest $it", true) }.toTypedArray(), nivel = 100))
        val t = montar("3_muitas", StatusWidget.views(context, 293, 260), 293, 260)
        assertEquals(2, t.count { it.startsWith("Quest ") })
        assertTrue(montar("4_baixo", StatusWidget.views(context, 250, 180), 250, 180).isEmpty())
    }

    @Test
    fun versao4x4MostraTresQuests() {
        val nove = (1L..9L).map { q(it, "Quest $it", true) }
        Game.setDataForTest(estado(*nove.toTypedArray(), nivel = 12).let { it.copy(player = it.player.copy(statXp = mapOf(Stat.FORCA to 60, Stat.VITALIDADE to 30))) })
        fun linhas(h: Int, nome: String) = montar(nome, StatusWidget.views(context, 293, h), 293, h).count { it.startsWith("Quest ") }
        assertEquals(3, linhas(358, "6_4x4"))
        Game.setDataForTest(estado(*diarias, *outras, nivel = 100).let { it.copy(player = it.player.copy(stats = Stat.entries.associateWith { 100 })) })
        montar("7b", StatusWidget.views(context, 293, 260), 293, 260)
        montar("7_4x4", StatusWidget.views(context, 293, 358), 293, 358)
    }

    @Test
    fun widgetPequenoMonta() {
        Game.setDataForTest(estado(*diarias, nivel = 12))
        montar("5_pequeno", LevelWidget.views(context, 293, 104), 293, 104)
    }
}
