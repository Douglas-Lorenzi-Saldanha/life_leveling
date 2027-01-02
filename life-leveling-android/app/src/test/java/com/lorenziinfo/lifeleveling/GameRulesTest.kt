package com.lorenziinfo.lifeleveling

import com.lorenziinfo.lifeleveling.data.Bill
import com.lorenziinfo.lifeleveling.data.BillKind
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.GameData
import com.lorenziinfo.lifeleveling.data.Player
import com.lorenziinfo.lifeleveling.data.Stat
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth
import com.lorenziinfo.lifeleveling.data.budgetAlert
import com.lorenziinfo.lifeleveling.data.daysToExpiry
import com.lorenziinfo.lifeleveling.data.dueFor
import com.lorenziinfo.lifeleveling.data.isExpired
import com.lorenziinfo.lifeleveling.data.proteinTarget

/**
 * Testes das regras do jogo. Rodam no GitHub antes de gerar o APK:
 * se algum falhar, a versão nova não é publicada.
 */
class GameRulesTest {

    // ------------------------------------------------------------ XP e nível

    @Test
    fun xpParaProximoNivelCresce() {
        assertEquals(150, Game.xpToNext(1))
        assertEquals(210, Game.xpToNext(2))
        assertEquals(6090, Game.xpToNext(100))
    }

    @Test
    fun levelUpGuardaOXpQueSobrou() {
        val r = Game.gainXp(GameData(), 190, Stat.FORCA, "teste")
        assertEquals(2, r.player.level)
        assertEquals(40, r.player.xp)
        assertEquals(0, r.player.freePoints) // sem pontos livres: atributos só sobem com atividade
        assertEquals(190, r.player.totalXp)
    }

    @Test
    fun xpDivididoEntreAtributos() {
        val r = Game.gainXpSplit(GameData(), 50, mapOf(Stat.FORCA to 60, Stat.VITALIDADE to 40), "teste")
        assertEquals(30, r.player.statXp[Stat.FORCA])
        assertEquals(20, r.player.statXp[Stat.VITALIDADE])
    }

    @Test
    fun atributoEscalonaOCusto() {
        // 1→2 custa 100, 2→3 custa 115: 250 XP = valor 3 com 35 sobrando
        val r = Game.gainXp(GameData(), 250, Stat.INTELIGENCIA, "teste")
        assertEquals(3, r.player.stats[Stat.INTELIGENCIA])
        assertEquals(35, r.player.statXp[Stat.INTELIGENCIA])
        assertEquals(100, Game.statXpToNext(1))
        assertEquals(235, Game.statXpToNext(10))
        assertEquals(535, Game.statXpToNext(30))
    }

    @Test
    fun desmarcarDesceOAtributoComOCustoCerto() {
        val subiu = Game.gainXp(GameData(), 250, Stat.INTELIGENCIA, "teste")
        val voltou = Game.removeXp(subiu, 250, Stat.INTELIGENCIA)
        assertEquals(1, voltou.player.stats[Stat.INTELIGENCIA])
        assertEquals(0, voltou.player.statXp[Stat.INTELIGENCIA])
    }

    @Test
    fun nivelMaximoE100() {
        val r = Game.gainXp(GameData(player = Player(level = 99)), 1_000_000, null, "teste")
        assertEquals(Game.MAX_LEVEL, r.player.level)
    }

    @Test
    fun prestigioDaBonusDeXp() {
        val r = Game.gainXp(GameData(player = Player(prestige = 2)), 50, null, "teste")
        assertEquals(60, r.player.totalXp)
    }

    // --------------------------------------------------------------- pagamentos

    @Test
    fun parceladaContaAsParcelasCertas() {
        val b = Bill(1, "Moto", 100.0, BillKind.PARCELADA, 10, "2026-01", installments = 3)
        assertEquals(1, Game.dueFor(b, YearMonth.of(2026, 1))!!.index)
        assertEquals(3, Game.dueFor(b, YearMonth.of(2026, 3))!!.index)
        assertNull(Game.dueFor(b, YearMonth.of(2026, 4)))
        assertNull(Game.dueFor(b, YearMonth.of(2025, 12)))
    }

    @Test
    fun contaFixaApareceTodoMes() {
        val b = Bill(1, "Internet", 149.9, BillKind.FIXA, 10, "2026-01")
        assertTrue(Game.dueFor(b, YearMonth.of(2027, 6)) != null)
    }

