package com.lorenziinfo.lifeleveling

import com.lorenziinfo.lifeleveling.data.Settings
import com.lorenziinfo.lifeleveling.data.petCareFor
import com.lorenziinfo.lifeleveling.data.petBondLevel
import com.lorenziinfo.lifeleveling.data.PetSpecies
import com.lorenziinfo.lifeleveling.data.Pet
import com.lorenziinfo.lifeleveling.backup.Transfer
import com.lorenziinfo.lifeleveling.data.a11y
import com.lorenziinfo.lifeleveling.data.setA11y
import com.lorenziinfo.lifeleveling.data.Accessibility
import com.lorenziinfo.lifeleveling.data.Defaults
import com.lorenziinfo.lifeleveling.data.activeInjuries
import com.lorenziinfo.lifeleveling.data.injuredMuscles
import com.lorenziinfo.lifeleveling.data.injuriesFor
import com.lorenziinfo.lifeleveling.data.healInjury
import com.lorenziinfo.lifeleveling.data.addInjury
import com.lorenziinfo.lifeleveling.data.addMeal
import com.lorenziinfo.lifeleveling.data.carbsToday
import com.lorenziinfo.lifeleveling.data.tracksCarbs
import com.lorenziinfo.lifeleveling.data.healthTips
import com.lorenziinfo.lifeleveling.data.proteinTarget
import com.lorenziinfo.lifeleveling.data.startFast
import com.lorenziinfo.lifeleveling.data.fastingNeedsDoctor
import com.lorenziinfo.lifeleveling.data.fastingBlockReason
import com.lorenziinfo.lifeleveling.data.BodyArea
import com.lorenziinfo.lifeleveling.data.DietStyle
import com.lorenziinfo.lifeleveling.data.HealthCondition
import com.lorenziinfo.lifeleveling.data.Templates
import com.lorenziinfo.lifeleveling.data.healthyWeightRange
import com.lorenziinfo.lifeleveling.data.BmiClass
import com.lorenziinfo.lifeleveling.data.bmiClass
import com.lorenziinfo.lifeleveling.data.bmi
import com.lorenziinfo.lifeleveling.data.addWaterMl
import com.lorenziinfo.lifeleveling.data.Exercise
import com.lorenziinfo.lifeleveling.data.Muscle
import com.lorenziinfo.lifeleveling.data.showMoney
import com.lorenziinfo.lifeleveling.data.maskMoney
import com.lorenziinfo.lifeleveling.data.setHideMoney
import com.lorenziinfo.lifeleveling.data.money
import com.lorenziinfo.lifeleveling.crash.CrashLog
import com.lorenziinfo.lifeleveling.data.Achievements
import com.lorenziinfo.lifeleveling.data.BadHabit
import com.lorenziinfo.lifeleveling.data.Bill
import com.lorenziinfo.lifeleveling.data.BillKind
import com.lorenziinfo.lifeleveling.data.CleanTask
import com.lorenziinfo.lifeleveling.data.DietGoal
import com.lorenziinfo.lifeleveling.data.DietProfile
import com.lorenziinfo.lifeleveling.data.Difficulty
import com.lorenziinfo.lifeleveling.data.DungeonStep
import com.lorenziinfo.lifeleveling.data.ExpenseCategory
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.GameData
import com.lorenziinfo.lifeleveling.data.Item
import com.lorenziinfo.lifeleveling.data.ItemCategory
import com.lorenziinfo.lifeleveling.data.Meal
import com.lorenziinfo.lifeleveling.data.MealType
import com.lorenziinfo.lifeleveling.data.Player
import com.lorenziinfo.lifeleveling.data.Quest
import com.lorenziinfo.lifeleveling.data.Reward
import com.lorenziinfo.lifeleveling.data.Sex
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.TrainPlace
import com.lorenziinfo.lifeleveling.data.Wallet
import com.lorenziinfo.lifeleveling.data.WalletKind
import com.lorenziinfo.lifeleveling.data.WeightEntry
import com.lorenziinfo.lifeleveling.data.WorkoutPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth
import com.lorenziinfo.lifeleveling.data.addExpense
import com.lorenziinfo.lifeleveling.data.addWater
import com.lorenziinfo.lifeleveling.data.bmr
import com.lorenziinfo.lifeleveling.data.calorieFloor
import com.lorenziinfo.lifeleveling.data.calorieTarget
import com.lorenziinfo.lifeleveling.data.closeCalorieDay
import com.lorenziinfo.lifeleveling.data.consumeItem
import com.lorenziinfo.lifeleveling.data.daysToExpiry
import com.lorenziinfo.lifeleveling.data.deleteTransaction
import com.lorenziinfo.lifeleveling.data.deleteWeight
import com.lorenziinfo.lifeleveling.data.discardItem
import com.lorenziinfo.lifeleveling.data.dueFor
import com.lorenziinfo.lifeleveling.data.editTransaction
import com.lorenziinfo.lifeleveling.data.expiringItems
import com.lorenziinfo.lifeleveling.data.gold
import com.lorenziinfo.lifeleveling.data.creditSummary
import com.lorenziinfo.lifeleveling.data.saveBill
import com.lorenziinfo.lifeleveling.data.duesForMonth
import com.lorenziinfo.lifeleveling.data.logWeight
import com.lorenziinfo.lifeleveling.data.monthSpending
import com.lorenziinfo.lifeleveling.data.payBill
import com.lorenziinfo.lifeleveling.data.tdee
import com.lorenziinfo.lifeleveling.data.transfer
import com.lorenziinfo.lifeleveling.data.waterToday
import com.lorenziinfo.lifeleveling.data.weightProgress

/**
 * Testes do uso do dia a dia: cada um monta um estado do jogo,
 * faz uma ação como o jogador faria e confere o resultado.
 */
class GameFlowTest {

    private val d get() = Game.data
    private val hoje get() = Game.today()

    /** Estado limpo, com todas as conquistas já liberadas (para não somarem XP extra nas contas). */
    private fun base(): GameData = GameData(
        quests = emptyList(),
        achievements = Achievements.all.associate { it.id to "2026-01-01" }
    )

    private fun start(state: GameData) = Game.setDataForTest(state)

    @Before
    fun reset() = start(base())

    // ------------------------------------------------------------------ quests

    @Test
    fun questDaXpDaDificuldadeEFicaFeita() {
        start(base().copy(quests = listOf(Quest(1, "Ler", Stat.INTELIGENCIA, Difficulty.B, daily = false))))
        Game.completeQuest(1)
        assertEquals(50, d.player.totalXp)
        assertTrue(Game.isDone(d.quests.first()))
    }

    @Test
    fun questFeitaDuasVezesNaoDaXpDobrado() {
        start(base().copy(quests = listOf(Quest(1, "Ler", Stat.INTELIGENCIA, Difficulty.B, daily = false))))
        Game.completeQuest(1)
        Game.completeQuest(1)
        assertEquals(50, d.player.totalXp)
    }

    @Test
    fun missaoDiariaCompletaSobeSequenciaEDaBonus() {
        start(base().copy(
            hp = 50,
            quests = listOf(
                Quest(1, "A", Stat.FORCA, Difficulty.E, daily = true),
                Quest(2, "B", Stat.FORCA, Difficulty.E, daily = true)
            )
        ))
        Game.completeQuest(1)
        assertEquals(0, d.player.streak)
        Game.completeQuest(2)
        assertEquals(1, d.player.streak)
        assertEquals(hoje, d.lastDailyClear)
        assertEquals(10 + 10 + 100, d.player.totalXp)
        assertTrue(d.hp > 50 + 20) // +20 da missão diária, além do HP das quests
    }

    @Test
    fun seteDiasSeguidosDaoEscudo() {
        start(base().copy(
            player = Player(streak = 6),
            quests = listOf(Quest(1, "A", Stat.FORCA, Difficulty.E, daily = true))
        ))
        Game.completeQuest(1)
        assertEquals(7, d.player.streak)
        assertEquals(1, d.streakShields)
    }

