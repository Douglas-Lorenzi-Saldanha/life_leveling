package com.lorenziinfo.lifeleveling

import com.lorenziinfo.lifeleveling.data.AgendaClock
import com.lorenziinfo.lifeleveling.data.Achievements
import com.lorenziinfo.lifeleveling.data.Appointment
import com.lorenziinfo.lifeleveling.data.Difficulty
import com.lorenziinfo.lifeleveling.data.FixedBlock
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.GameData
import com.lorenziinfo.lifeleveling.data.Quest
import com.lorenziinfo.lifeleveling.data.RAID_MISS_HP
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.agendaFor
import com.lorenziinfo.lifeleveling.data.cleanTime
import com.lorenziinfo.lifeleveling.data.completeAppointment
import com.lorenziinfo.lifeleveling.data.startRaid
import com.lorenziinfo.lifeleveling.data.tickRaid
import kotlinx.serialization.json.Json
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** Agenda e Modo Raid. Mesmos casos dos testes da versão web. */
class AgendaTest {

    private val d get() = Game.data

    private fun clock(h: Int, m: Int = 0) { AgendaClock.now = { LocalDate.now().atTime(h, m) } }

    @After
    fun resetClock() { AgendaClock.now = { LocalDateTime.now() } }

    private fun base(): GameData = GameData(quests = emptyList(), achievements = Achievements.all.associate { it.id to "2026-01-01" })

    private fun setup() = Game.setDataForTest(base().copy(
        fixedBlocks = listOf(
            FixedBlock(1, "Sono", "23:00", "07:00", kind = "SONO"),
            FixedBlock(2, "Trabalho", "08:00", "12:00", kind = "TRABALHO")
        ),
        appointments = listOf(Appointment(50, LocalDate.now().toString(), "12:00", "Dentista", 60)),
        quests = listOf(
            Quest(1, "Arrumar", Stat.FORCA, Difficulty.C, daily = false),
            Quest(2, "Ler", Stat.FORCA, Difficulty.E, daily = false, time = "13:00"),
            Quest(3, "Treinar", Stat.FORCA, Difficulty.B, daily = false)
        )
    ))

    @Test
    fun encaixaAsQuestsSemHorarioNosHorariosLivres() {
        clock(7); setup()
        val a = Game.agendaFor()
        fun q(id: Long) = a.first { it.key == "Q$id" }
        assertEquals(7 * 60, q(1).start)
        assertTrue(q(1).suggested)
        assertEquals(13 * 60, q(2).start)
        assertEquals(false, q(2).suggested)
        assertEquals(13 * 60 + 15, q(3).start)
        assertEquals(3, a.count { it.kind == "FIXO" })
        assertEquals("07:05", cleanTime("7:5"))
        assertEquals("", cleanTime("25:00"))
    }

    @Test
    fun raidBonusNoHorarioHpPerdidoEForaDoHorario() {
        clock(7); setup()
        Game.startRaid()
        assertEquals(listOf("07:00", "12:00", "13:00", "13:15"), d.raid!!.items.map { it.time })
        clock(7, 10)
        Game.completeQuest(1)
        assertEquals(35 + 17, d.player.totalXp)
        assertEquals("FEITO", d.raid!!.items[0].status)
        clock(13)
        val hp = d.hp
        Game.tickRaid()
        assertEquals("PERDIDO", d.raid!!.items[1].status)
        assertEquals(hp - RAID_MISS_HP, d.hp)
        Game.completeQuest(2)
        assertEquals("FEITO", d.raid!!.items[2].status)
        clock(14)
        Game.completeQuest(3)
        assertEquals("FORA", d.raid!!.items[3].status)
        assertTrue(d.raid!!.finished)
        assertEquals(0, d.raidWins)
    }

    @Test
    fun raidCompletoDaOBonusFinal() {
        clock(9, 50)
        Game.setDataForTest(base().copy(quests = listOf(Quest(1, "Ler", Stat.FORCA, Difficulty.E, daily = false, time = "10:00"))))
        Game.startRaid()
        clock(10, 5)
        Game.completeQuest(1)
        assertTrue(d.raid!!.finished)
        assertEquals(1, d.raidWins)
        assertEquals(10 + 5 + 20, d.player.totalXp)
        Game.startRaid()
        assertEquals(1, d.raid!!.items.size)
    }

    @Test
    fun compromissoFeitoDaXpEOSalvamentoGuardaAAgenda() {
        clock(11, 50); setup()
        Game.startRaid()
        clock(12, 10)
        Game.completeAppointment(50)
        assertTrue(d.appointments[0].done)
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val back = json.decodeFromString(GameData.serializer(), json.encodeToString(GameData.serializer(), d))
        assertEquals(2, back.fixedBlocks.size)
        assertEquals("FEITO", back.raid!!.items.first { it.key == "C50" }.status)
        assertEquals("13:00", back.quests.first { it.id == 2L }.time)
    }
}