    @Test
    fun pagamentoUnicoSoNoMesDele() {
        val b = Bill(1, "IPVA", 300.0, BillKind.UNICA, 31, "2026-02")
        val due = Game.dueFor(b, YearMonth.of(2026, 2))!!
        assertEquals(28, due.dueDate.dayOfMonth) // fevereiro: vencimento ajustado ao último dia
        assertNull(Game.dueFor(b, YearMonth.of(2026, 3)))
    }

    // ---------------------------------------------- salvar e migrar sem perder nada

    @Test
    fun salvarELerDevolveOsMesmosDados() {
        val original = Game.gainXp(GameData(), 500, Stat.DISCIPLINA, "teste")
        val text = Game.json.encodeToString(original)
        assertEquals(original, Game.json.decodeFromString<GameData>(text))
    }

    @Test
    fun dadosDaVersao1ContinuamLegiveis() {
        // Formato salvo pela versão 1.0 (sem os campos novos)
        val v1 = """{"version":1,"player":{"name":"Douglas","level":7,"xp":40,"totalXp":1500,"freePoints":2,
            "stats":{"FORCA":3,"AGILIDADE":1,"VITALIDADE":2,"INTELIGENCIA":1,"DISCIPLINA":5},
            "statXp":{"FORCA":10,"AGILIDADE":0,"VITALIDADE":0,"INTELIGENCIA":0,"DISCIPLINA":90},"streak":4,"bestStreak":9},
            "workouts":[{"id":1,"date":"2026-12-10","type":"MUAY_THAI","minutes":60}],
            "campoQueNaoExisteMais":123}"""
        val d = Game.migrate(Game.json.decodeFromString<GameData>(v1))
        assertEquals("Douglas", d.player.name)
        assertEquals(7, d.player.level)
        assertEquals(5, d.player.stats[Stat.DISCIPLINA])
        assertEquals(1, d.workouts.size)
        assertTrue(d.plans.isNotEmpty()) // treinos padrão adicionados
    }

    @Test
    fun financasAntigasViramExtratoEPagamentos() {
        val old = """{"expenses":[{"id":1,"date":"2026-12-01","amount":50.0,"category":"MERCADO","essential":true}],
            "incomes":[{"id":2,"date":"2026-12-05","amount":2500.0,"description":"Salário"}],
            "debts":[{"id":3,"name":"Cartão","total":1000.0,"paid":400.0},{"id":4,"name":"Quitada","total":100.0,"paid":100.0}]}"""
        val d = Game.migrate(Game.json.decodeFromString<GameData>(old))
        assertEquals(2, d.transactions.size)
        assertEquals(1, d.bills.size)
        assertEquals(600.0, d.bills[0].amount, 0.001)
        assertTrue(d.expenses.isEmpty() && d.incomes.isEmpty() && d.debts.isEmpty())
        assertEquals(1, d.financeVersion)
        // Migrar de novo não duplica nada
        assertEquals(d, Game.migrate(d))
    }

    // ------------------------------------------------------------------ backup

    @Test
    fun backupComSenhaVoltaIgual() {
        val original = Game.json.encodeToString(GameData())
        val enc = com.lorenziinfo.lifeleveling.backup.Backup.encrypt(original, "minhaSenha")
        assertTrue(com.lorenziinfo.lifeleveling.backup.Backup.isEncrypted(enc))
        assertEquals(original, com.lorenziinfo.lifeleveling.backup.Backup.decrypt(enc, "minhaSenha"))
        assertNull(com.lorenziinfo.lifeleveling.backup.Backup.decrypt(enc, "senhaErrada"))
    }

    // ----------------------------------------------------------- começo justo

    @Test
    fun boasVindasNaoDaXp() {
        Game.setDataForTest(GameData()) // começa zerado, como numa instalação nova
        Game.completeOnboarding(
            "Teste", com.lorenziinfo.lifeleveling.data.DietProfile(), 100.0, careerTheme = true, theme = "SISTEMA"
        )
        assertEquals(1, Game.data.player.level)
        assertEquals(0, Game.data.player.totalXp)
    }