    @Test
    fun questQueRepeteContaCadaVezESoConcluiNoFim() {
        start(base().copy(quests = listOf(Quest(1, "Encher a garrafa", Stat.VITALIDADE, Difficulty.E, daily = true, times = 4))))
        repeat(3) { Game.completeQuest(1) }
        assertEquals(3, Game.questCount(d.quests.first()))
        assertFalse(Game.isDone(d.quests.first()))
        assertEquals(30, d.player.totalXp)
        Game.completeQuest(1)
        assertTrue(Game.isDone(d.quests.first()))
        assertEquals(40 + 100, d.player.totalXp) // 4 vezes + bônus da Missão Diária (única diária)
        Game.completeQuest(1)
        assertEquals(140, d.player.totalXp)       // depois de concluída não conta mais
    }

    @Test
    fun contadorDaDiariaZeraNoDiaSeguinte() {
        val q = Quest(1, "Encher a garrafa", Stat.VITALIDADE, Difficulty.E, daily = true, times = 4, doneCount = 3, countDate = "2020-01-01")
        assertEquals(0, Game.questCount(q))
    }

    @Test
    fun missaoDiariaEsperaTodasAsRepeticoes() {
        start(base().copy(quests = listOf(
            Quest(1, "Garrafa", Stat.VITALIDADE, Difficulty.E, daily = true, times = 2),
            Quest(2, "Cama", Stat.DISCIPLINA, Difficulty.E, daily = true)
        )))
        Game.completeQuest(2)
        Game.completeQuest(1)
        assertEquals(0, d.player.streak)
        Game.completeQuest(1)
        assertEquals(1, d.player.streak)
    }

    @Test
    fun duplicarCriaCopiaNaoFeitaLogoAbaixo() {
        start(base().copy(quests = listOf(
            Quest(1, "Ler", Stat.INTELIGENCIA, Difficulty.D, daily = false, lastDone = "2026-01-01"),
            Quest(2, "Outra", Stat.FORCA, Difficulty.E, daily = false)
        )))
        Game.duplicateQuest(1)
        assertEquals(3, d.quests.size)
        val copia = d.quests[1]
        assertEquals("Ler", copia.title)
        assertTrue(copia.id != 1L)
        assertNull(copia.lastDone)
        assertEquals(2L, d.quests[2].id)
    }

    @Test
    fun editarQuestMantemOProgresso() {
        start(base().copy(quests = listOf(Quest(1, "Garrafa", Stat.VITALIDADE, Difficulty.E, daily = true, times = 4))))
        Game.completeQuest(1)
        Game.editQuest(d.quests.first().copy(title = "Garrafa 1L", times = 5))
        assertEquals("Garrafa 1L", d.quests.first().title)
        assertEquals(1, Game.questCount(d.quests.first()))
        assertEquals(5, d.quests.first().times)
    }

    @Test
    fun modelosProntosSaoValidos() {
        val quests = com.lorenziinfo.lifeleveling.data.Templates.quests.flatMap { it.items }
        assertTrue(quests.size >= 30)
        assertTrue(quests.all { it.title.isNotBlank() && it.times in 1..20 })
        val goals = com.lorenziinfo.lifeleveling.data.Templates.goals.flatMap { it.items }
        assertTrue(goals.all { it.target > 0 && it.unit.isNotBlank() })
    }

    // --------------------------------------------------------------- objetivos

    @Test
    fun objetivoDaXpNosMarcosENaConclusao() {
        Game.addGoal("Ler 12 livros", Stat.INTELIGENCIA, 12.0, "livros", null)
        val id = d.goals.first().id
        Game.setGoalProgress(id, 2.0)                 // 16%: nenhum marco
        assertEquals(0, d.player.totalXp)
        Game.setGoalProgress(id, 6.0)                 // 50%: marcos de 25% e 50%
        assertEquals(2 * Game.GOAL_MILESTONE_XP, d.player.totalXp)
        Game.setGoalProgress(id, 5.0)                 // voltar não tira nem dá de novo
        Game.setGoalProgress(id, 6.0)
        assertEquals(2 * Game.GOAL_MILESTONE_XP, d.player.totalXp)
        Game.setGoalProgress(id, 12.0)                // concluído
        assertEquals(2 * Game.GOAL_MILESTONE_XP + Game.GOAL_XP, d.player.totalXp)
        assertNotNull(d.goals.first().doneOn)
        // 50 💎 do prêmio + os Cristais normais do XP (1 a cada 5 XP)
        val xpTotal = 2 * Game.GOAL_MILESTONE_XP + Game.GOAL_XP
        assertEquals(50 + 2 * Game.crystalsFor(Game.GOAL_MILESTONE_XP) + Game.crystalsFor(Game.GOAL_XP), d.crystals)
        assertTrue(xpTotal > 0)
        Game.setGoalProgress(id, 13.0)                // concluído não muda mais
        assertEquals(12.0, d.goals.first().current, 0.001)
    }

    @Test
    fun objetivoInvalidoNaoECriado() {
        Game.addGoal("", Stat.FORCA, 10.0, "x", null)
        Game.addGoal("Algo", Stat.FORCA, 0.0, "x", null)
        assertTrue(d.goals.isEmpty())
    }

    // ----------------------------------------------------------------- limpeza

    @Test
    fun xpDaLimpezaDependeDaFrequencia() {
        start(base().copy(cleanTasks = listOf(
            CleanTask(1, "Cozinha", "Louça", 1),
            CleanTask(2, "Banheiro", "Banheiro", 7),
            CleanTask(3, "Quarto", "Janelas", 30)
        )))
        Game.completeClean(1); assertEquals(20, d.player.totalXp)
        Game.completeClean(2); assertEquals(60, d.player.totalXp)
        Game.completeClean(3); assertEquals(120, d.player.totalXp)
        Game.completeClean(3); assertEquals(120, d.player.totalXp) // já feita hoje
    }

    @Test
    fun dungeonSoAvancaNaOrdem() {
        start(base().copy(dungeon = listOf(
            DungeonStep(1, "Lixo", "", 1),
            DungeonStep(2, "Louça", "", 2)
        )))
        Game.completeDungeonStep(2) // pulou a etapa 1
        assertFalse(d.dungeon[1].done)
        assertEquals(0, d.player.totalXp)
        Game.completeDungeonStep(1)
        assertTrue(d.dungeon[0].done)
        assertEquals(50, d.player.totalXp)
    }

    @Test
    fun dungeonCompletaDaBonus() {
        start(base().copy(dungeon = listOf(DungeonStep(1, "Lixo", "", 1))))
        Game.completeDungeonStep(1)
        assertEquals(1, d.dungeonClears)
        assertEquals(50 + 300, d.player.totalXp)
    }

    // ------------------------------------------------------------------ treino

    @Test
    fun treinoPorPlanoDivideXpEntreAtributos() {
        val plano = WorkoutPlan(1, "Muay thai", TrainPlace.ACADEMIA, statSplit = mapOf(Stat.AGILIDADE to 70, Stat.VITALIDADE to 30))
        Game.logPlan(plano, 60, listOf("Sombra"), "")
        assertEquals(1, d.workouts.size)
        assertEquals("Muay thai", d.workouts.first().planName)
        val ag = d.player.statXp[Stat.AGILIDADE] ?: 0
        val vit = d.player.statXp[Stat.VITALIDADE] ?: 0
        assertTrue("Agilidade deve receber mais XP", ag > vit && vit > 0)
    }

    @Test
    fun recordeDeCargaDaBonus() {
        Game.logLift("Supino", 60.0, 8)
        assertEquals(10, d.player.totalXp) // primeira série: sem recorde anterior
        Game.logLift("Supino", 70.0, 8)
        assertEquals(10 + 10 + 40, d.player.totalXp)
        Game.logLift("Supino", 50.0, 8)
        assertEquals(10 + 10 + 40 + 10, d.player.totalXp) // série mais leve: sem bônus
    }

    @Test
    fun serieInvalidaEIgnorada() {
        Game.logLift("Supino", -5.0, 8)
        Game.logLift("Supino", 60.0, 0)
        Game.logLift("", 60.0, 8)
        assertTrue(d.lifts.isEmpty())
    }