    @Test
    fun correcaoTiraOXpDePresenteDaBoasVindas() {
        // Situação real: instalou a 1.0.17, fez a boas-vindas e ganhou 100 XP de presente (nível 2)
        val antes = GameData(
            player = Player(name = "Douglas", level = 2, xp = 0, totalXp = 100, freePoints = 3,
                statXp = Stat.entries.associateWith { 0 } + (Stat.DISCIPLINA to 50)),
            log = listOf(
                com.lorenziinfo.lifeleveling.data.LogEntry("19/12 20:20", "CONQUISTA: Despertar (+50 XP)"),
                com.lorenziinfo.lifeleveling.data.LogEntry("19/12 20:20", "Despertar concluído (+50 XP)")
            ),
            achievements = mapOf("despertar" to "2026-12-19"),
            xpByDate = mapOf("2026-12-19" to 100)
        )
        val d = Game.migrate(antes)
        assertEquals(1, d.player.level)
        assertEquals(0, d.player.totalXp)
        assertEquals(0, d.player.freePoints)
        assertEquals(0, d.player.statXp[Stat.DISCIPLINA])
        assertTrue(d.log.isEmpty())
        assertTrue("despertar" !in d.achievements)
        assertEquals(d, Game.migrate(d)) // aplicar de novo não muda nada
    }

    // ---------------------------------------------------------------- validade

    @Test
    fun validadeDosAlimentos() {
        val hoje = java.time.LocalDate.now()
        fun item(d: Long?) = com.lorenziinfo.lifeleveling.data.Item(
            1, "Leite", com.lorenziinfo.lifeleveling.data.ItemCategory.ALIMENTOS, expiry = d?.let { hoje.plusDays(it).toString() }
        )
        assertEquals(-2L, Game.daysToExpiry(item(-2)))
        assertTrue(Game.isExpired(item(-1)))
        assertTrue(!Game.isExpired(item(0)))   // vence hoje ainda não está vencido
        assertNull(Game.daysToExpiry(item(null)))
        assertTrue(!Game.isExpired(item(null)))
    }

    // ------------------------------------------------- cristais, escudos e vida

    @Test
    fun missoesDaoCristais() {
        val r = Game.gainXp(GameData(), 100, null, "teste")
        assertEquals(20, r.crystals)
    }

    @Test
    fun escudoProtegeASequencia() {
        val hoje = java.time.LocalDate.of(2026, 12, 20)
        val d = GameData(
            player = Player(streak = 9),
            streakShields = 1,
            lastDayChecked = "2026-12-19",
            lastDailyClear = "2026-12-18" // falhou dia 19
        )
        val r = Game.rolloverDay(d, hoje)
        assertEquals(9, r.player.streak)
        assertEquals(0, r.streakShields)
        assertTrue(r.quests.none { it.penalty })
        assertTrue("2026-12-19" in r.shieldDays)
    }

    @Test
    fun semEscudoVemPenalidade() {
        val hoje = java.time.LocalDate.of(2026, 12, 20)
        val d = GameData(player = Player(streak = 9), lastDayChecked = "2026-12-19", lastDailyClear = "2026-12-18")
        val r = Game.rolloverDay(d, hoje)
        assertEquals(0, r.player.streak)
        assertTrue(r.quests.any { it.penalty })
    }

    @Test
    fun folgaOntemSemPenalidadeESequenciaContinua() {
        val hoje = java.time.LocalDate.of(2026, 12, 20)
        val d = GameData(player = Player(streak = 5), lastDayChecked = "2026-12-19", lastDailyClear = "2026-12-18", dayOffs = listOf("2026-12-19"))
        val r = Game.rolloverDay(d, hoje)
        assertEquals(5, r.player.streak)
        assertEquals("2026-12-19", r.lastDailyClear)
        assertTrue(r.quests.none { it.penalty })
    }

    @Test
    fun folgaCobreUmDiaEEscudoOOutro() {
        val hoje = java.time.LocalDate.of(2026, 12, 20)
        val d = GameData(player = Player(streak = 5), streakShields = 1, lastDayChecked = "2026-12-17", lastDailyClear = "2026-12-17", dayOffs = listOf("2026-12-18"))
        val r = Game.rolloverDay(d, hoje)
        assertEquals(5, r.player.streak)
        assertEquals(0, r.streakShields)
    }

    @Test
    fun cumpriuOntemNaoPerdeNada() {
        val hoje = java.time.LocalDate.of(2026, 12, 20)
        val d = GameData(player = Player(streak = 9), streakShields = 2, lastDayChecked = "2026-12-19", lastDailyClear = "2026-12-19")
        val r = Game.rolloverDay(d, hoje)
        assertEquals(9, r.player.streak)
        assertEquals(2, r.streakShields)
    }

    // ------------------------------------------------------- modo 15 minutos

    @Test
    fun modo15MinutosCabeNoTempo() {
        val tasks = listOf(
            com.lorenziinfo.lifeleveling.data.CleanTask(1, "Cozinha", "Louça", 1),            // 5 min, nunca feita
            com.lorenziinfo.lifeleveling.data.CleanTask(2, "Banheiro", "Banheiro", 7),        // 10 min, nunca feita
            com.lorenziinfo.lifeleveling.data.CleanTask(3, "Quarto", "Embaixo da cama", 30)   // 15 min, nunca feita
        )
        val picked = Game.quickClean(15, tasks)
        assertTrue(picked.sumOf { Game.estimateMinutes(it) } <= 15)
        assertTrue(picked.isNotEmpty())
    }

    // ----------------------------------------- notificações do banco e orçamento

    @Test
    fun entendeCompraDoNubank() {
        val p = com.lorenziinfo.lifeleveling.bank.BankNotif.parse(
            "Compra aprovada", "Compra de R$ 1.032,90 APROVADA em IFOOD *IFOOD para o cartão com final 1234."
        )!!
        assertEquals(1032.90, p.amount, 0.001)
        assertTrue(!p.income)
        assertEquals("IFOOD *IFOOD", p.merchant)
        assertEquals(com.lorenziinfo.lifeleveling.data.ExpenseCategory.DELIVERY, com.lorenziinfo.lifeleveling.bank.BankNotif.guessCategory(p.merchant))
    }

    @Test
    fun entendeTransferenciaRecebida() {
        val p = com.lorenziinfo.lifeleveling.bank.BankNotif.parse("Transferência recebida", "Você recebeu uma transferência de R$ 150,00 de Bruno Costa.")!!
        assertEquals(150.0, p.amount, 0.001)
        assertTrue(p.income)
    }

    @Test
    fun ignoraCompraRecusadaEPropaganda() {
        assertNull(com.lorenziinfo.lifeleveling.bank.BankNotif.parse("Compra recusada", "Compra de R$ 50,00 recusada em LOJA X."))
        assertNull(com.lorenziinfo.lifeleveling.bank.BankNotif.parse("Novidade", "Conheça o novo cartão Ultravioleta!"))
    }

    @Test
    fun alertasDeOrcamento() {
        assertEquals("80", Game.budgetAlert(700.0, 820.0, 1000))
        assertEquals("estourou", Game.budgetAlert(950.0, 1010.0, 1000))
        assertNull(Game.budgetAlert(100.0, 200.0, 1000))
        assertNull(Game.budgetAlert(100.0, 2000.0, 0))
    }

    // ----------------------------------------------------------------- proteína

    @Test
    fun metaDeProteinaUsaPesoSaudavel() {
        // 169 cm, 122 kg, sem meta de peso: usa o peso de IMC 25 (~71,4 kg) x 1,6 = 114 g
        val d = GameData(
            weights = listOf(com.lorenziinfo.lifeleveling.data.WeightEntry("2026-12-19", 122.0)),
            dietProfile = com.lorenziinfo.lifeleveling.data.DietProfile(heightCm = 169)
        )
        assertEquals(114, Game.proteinTarget(d))
        // com meta de 90 kg: 90 x 1,6 = 144 g
        assertEquals(144, Game.proteinTarget(d.copy(weightGoal = 90.0)))
    }

    @Test
    fun cansacoDoDiaReduzXpDepoisDe400() {
        assertEquals(100, Game.fatigueXp(100, 0, "x"))
        assertEquals(75, Game.fatigueXp(100, 350, "x"))
        assertEquals(50, Game.fatigueXp(100, 500, "x"))
        assertEquals(25, Game.fatigueXp(100, 700, "x"))
        assertEquals(100, Game.fatigueXp(100, 900, "MISSÃO DIÁRIA CONCLUÍDA"))
        assertEquals(50, Game.fatigueXp(50, 900, "CONQUISTA: x"))
        assertEquals(1, Game.fatigueXp(2, 5000, "x"))
    }
}