    @Test
    fun penalidadePendenteCortaOXpPelaMetade() {
        Game.setDataForTest(base().copy(quests = listOf(
            Quest(1, "Flexões", Stat.FORCA, Difficulty.B, daily = false),
            Quest(2, "PENALIDADE: 50 polichinelos", Stat.DISCIPLINA, Difficulty.C, daily = false, penalty = true),
            Quest(3, "Ler", Stat.INTELIGENCIA, Difficulty.B, daily = false)
        )))
        assertTrue(Game.penaltyActive())
        Game.completeQuest(1)
        assertEquals(25, d.player.totalXp)
        Game.completeQuest(2) // a própria penalidade vale cheio
        assertEquals(60, d.player.totalXp)
        assertFalse(Game.penaltyActive())
        Game.completeQuest(3)
        assertEquals(110, d.player.totalXp)
    }

    @Test
    fun habitoBomContaDaXpAteOLimiteENuncaSome() {
        Game.setDataForTest(base().copy(hp = 90, goodHabits = listOf(com.lorenziinfo.lifeleveling.data.GoodHabit(7, "Água", Stat.VITALIDADE, Difficulty.E, maxPerDay = 2))))
        Game.doGoodHabit(7); Game.doGoodHabit(7)
        assertEquals(20, d.player.totalXp)
        assertTrue(d.hp > 90)
        Game.doGoodHabit(7)
        assertEquals(20, d.player.totalXp)
        val h = d.goodHabits.single()
        assertEquals(3, Game.habitCount(h))
        assertEquals(3, h.total)
        Game.setDataForTest(d.copy(goodHabits = listOf(h.copy(countDate = "2020-01-01"))))
        assertEquals(0, Game.habitCount(d.goodHabits.single()))
        Game.doGoodHabit(7)
        assertEquals(30, d.player.totalXp)
    }

    @Test
    fun serieSemPesoRecordePorRepeticoes() {
        Game.logLift("Flexão", 0.0, 15)
        assertEquals(10, d.player.totalXp)
        Game.logLift("Flexão", 0.0, 20)
        assertEquals(60, d.player.totalXp)
        Game.logLift("Flexão", 0.0, 12)
        assertEquals(70, d.player.totalXp)
        assertEquals(20, Game.bestLift("Flexão")!!.reps)
        assertEquals("peso do corpo x 20", Game.liftLabel(Game.bestLift("Flexão")!!))
        Game.logLift("Flexão", 10.0, 5) // primeira com peso: não compara com as sem peso
        assertEquals(80, d.player.totalXp)
        assertEquals(10.0, Game.bestLift("Flexão")!!.weightKg, 0.0)
    }

    // ---------------------------------------------------------------- finanças

    private fun carteiras() = base().copy(wallets = listOf(
        Wallet(1, "Nubank", WalletKind.BANCO, 1000.0),
        Wallet(2, "Reserva", WalletKind.CAIXINHA, 0.0, parentId = 1),
        Wallet(3, "Caixa", WalletKind.BANCO, 500.0)
    ))

    @Test
    fun gastoTiraDoSaldoEVaiProExtrato() {
        start(carteiras())
        Game.addExpense(45.9, ExpenseCategory.DELIVERY, "iFood", essential = false, walletId = 1)
        assertEquals(954.1, d.wallets.first { it.id == 1L }.balance, 0.001)
        assertEquals(1, d.transactions.size)
        assertEquals(1454.1, Game.gold(), 0.001)
    }

    @Test
    fun transferenciaNaoMudaOGold() {
        start(carteiras())
        Game.transfer(1, 3, 200.0)
        assertEquals(800.0, d.wallets.first { it.id == 1L }.balance, 0.001)
        assertEquals(700.0, d.wallets.first { it.id == 3L }.balance, 0.001)
        assertEquals(1500.0, Game.gold(), 0.001)
        assertTrue(Game.monthSpending(hoje.substring(0, 7)).isEmpty()) // transferência não é gasto
    }

    @Test
    fun guardarNaCaixinhaDaXp() {
        start(carteiras())
        Game.transfer(1, 2, 100.0)
        assertEquals(15, d.player.totalXp)
    }

    @Test
    fun apagarGastoDevolveOSaldo() {
        start(carteiras())
        Game.addExpense(100.0, ExpenseCategory.MERCADO, "Mercado", essential = true, walletId = 1)
        Game.deleteTransaction(d.transactions.first().id)
        assertEquals(1000.0, d.wallets.first { it.id == 1L }.balance, 0.001)
        assertTrue(d.transactions.isEmpty())
    }

    @Test
    fun apagarTransferenciaDesfazNasDuasContas() {
        start(carteiras())
        Game.transfer(1, 3, 200.0)
        Game.deleteTransaction(d.transactions.first().id)
        assertEquals(1000.0, d.wallets.first { it.id == 1L }.balance, 0.001)
        assertEquals(500.0, d.wallets.first { it.id == 3L }.balance, 0.001)
    }

    @Test
    fun editarValorAjustaOSaldo() {
        start(carteiras())
        Game.addExpense(100.0, ExpenseCategory.MERCADO, "Mercado", essential = true, walletId = 1)
        val t = d.transactions.first()
        Game.editTransaction(t.copy(amount = 30.0))
        assertEquals(970.0, d.wallets.first { it.id == 1L }.balance, 0.001)
    }

    @Test
    fun editarContaDoGastoMoveOSaldo() {
        start(carteiras())
        Game.addExpense(100.0, ExpenseCategory.MERCADO, "Mercado", essential = true, walletId = 1)
        Game.editTransaction(d.transactions.first().copy(walletId = 3))
        assertEquals(1000.0, d.wallets.first { it.id == 1L }.balance, 0.001)
        assertEquals(400.0, d.wallets.first { it.id == 3L }.balance, 0.001)
    }

    @Test
    fun pagarContaSoUmaVezPorMes() {
        val mes = YearMonth.now()
        val conta = Bill(10, "Internet", 150.0, BillKind.FIXA, 10, mes.toString())
        start(carteiras().copy(bills = listOf(conta)))
        val due = Game.dueFor(conta, mes)!!
        Game.payBill(due, 150.0, 1)
        Game.payBill(due.copy(bill = d.bills.first()), 150.0, 1)
        assertEquals(850.0, d.wallets.first { it.id == 1L }.balance, 0.001)
        assertTrue(mes.toString() in d.bills.first().paidMonths)
    }

    @Test
    fun apagarPagamentoReabreAConta() {
        val mes = YearMonth.now()
        val conta = Bill(10, "Internet", 150.0, BillKind.FIXA, 10, mes.toString())
        start(carteiras().copy(bills = listOf(conta)))
        Game.payBill(Game.dueFor(conta, mes)!!, 150.0, 1)
        Game.deleteTransaction(d.transactions.first().id)
        assertFalse(mes.toString() in d.bills.first().paidMonths)
        assertEquals(1000.0, d.wallets.first { it.id == 1L }.balance, 0.001)
    }

    @Test
    fun xpPorRegistrarGastoTemLimiteDiario() {
        start(carteiras())
        repeat(7) { Game.addExpense(1.0, ExpenseCategory.OUTROS, "x", essential = true, walletId = 1) }
        assertEquals(5 * 5, d.player.totalXp)
        assertEquals(7, d.transactions.map { it.id }.distinct().size) // nenhum id repetido
    }

    @Test
    fun olhoEscondeOsValoresSoNaTela() {
        start(carteiras())
        assertEquals(Game.money(1500.0), Game.showMoney(Game.gold()))
        Game.setHideMoney(true)
        assertEquals("R$ •••••", Game.showMoney(Game.gold()))
        assertEquals("Gasto registrado: R$ ••••• (+5 XP)", Game.maskMoney("Gasto registrado: R$ 1.032,90 (+5 XP)"))
        // o que fica salvo continua com o valor de verdade
        Game.addExpense(45.9, ExpenseCategory.DELIVERY, "iFood", essential = false, walletId = 1)
        assertTrue(d.log.first().text.contains("45,90"))
        Game.setHideMoney(false)
        assertEquals("Gasto: R$ 45,90", Game.maskMoney("Gasto: R$ 45,90"))
    }

    // ------------------------------------------------------------------- dieta

    private fun perfil(goal: DietGoal = DietGoal.EMAGRECER) = base().copy(
        dietProfile = DietProfile(
            sex = Sex.MASCULINO,
            birthDate = LocalDate.now().minusYears(35).minusDays(1).toString(),
            heightCm = 169,
            goal = goal
        ),
        weights = listOf(WeightEntry("2026-01-01", 90.0))
    )

    @Test
    fun taxaMetabolicaPelaFormulaDeMifflin() {
        start(perfil())
        // 10*90 + 6,25*169 - 5*35 + 5 = 1786,25
        assertEquals(1786, Game.bmr())
        assertEquals((1786 * 1.2).toInt(), Game.tdee())
    }

    @Test
    fun metaParaEmagrecerNuncaFicaAbaixoDoPiso() {
        start(perfil())
        val target = Game.calorieTarget()!!
        assertTrue(target >= Game.calorieFloor())
        assertTrue(target >= 1500)
    }

    @Test
    fun perfilIncompletoNaoTemMeta() {
        start(base())
        assertNull(Game.calorieTarget())
    }

    @Test
    fun fecharDiaDentroDaMetaDaXp() {
        start(perfil(DietGoal.MANTER))
        val alvo = Game.calorieTarget()!!
        start(d.copy(meals = listOf(Meal(1, hoje, MealType.ALMOCO, healthy = true, kcal = alvo))))
        Game.closeCalorieDay()
        assertEquals(30, d.player.totalXp)
        assertEquals(hoje, d.calorieDayClosed)
    }

    @Test
    fun fecharDiaAcimaDaMetaNaoDaXp() {
        start(perfil(DietGoal.MANTER))
        val alvo = Game.calorieTarget()!!
        start(d.copy(meals = listOf(Meal(1, hoje, MealType.ALMOCO, healthy = false, kcal = alvo + 600))))
        Game.closeCalorieDay()
        assertEquals(0, d.player.totalXp)
        assertEquals(hoje, d.calorieDayClosed)
    }

    @Test
    fun metaDeAguaDaXpSoUmaVezPorDia() {
        start(base().copy(waterGoalMl = 500))
        Game.addWater(1)
        Game.addWater(1)
        Game.addWater(1)
        assertEquals(15, d.player.totalXp)
        assertEquals(750, Game.waterToday())
    }

    @Test
    fun pesoAbsurdoEIgnoradoESegundaPesagemCorrige() {
        Game.logWeight(5.0)
        Game.logWeight(900.0)
        assertTrue(d.weights.isEmpty())
        Game.logWeight(90.0)
        Game.logWeight(89.5)
        assertEquals(1, d.weights.size)
        assertEquals(89.5, d.weights.first().kg, 0.001)
        assertEquals(10, d.player.totalXp) // só a primeira pesagem do dia dá XP
    }

    // ---------------------------------------------------- loja, escudos e HP

    @Test
    fun lojaSoVendeComCristaisSuficientes() {
        start(base().copy(crystals = 20, rewards = listOf(Reward(1, "Episódio", 30))))
        Game.buyReward(1)
        assertEquals(20, d.crystals)
        start(d.copy(crystals = 50))
        Game.buyReward(1)
        assertEquals(20, d.crystals)
    }

    @Test
    fun escudoCustaCristaisETemMaximo() {
        start(base().copy(crystals = 1000))
        repeat(5) { Game.buyShield() }
        assertEquals(Game.MAX_SHIELDS, d.streakShields)
        assertEquals(1000 - Game.MAX_SHIELDS * Game.SHIELD_COST, d.crystals)
    }

    @Test
    fun hpZeradoDaPenalidade() {
        start(base().copy(hp = 10, crystals = 80, badHabits = listOf(BadHabit(1, "Doce", 15))))
        Game.registerBadHabit(1)
        assertEquals(50, d.hp)
        assertEquals(30, d.crystals)
        assertEquals(1, d.quests.count { it.penalty })
        Game.registerBadHabit(1) // HP 35: sem nova penalidade
        assertEquals(35, d.hp)
        assertEquals(1, d.quests.count { it.penalty })
    }

    // ------------------------------------------------------- virada de dia

    @Test
    fun doisDiasSemAbrirComDoisEscudos() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val estado = base().copy(
            player = Player(streak = 12),
            streakShields = 2,
            quests = listOf(Quest(1, "A", Stat.FORCA, Difficulty.E, daily = true)),
            lastDayChecked = "2026-12-17",
            lastDailyClear = "2026-12-17" // pulou 18 e 19
        )
        val r = Game.rolloverDay(estado, hojeFixo)
        assertEquals(12, r.player.streak)
        assertEquals(0, r.streakShields)
        assertTrue(r.shieldDays.containsAll(listOf("2026-12-18", "2026-12-19")))
    }

    @Test
    fun maisDiasPerdidosQueEscudosZeraASequencia() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val estado = base().copy(
            player = Player(streak = 12),
            streakShields = 2,
            quests = listOf(Quest(1, "A", Stat.FORCA, Difficulty.E, daily = true)),
            lastDayChecked = "2026-12-15",
            lastDailyClear = "2026-12-15" // 4 dias perdidos
        )
        val r = Game.rolloverDay(estado, hojeFixo)
        assertEquals(0, r.player.streak)
        assertEquals(2, r.streakShields) // escudos não são gastos à toa
        assertEquals(1, r.quests.count { it.penalty })
    }

    @Test
    fun penalidadeNaoAcumulaSeJaTemUmaPendente() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val estado = base().copy(
            player = Player(streak = 3),
            quests = listOf(
                Quest(1, "A", Stat.FORCA, Difficulty.E, daily = true),
                Quest(2, "Penalidade", Stat.DISCIPLINA, Difficulty.C, daily = false, penalty = true)
            ),
            lastDayChecked = "2026-12-18",
            lastDailyClear = "2026-12-10"
        )
        val r = Game.rolloverDay(estado, hojeFixo)
        assertEquals(1, r.quests.count { it.penalty })
    }

    @Test
    fun mesmoDiaNaoMudaNada() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val estado = base().copy(lastDayChecked = "2026-12-20")
        assertSame(estado, Game.rolloverDay(estado, hojeFixo))
    }

    // ------------------------------------------------------------ prestígio

    @Test
    fun prestigioVoltaAoNivel1EMantemAtributos() {
        val stats = Stat.entries.associateWith { 40 }
        start(base().copy(player = Player(level = 100, stats = stats)))
        Game.doPrestige()
        assertEquals(1, d.player.level)
        assertEquals(1, d.player.prestige)
        assertEquals(stats, d.player.stats)
    }

    @Test
    fun prestigioAntesDoNivel100NaoFazNada() {
        start(base().copy(player = Player(level = 99)))
        Game.doPrestige()
        assertEquals(99, d.player.level)
        assertEquals(0, d.player.prestige)
    }

    // ---------------------------------------------------------- inventário

    @Test
    fun consumirDiminuiESomeNoZero() {
        start(base().copy(items = listOf(Item(1, "Iogurte", ItemCategory.ALIMENTOS, quantity = 2))))
        Game.consumeItem(1)
        assertEquals(1, d.items.first().quantity)
        Game.consumeItem(1)
        assertTrue(d.items.isEmpty())
    }

    @Test
    fun jogarForaTiraDoInventario() {
        start(base().copy(items = listOf(Item(1, "Leite", ItemCategory.ALIMENTOS, expiry = "2020-01-01"))))
        Game.discardItem(1)
        assertTrue(d.items.isEmpty())
    }

    // ------------------------------------------------- enfraquecimento

    @Test
    fun atributoParadoEnfraqueceDepoisDaTolerancia() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val estado = base().copy(
            player = Player(stats = Stat.entries.associateWith { 3 }, statXp = Stat.entries.associateWith { 10 }),
            lastDayChecked = "2026-12-19",
            statLastXp = Stat.entries.associateWith { "2026-12-20" } + (Stat.FORCA to "2026-12-01") // 19 dias sem treinar
        )
        val r = Game.rolloverDay(estado, hojeFixo)
        // tolerância até 08/12; de 08/12 a 20/12 = 12 dias x 5 XP = 60 XP perdidos: 10 - 60 → perde 1 ponto; de 2 para 3 custa 115, fica 65
        assertEquals(2, r.player.stats[Stat.FORCA])
        assertEquals(65, r.player.statXp[Stat.FORCA])
        assertEquals(3, r.player.stats[Stat.INTELIGENCIA]) // os outros não mudam
        // no dia seguinte só cobra 1 dia (não repete o que já cobrou)
        val r2 = Game.rolloverDay(r, hojeFixo.plusDays(1))
        assertEquals(60, r2.player.statXp[Stat.FORCA])
    }

    @Test
    fun atributoNuncaCaiAbaixoDe1() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val estado = base().copy(
            player = Player(stats = Stat.entries.associateWith { 1 }, statXp = Stat.entries.associateWith { 0 }),
            lastDayChecked = "2026-12-19",
            statLastXp = Stat.entries.associateWith { "2025-01-01" }
        )
        val r = Game.rolloverDay(estado, hojeFixo)
        Stat.entries.forEach { assertEquals(1, r.player.stats[it]); assertEquals(0, r.player.statXp[it]) }
    }

    @Test
    fun ganharXpZeraAContagemEDesligadoNaoEnfraquece() {
        Game.logLift("Supino", 60.0, 8)
        assertEquals(Game.today(), d.statLastXp[Stat.FORCA])
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val parado = base().copy(
            settings = Settings(statDecay = false),
            player = Player(stats = Stat.entries.associateWith { 5 }),
            lastDayChecked = "2026-12-19",
            statLastXp = Stat.entries.associateWith { "2026-01-01" }
        )
        assertEquals(5, Game.rolloverDay(parado, hojeFixo).player.stats[Stat.FORCA])
    }

    @Test
    fun dadosAntigosNaoPerdemNadaNaAtualizacao() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val antigo = base().copy(player = Player(stats = Stat.entries.associateWith { 4 }), lastDayChecked = "2026-12-19")
        val r = Game.rolloverDay(antigo, hojeFixo)
        assertEquals(4, r.player.stats[Stat.FORCA])
        assertEquals("2026-12-20", r.statLastXp[Stat.FORCA]) // começa a contar a partir de hoje
    }

    // ----------------------------------------------------------- água em ml

    @Test
    fun aguaEmMlBateAMetaUmaVez() {
        start(base().copy(waterGoalMl = 1000))
        Game.addWaterMl(250)
        Game.addWaterMl(500)
        assertEquals(0, d.player.totalXp)
        Game.addWaterMl(250)
        assertEquals(15, d.player.totalXp)
        Game.addWaterMl(300)
        assertEquals(15, d.player.totalXp)
        assertEquals(1300, Game.waterToday())
        Game.addWaterMl(-5000)
        assertEquals(0, Game.waterToday())
    }

    // -------------------------------------------------------------- IMC

    @Test
    fun imcEFaixas() {
        start(base().copy(dietProfile = DietProfile(heightCm = 169), weights = listOf(WeightEntry("2026-01-01", 95.0))))
        assertEquals(33.26, Game.bmi()!!, 0.01)
        assertEquals(BmiClass.OBESIDADE_1, Game.bmiClass(Game.bmi()!!))
        assertEquals(BmiClass.ABAIXO, Game.bmiClass(18.0))
        assertEquals(BmiClass.ADEQUADO, Game.bmiClass(22.0))
        assertEquals(BmiClass.SOBREPESO, Game.bmiClass(27.0))
        assertEquals(BmiClass.OBESIDADE_3, Game.bmiClass(41.0))
        val (min, max) = Game.healthyWeightRange(169)!!
        assertEquals(52.8, min, 0.1)
        assertEquals(71.1, max, 0.1)
        start(base())
        assertNull(Game.bmi())
    }

    // ------------------------------------------------------- mapa muscular

    @Test
    fun treinoGuardaOsMusculosEMapaAcende() {
        val plano = WorkoutPlan(
            1, "Peito e tríceps", TrainPlace.ACADEMIA,
            exercises = listOf(
                Exercise("Supino", muscles = listOf(Muscle.PEITO, Muscle.TRICEPS)),
                Exercise("Tríceps corda", muscles = listOf(Muscle.TRICEPS))
            ),
            statSplit = mapOf(Stat.FORCA to 100)
        )
        start(base().copy(plans = listOf(plano)))
        Game.logPlan(plano, 50, listOf("Supino"), "")
        assertEquals(listOf(Muscle.PEITO, Muscle.TRICEPS), d.workouts.first().muscles)
        Game.logLift("Supino", 60.0, 8)
        val act = Game.muscleActivity(7)
        assertEquals(2, act[Muscle.PEITO])
        assertNull(act[Muscle.QUADRICEPS])
        assertEquals(Game.today(), Game.lastTrained(Muscle.TRICEPS))
    }

    @Test
    fun sugestaoDeAtributosPelosMusculos() {
        assertEquals(mapOf(Stat.FORCA to 100), Game.splitForMuscles(listOf(Muscle.PEITO, Muscle.TRICEPS)))
        val pernas = Game.splitForMuscles(listOf(Muscle.QUADRICEPS, Muscle.GLUTEOS))
        assertEquals(60, pernas[Stat.FORCA]); assertEquals(40, pernas[Stat.AGILIDADE])
        assertEquals(100, Game.splitForMuscles(Muscle.entries).values.sum())
        assertTrue(Game.splitForMuscles(emptyList()).isEmpty())
    }

    @Test
    fun modelosDeLimpezaValidos() {
        val todos = Templates.cleaning.flatMap { it.items }
        assertTrue(todos.size >= 30)
        assertTrue(todos.all { it.title.isNotBlank() && it.everyDays in 1..90 })
    }

    // ----------------------------------------------------------- utilidades

    @Test
    fun desfazerVoltaOEstadoAnterior() {
        start(carteiras())
        Game.addExpense(100.0, ExpenseCategory.MERCADO, "Mercado", essential = true, walletId = 1)
        Game.undo()
        assertEquals(1000.0, d.wallets.first { it.id == 1L }.balance, 0.001)
        assertTrue(d.transactions.isEmpty())
    }

    @Test
    fun identificadoresNuncaRepetem() {
        val ids = (1..5000).map { Game.nextId() }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun relatorioDeErroTemOMotivoEFicaCurto() {
        val erro = IllegalStateException("teste de travamento")
        val texto = CrashLog.build(null, Thread.currentThread(), erro)
        assertTrue(texto.contains("teste de travamento"))
        assertTrue(texto.contains("Versão do app"))
        val grande = RuntimeException("x".repeat(20_000))
        assertTrue(CrashLog.build(null, Thread.currentThread(), grande).length < 7_000)
    }

    // ------------------------------------------------------ arquivo histórico

    private fun tx(id: Long, date: String) =
        com.lorenziinfo.lifeleveling.data.Transaction(id, date, 10.0, income = false, walletId = null)

    @Test
    fun registrosAntigosVaoProArquivo() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val estado = base().copy(
            transactions = listOf(tx(1, "2026-12-01"), tx(2, "2025-12-21"), tx(3, "2025-12-19"), tx(4, "2024-05-01")),
            meals = listOf(
                Meal(1, "2026-12-01", MealType.ALMOCO, healthy = true),
                Meal(2, "2026-08-01", MealType.ALMOCO, healthy = true)
            )
        )
        val (fica, vai) = Game.splitForArchive(estado, hojeFixo)
        assertEquals(listOf(1L, 2L), fica.transactions.map { it.id }) // até 365 dias continua
        assertEquals(listOf(3L, 4L), vai.transactions.map { it.id })
        assertEquals(listOf(1L), fica.meals.map { it.id })            // refeições: 90 dias
        assertEquals(listOf(2L), vai.meals.map { it.id })
    }

    @Test
    fun arquivoNaoRepeteRegistros() {
        val a = com.lorenziinfo.lifeleveling.data.Archive(transactions = listOf(tx(3, "2025-01-01"), tx(4, "2024-01-01")))
        val b = com.lorenziinfo.lifeleveling.data.Archive(transactions = listOf(tx(3, "2025-01-01"), tx(5, "2025-06-01")))
        val m = Game.mergeArchive(a, b)
        assertEquals(listOf(5L, 3L, 4L), m.transactions.map { it.id })
    }

    @Test
    fun backupDevolveOHistoricoCompleto() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val estado = base().copy(transactions = listOf(tx(1, "2026-12-01"), tx(2, "2024-01-01")))
        val (fica, vai) = Game.splitForArchive(estado, hojeFixo)
        val completo = Game.withArchive(fica.copy(archivedTx = 1), vai)
        assertEquals(listOf(1L, 2L), completo.transactions.map { it.id })
        assertEquals(0, completo.archivedTx)
        // Ler de novo o backup e arquivar dá o mesmo resultado
        assertEquals(fica.transactions, Game.splitForArchive(completo, hojeFixo).first.transactions)
    }

    // -------------------------------------------------------- progresso do peso

    @Test
    fun progressoDaMetaDePeso() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val pesos = listOf(WeightEntry("2026-10-01", 120.0), WeightEntry("2026-12-20", 110.0))
        val p = Game.weightProgress(pesos, 100.0, hojeFixo)!!
        assertEquals(0.5f, p.goalFraction!!, 0.001f)
        assertEquals(-10.0, p.change, 0.001)
        assertNull(p.goalReachedOn)
    }

    @Test
    fun ritmoEPrevisaoPelasUltimasSemanas() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        // perdendo 0,5 kg por semana nas últimas 4 semanas
        val pesos = (0..4).map { w -> WeightEntry(hojeFixo.minusWeeks((4 - w).toLong()).toString(), 112.0 - 0.5 * w) }
        val p = Game.weightProgress(pesos, 100.0, hojeFixo)!!
        assertEquals(-0.5, p.weeklyRate!!, 0.01)
        // faltam 10 kg a 0,5 kg/semana = 20 semanas
        assertEquals(hojeFixo.plusWeeks(20).toEpochDay().toDouble(), p.eta!!.toEpochDay().toDouble(), 2.0)
    }

    @Test
    fun semPrevisaoSeEstaIndoProLadoContrario() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val pesos = listOf(WeightEntry("2026-12-01", 110.0), WeightEntry("2026-12-20", 112.0))
        val p = Game.weightProgress(pesos, 100.0, hojeFixo)!!
        assertTrue(p.weeklyRate!! > 0)
        assertNull(p.eta)
        assertEquals(0f, p.goalFraction!!, 0.001f) // não fica negativo
    }

    @Test
    fun metaAlcancadaGuardaADataEMenorPeso() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val pesos = listOf(
            WeightEntry("2026-06-01", 105.0), WeightEntry("2026-09-01", 99.0), WeightEntry("2026-12-01", 101.0)
        )
        val p = Game.weightProgress(pesos, 100.0, hojeFixo)!!
        assertEquals("2026-09-01", p.goalReachedOn)
        assertEquals("2026-09-01", p.lowest.date)
        assertNull(p.weeklyRate) // só uma pesagem nas últimas 6 semanas
    }

    @Test
    fun metaDeGanharMassaTambemMedeProgresso() {
        val hojeFixo = LocalDate.of(2026, 12, 20)
        val pesos = listOf(WeightEntry("2026-10-01", 60.0), WeightEntry("2026-12-20", 63.0))
        val p = Game.weightProgress(pesos, 66.0, hojeFixo)!!
        assertEquals(0.5f, p.goalFraction!!, 0.001f)
    }

    @Test
    fun semPesagemNaoTemProgresso() {
        assertNull(Game.weightProgress(emptyList(), 90.0, LocalDate.of(2026, 12, 20)))
    }

    @Test
    fun apagarPesagem() {
        start(base().copy(weights = listOf(WeightEntry("2026-12-01", 100.0), WeightEntry("2026-12-02", 99.0))))
        Game.deleteWeight("2026-12-01")
        assertEquals(listOf("2026-12-02"), d.weights.map { it.date })
    }

    @Test
    fun alimentoProximoDoVencimentoApareceNoAviso() {
        val amanha = LocalDate.now().plusDays(1).toString()
        val longe = LocalDate.now().plusDays(30).toString()
        start(base().copy(items = listOf(
            Item(1, "Pão", ItemCategory.ALIMENTOS, expiry = amanha),
            Item(2, "Arroz", ItemCategory.ALIMENTOS, expiry = longe)
        )))
        val avisos = Game.expiringItems(3)
        assertEquals(listOf(1L), avisos.map { it.id })
        assertNotNull(Game.daysToExpiry(avisos.first()))
    }

    // ------------------------------------------------------------ saúde e lesões

    private fun comCondicao(vararg c: HealthCondition, goal: DietGoal = DietGoal.EMAGRECER) =
        perfil(goal).let { it.copy(dietProfile = it.dietProfile.copy(conditions = c.toList())) }

    @Test
    fun gestanteNaoConsegueComecarJejumNemTemDeficit() {
        start(comCondicao(HealthCondition.GESTANTE))
        assertNotNull(Game.fastingBlockReason())
        Game.startFast(16)
        assertNull(d.activeFast)
        assertEquals(maxOf(Game.tdee()!!, Game.calorieFloor()), Game.calorieTarget())
    }

    @Test
    fun diabetesExigeLiberacaoMedicaEMostraCarboidratos() {
        start(comCondicao(HealthCondition.DIABETES_2))
        assertNull(Game.fastingBlockReason())
        assertTrue(Game.fastingNeedsDoctor())
        assertTrue(Game.tracksCarbs())
        assertTrue(Game.healthTips().any { it.first == "Diabetes" })
        Game.addMeal(MealType.ALMOCO, "Arroz e feijão", true, 600, 30, 70)
        assertEquals(70, Game.carbsToday())
    }

    @Test
    fun doencaRenalDesligaMetaDeProteina() {
        start(comCondicao(HealthCondition.DOENCA_RENAL))
        assertNull(Game.proteinTarget())
        start(perfil())
        assertNotNull(Game.proteinTarget())
    }

    @Test
    fun lowCarbMostraCampoDeCarboidrato() {
        start(perfil().let { it.copy(dietProfile = it.dietProfile.copy(style = DietStyle.LOW_CARB)) })
        assertTrue(Game.tracksCarbs())
        start(perfil())
        assertTrue(!Game.tracksCarbs())
    }

    @Test
    fun lesaoNoJoelhoAvisaNoAgachamentoENaoNoSupino() {
        start(base())
        Game.addInjury(BodyArea.JOELHO, null, "Direito", "condromalácia")
        val agacho = Exercise("Agachamento", 4, "10", muscles = listOf(Muscle.QUADRICEPS, Muscle.GLUTEOS))
        val supino = Exercise("Supino", 4, "10", muscles = listOf(Muscle.PEITO, Muscle.TRICEPS))
        assertEquals(1, Game.injuriesFor(agacho).size)
        assertTrue(Game.injuriesFor(supino).isEmpty())
        assertTrue(Muscle.QUADRICEPS in Game.injuredMuscles())
        Game.healInjury(d.injuries.first().id)
        assertTrue(Game.activeInjuries().isEmpty())
        assertTrue(Game.injuriesFor(agacho).isEmpty())
    }

    @Test
    fun lesaoEmMusculoEspecificoPrecisaDoMusculo() {
        start(base())
        Game.addInjury(BodyArea.MUSCULO, null, "", "")
        assertTrue(d.injuries.isEmpty())
        Game.addInjury(BodyArea.MUSCULO, Muscle.LOMBAR, "", "")
        assertEquals(setOf(Muscle.LOMBAR), Game.injuredMuscles())
    }

    @Test
    fun atividadesProntasSomam100EMuayThaiNaoEFixo() {
        val todas = Templates.activities.flatMap { it.items }
        assertTrue(todas.size >= 20)
        todas.forEach { a ->
            assertEquals(a.name, 100, a.split.values.sum())
            assertTrue(a.name, a.exercises.isNotEmpty())
        }
        assertTrue(Defaults.plans().none { it.name.contains("Muay", ignoreCase = true) })
    }

    // ------------------------------------------------- acessibilidade e transferência

    @Test
    fun tamanhoDoTextoFicaEntreLimites() {
        start(base())
        Game.setA11y(Accessibility(fontScale = 5f, bold = true))
        assertEquals(2f, Game.a11y.fontScale, 0.001f)
        assertTrue(Game.a11y.bold)
        Game.setA11y(Accessibility(fontScale = 0.1f))
        assertEquals(0.85f, Game.a11y.fontScale, 0.001f)
    }

    @Test
    fun transferenciaPorQrVoltaIgualEComCodigoErradoFalha() {
        val json = "{\"player\":{\"name\":\"Teste\"}," + "\"log\":[" + (1..400).joinToString(",") { "{\"date\":\"2026-12-21\",\"text\":\"linha $it\"}" } + "]}"
        val s = Transfer.encode(json, "ABC234")
        assertTrue(s.frames.size > 1)
        assertTrue(s.frames.all { it.startsWith("LLT1:") && it.length < 420 })
        assertEquals(json, Transfer.decode(s.frames.shuffled(), "abc234"))
        assertNull(Transfer.decode(s.frames, "ZZZ999"))
        assertNull(Transfer.decode(s.frames.drop(1), "ABC234"))
    }

    // ------------------------------------------ dias da semana, datas e duplicar

    @Test
    fun diariaSoEmAlgunsDiasNaoContaNosOutros() {
        start(base())
        val hoje = LocalDate.now().dayOfWeek.value
        val outro = if (hoje == 7) 1 else hoje + 1
        Game.addQuest("Levar o lixo", Stat.DISCIPLINA, Difficulty.E, true, weekdays = listOf(outro))
        val lixo = d.quests.last()
        assertTrue(!Game.activeOn(lixo))
        assertTrue(Game.dailyToday().none { it.id == lixo.id })
        assertTrue(Game.activeOn(lixo, LocalDate.now().plusDays(1)))
        // todos os dias marcados = todo dia (lista vazia)
        Game.addQuest("Beber água", Stat.VITALIDADE, Difficulty.E, true, weekdays = (1..7).toList())
        assertTrue(d.quests.last().weekdays.isEmpty())
    }

    @Test
    fun questComDataFicaAgendadaEDepoisAtrasada() {
        start(base())
        val amanha = LocalDate.now().plusDays(1).toString()
        val ontem = LocalDate.now().minusDays(1).toString()
        Game.addQuest("Pagar boleto", Stat.DISCIPLINA, Difficulty.D, false, dueDate = amanha)
        Game.addQuest("Levar o carro", Stat.DISCIPLINA, Difficulty.D, false, dueDate = ontem)
        assertTrue(Game.isScheduled(d.quests[d.quests.size - 2]))
        assertTrue(Game.isLate(d.quests.last()))
        // diária não guarda data
        Game.addQuest("Diária", Stat.DISCIPLINA, Difficulty.D, true, dueDate = amanha)
        assertNull(d.quests.last().dueDate)
    }

    @Test
    fun limpezaEmDiasFixosDaSemana() {
        val terca = LocalDate.of(2026, 12, 22) // terça-feira
        assertEquals(0, Game.weekdayDueIn(listOf(2, 5), null, terca))
        assertEquals(3, Game.weekdayDueIn(listOf(2, 5), terca.toString(), terca))
        // quarta sem ter feito na terça: venceu há 1 dia
        assertEquals(-1, Game.weekdayDueIn(listOf(2, 5), "2026-12-18", terca.plusDays(1)))
    }

    @Test
    fun duplicarTarefasObjetivosTreinosERecompensas() {
        start(base())
        Game.addCleanTask("Cozinha", "Lavar louça", 1)
        val t = d.cleanTasks.last()
        Game.duplicateCleanTask(t.id)
        assertEquals(2, d.cleanTasks.count { it.title == "Lavar louça" })
        Game.addGoal("Ler 12 livros", Stat.INTELIGENCIA, 12.0, "livros", null)
        Game.duplicateGoal(d.goals.last().id)
        assertEquals(2, d.goals.count { it.title == "Ler 12 livros" })
        val plans = d.plans.size
        Game.duplicatePlan(d.plans.first().id)
        assertEquals(plans + 1, d.plans.size)
        val rewards = d.rewards.size
        Game.duplicateReward(d.rewards.first().id)
        assertEquals(rewards + 1, d.rewards.size)
    }

    // ------------------------------------------ desmarcar, repetir e pets

    /** Conquistas já liberadas, para o XP delas não atrapalhar as contas. */
    private fun semConquistas(g: com.lorenziinfo.lifeleveling.data.GameData) =
        g.copy(achievements = com.lorenziinfo.lifeleveling.data.Achievements.all.associate { it.id to "2026-01-01" })

    @Test
    fun desmarcarDevolveXpECristais() {
        start(semConquistas(base()))
        Game.addQuest("Ler", Stat.INTELIGENCIA, Difficulty.C, false)
        val q = d.quests.last()
        val xp0 = d.player.totalXp
        val c0 = d.crystals
        Game.completeQuest(q.id)
        assertTrue(d.player.totalXp > xp0)
        assertTrue(Game.canUncheck(d.quests.last()))
        Game.uncheckQuest(q.id)
        assertEquals(xp0, d.player.totalXp)
        assertEquals(c0, d.crystals)
        assertTrue(!Game.isDone(d.quests.last()))
    }

    @Test
    fun desmarcarDiariaTiraOBonusDaMissao() {
        start(semConquistas(base().copy(quests = emptyList())))
        Game.addQuest("Beber água", Stat.VITALIDADE, Difficulty.E, true)
        val q = d.quests.last()
        val streak0 = d.player.streak
        val xp0 = d.player.totalXp
        Game.completeQuest(q.id)
        assertEquals(Game.today(), d.lastDailyClear)
        assertEquals(streak0 + 1, d.player.streak)
        Game.uncheckQuest(q.id)
        assertEquals("", d.lastDailyClear)
        assertEquals(streak0, d.player.streak)
        assertEquals(xp0, d.player.totalXp)
    }

    @Test
    fun questMensalVaiParaOProximoMes() {
        start(base())
        val hoje = LocalDate.now()
        Game.addQuest("Pagar aluguel", Stat.DISCIPLINA, Difficulty.C, false, dueDate = hoje.toString(), recur = "MENSAL")
        val q = d.quests.last()
        assertTrue(!Game.isScheduled(q))
        Game.completeQuest(q.id)
        val after = d.quests.last()
        assertEquals(hoje.plusMonths(1).toString(), after.dueDate)
        assertTrue(Game.isScheduled(after))
        assertTrue(!Game.isDone(after))
        Game.uncheckQuest(q.id)
        assertEquals(hoje.toString(), d.quests.last().dueDate)
        assertEquals(hoje.plusYears(1).toString(), Game.nextRecur(hoje.toString(), "ANUAL"))
        assertEquals(hoje.plusWeeks(1).toString(), Game.nextRecur(hoje.toString(), "SEMANAL"))
    }

    @Test
    fun cuidarDoPetAumentaOVinculo() {
        start(base())
        Game.update { g -> g.copy(pets = listOf(Pet(77, "Mingau", PetSpecies.GATO))) }
        assertTrue(petCareFor(PetSpecies.GATO).any { it.title.contains("areia") })
        assertTrue(petCareFor(PetSpecies.CACHORRO).none { it.title.contains("areia") })
        Game.addQuest("Dar comida (Mingau)", Stat.DISCIPLINA, Difficulty.E, true, petId = 77)
        Game.completeQuest(d.quests.last().id)
        assertEquals(1, d.pets.first().bond)
        assertEquals(1, petBondLevel(d.pets.first()))
        Game.uncheckQuest(d.quests.last().id)
        assertEquals(0, d.pets.first().bond)
    }

    // ------------------------------------------------ objetivos ligados a outras telas

    @Test
    fun objetivoDeDinheiroSegueOSaldo() {
        start(semConquistas(base().copy(wallets = listOf(
            com.lorenziinfo.lifeleveling.data.Wallet(1, "Nubank", com.lorenziinfo.lifeleveling.data.WalletKind.BANCO, 100.0),
            com.lorenziinfo.lifeleveling.data.Wallet(2, "Reserva", com.lorenziinfo.lifeleveling.data.WalletKind.CAIXINHA, 400.0, parentId = 1)
        ))))
        Game.addGoal("Juntar R$ 1.000", Stat.DISCIPLINA, 1000.0, "", null, com.lorenziinfo.lifeleveling.data.GoalLink.SALDO)
        assertEquals(500.0, d.goals[0].current, 0.001)
        assertEquals(2, d.goals[0].milestones)
        Game.addGoal("Reserva", Stat.DISCIPLINA, 600.0, "", null, com.lorenziinfo.lifeleveling.data.GoalLink.CONTA, 1)
        assertEquals(500.0, d.goals[1].current, 0.001)
        val c0 = d.crystals
        Game.update { g -> g.copy(wallets = g.wallets.map { if (it.id == 2L) it.copy(balance = 900.0) else it }) }
        assertEquals(Game.today(), d.goals[0].doneOn)
        assertEquals(Game.today(), d.goals[1].doneOn)
        assertTrue(d.crystals >= c0 + 100)
    }

    @Test
    fun objetivoDePesoContaDoPesoInicial() {
        start(semConquistas(base().copy(weights = listOf(com.lorenziinfo.lifeleveling.data.WeightEntry("2026-01-01", 82.0)))))
        Game.addGoal("Perder 7 kg", Stat.VITALIDADE, 7.0, "", null, com.lorenziinfo.lifeleveling.data.GoalLink.PESO_PERDER)
        assertEquals(82.0, d.goals[0].base, 0.001)
        assertEquals(75.0, Game.goalWeightTarget(d.goals[0])!!, 0.001)
        Game.update { it.copy(weights = it.weights + com.lorenziinfo.lifeleveling.data.WeightEntry(Game.today(), 78.5)) }
        assertEquals(3.5, d.goals[0].current, 0.001)
    }

    @Test
    fun objetivoDePesoSemPesagemComecaNaPrimeira() {
        start(semConquistas(base().copy(weights = emptyList())))
        Game.addGoal("Perder 10 kg", Stat.VITALIDADE, 10.0, "kg", null, com.lorenziinfo.lifeleveling.data.GoalLink.PESO_PERDER)
        assertEquals(0.0, d.goals[0].base, 0.001)
        Game.update { it.copy(weights = listOf(com.lorenziinfo.lifeleveling.data.WeightEntry(Game.today(), 90.0))) }
        assertEquals(90.0, d.goals[0].base, 0.001)
        assertEquals(0.0, d.goals[0].current, 0.001)
    }

    @Test
    fun objetivoDeQuestContaEDesmarcarDesconta() {
        start(semConquistas(base()))
        Game.addQuest("Ler 10 páginas", Stat.INTELIGENCIA, Difficulty.E, false)
        val q = d.quests.last()
        Game.addGoal("Ler 3 vezes", Stat.INTELIGENCIA, 3.0, "", null, com.lorenziinfo.lifeleveling.data.GoalLink.QUEST, q.id)
        Game.completeQuest(q.id)
        assertEquals(1.0, d.goals[0].current, 0.001)
        Game.uncheckQuest(q.id)
        assertEquals(0.0, d.goals[0].current, 0.001)
    }

    @Test
    fun objetivoManualNaoMudaSozinho() {
        start(semConquistas(base()))
        Game.addGoal("Ler 12 livros", Stat.INTELIGENCIA, 12.0, "livros", null)
        Game.setGoalProgress(d.goals[0].id, 4.0)
        Game.addQuest("x", Stat.FORCA, Difficulty.E, false)
        assertEquals(4.0, d.goals[0].current, 0.001)
    }

    @Test
    fun barraDeAtalhosFixaETroca() {
        start(base())
        assertEquals(listOf("QUESTS", "LIMPEZA", "TREINO"), Game.navBar())
        Game.togglePin("FINANCAS")
        assertEquals(listOf("QUESTS", "LIMPEZA", "FINANCAS"), Game.navBar())
        Game.togglePin("LIMPEZA")
        assertEquals(listOf("QUESTS", "FINANCAS"), Game.navBar())
        Game.togglePin("XYZ")
        assertEquals(listOf("QUESTS", "FINANCAS"), Game.navBar())
    }

    // ------------------------------------------------ crédito e parcelas que começam depois

    private fun cartoes() = listOf(
        com.lorenziinfo.lifeleveling.data.Wallet(1, "Nubank", com.lorenziinfo.lifeleveling.data.WalletKind.BANCO, 1000.0),
        com.lorenziinfo.lifeleveling.data.Wallet(2, "Cartão", com.lorenziinfo.lifeleveling.data.WalletKind.CREDITO, 0.0, limit = 2000.0)
    )

    @Test
    fun gastoNoCartaoUsaLimiteENaoMexeNoGold() {
        start(base().copy(wallets = cartoes()))
        assertEquals(1000.0, Game.gold(), 0.001)
        Game.addExpense(300.0, com.lorenziinfo.lifeleveling.data.ExpenseCategory.MERCADO, "mercado", true, 2)
        assertEquals(1000.0, Game.gold(), 0.001)
        val s = Game.creditSummary()
        assertEquals(300.0, s.used, 0.001)
        assertEquals(1700.0, s.available, 0.001)
    }

    @Test
    fun pagarFaturaTiraDaContaELiberaLimite() {
        start(base().copy(wallets = cartoes()))
        Game.addExpense(300.0, com.lorenziinfo.lifeleveling.data.ExpenseCategory.MERCADO, "", true, 2)
        Game.transfer(1, 2, 300.0)
        assertEquals(700.0, Game.gold(), 0.001)
        assertEquals(0.0, Game.creditSummary().used, 0.001)
    }

    @Test
    fun metaDeDinheiroIgnoraCartao() {
        start(semConquistas(base().copy(wallets = cartoes())))
        Game.addGoal("Juntar", Stat.DISCIPLINA, 5000.0, "", null, com.lorenziinfo.lifeleveling.data.GoalLink.SALDO)
        Game.addExpense(500.0, com.lorenziinfo.lifeleveling.data.ExpenseCategory.MERCADO, "", true, 2)
        assertEquals(1000.0, d.goals[0].current, 0.001)
    }

    @Test
    fun parceladoQueComecaMesQueVemNaoApareceAgora() {
        start(base())
        val cur = java.time.YearMonth.now()
        val next = cur.plusMonths(1)
        Game.saveBill(com.lorenziinfo.lifeleveling.data.Bill(0, "Celular", 100.0, com.lorenziinfo.lifeleveling.data.BillKind.PARCELADA, 10, next.toString(), installments = 6))
        assertTrue(Game.duesForMonth(cur).isEmpty())
        val due = Game.duesForMonth(next).first()
        assertEquals(1, due.index)
        assertEquals(6, due.total)
        assertEquals(6, Game.duesForMonth(next.plusMonths(5)).first().index)
        assertTrue(Game.duesForMonth(next.plusMonths(6)).isEmpty())
    }

    // ------------------------------------------------ treino ligado a quest

    private fun planoPeito() = com.lorenziinfo.lifeleveling.data.WorkoutPlan(
        77, "Peito", com.lorenziinfo.lifeleveling.data.TrainPlace.ACADEMIA,
        exercises = listOf(com.lorenziinfo.lifeleveling.data.Exercise("Supino"), com.lorenziinfo.lifeleveling.data.Exercise("Flexão")),
        statSplit = mapOf(Stat.FORCA to 100)
    )

    @Test
    fun registrarTreinoConcluiAQuestLigada() {
        start(base().copy(plans = listOf(planoPeito())))
        Game.addPlanQuest(planoPeito(), emptyList(), weekly = false)
        val q = d.quests.last()
        assertEquals(77L, q.planId)
        assertTrue(q.daily)
        Game.logPlan(planoPeito(), 40, listOf("Supino"), "")
        assertTrue(Game.isDone(d.quests.last()))
    }

    @Test
    fun exercicioLigadoSoConcluiQuandoFeito() {
        start(base().copy(plans = listOf(planoPeito())))
        Game.addQuest("50 flexões", Stat.FORCA, Difficulty.D, true, planId = 77, exercise = "Flexão")
        Game.logPlan(planoPeito(), 30, listOf("Supino"), "")
        assertTrue(!Game.isDone(d.quests.last()))
        Game.logPlan(planoPeito(), 30, listOf("Supino", "Flexão"), "")
        assertTrue(Game.isDone(d.quests.last()))
    }

    @Test
    fun serieDoExercicioConcluiAQuest() {
        start(base())
        Game.addQuest("Supino do dia", Stat.FORCA, Difficulty.D, true, exercise = "Supino")
        Game.logLift("supino", 60.0, 8)
        assertTrue(Game.isDone(d.quests.last()))
    }

    @Test
    fun apagarTreinoMantemAQuest() {
        start(base().copy(plans = listOf(planoPeito())))
        Game.addPlanQuest(planoPeito(), listOf(1, 3, 5), weekly = false)
        Game.deletePlan(77)
        assertEquals(null, d.quests.last().planId)
        assertEquals(listOf(1, 3, 5), d.quests.last().weekdays)
    }
}

