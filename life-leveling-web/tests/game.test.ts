// Testes das regras: os mesmos casos do app Android (GameRulesTest / GameFlowTest).
import { beforeEach, describe, expect, it } from 'vitest'
import * as G from '../src/game/game'
import * as F from '../src/game/finance'
import * as D from '../src/game/diet'
import { newGameData, normalize } from '../src/game/defaults'
import { addDays, addMonths, isoWeekday, todayIso, weekId, dayOfYear, daysBetween, monthsBetween, lengthOfMonth, dateDigitsToIso, maskDate } from '../src/game/dates'
import { ACHIEVEMENTS } from '../src/game/achievements'
import { QUEST_TEMPLATES, GOAL_TEMPLATES, ACTIVITY_TEMPLATES } from '../src/game/templates'
import * as H from '../src/game/health'
import * as AG from '../src/game/agenda'
import type { GameData, Item, Quest } from '../src/game/models'
import { decrypt, encrypt } from '../src/game/storage'

const d = () => G.S.data
const hoje = () => todayIso()

const base = (over: Partial<GameData> = {}): GameData =>
  newGameData({ quests: [], achievements: Object.fromEntries(ACHIEVEMENTS.map(a => [a.id, '2026-01-01'])), ...over })

const quest = (id: number, title: string, daily: boolean, over: Partial<Quest> = {}): Quest => ({
  id, title, stat: 'FORCA', difficulty: 'E', daily, lastDone: null, penalty: false, times: 1, doneCount: 0, countDate: null, weekdays: [], dueDate: null, recur: '', earned: 0, prevDueDate: null, petId: null, timesDone: 0, planId: null, exercise: '', time: '', ...over
})

beforeEach(() => G.setDataForTest(base()))

describe('datas', () => {
  it('contas de dias e meses', () => {
    expect(addDays('2026-12-31', 1)).toBe('2027-01-01')
    expect(addDays('2024-03-01', -1)).toBe('2024-02-29')
    expect(daysBetween('2026-12-17', '2026-12-20')).toBe(3)
    expect(monthsBetween('2026-11', '2027-02')).toBe(3)
    expect(lengthOfMonth('2027-02')).toBe(28)
    expect(dayOfYear('2026-02-01')).toBe(32)
    expect(weekId('2026-12-20')).toBe('2026-W51')
    expect(weekId('2027-01-01')).toBe('2026-W53')
    expect(weekId('2026-01-01')).toBe('2026-W01')
  })
  it('máscara de data', () => {
    expect(maskDate('25041991')).toBe('25/04/1991')
    expect(dateDigitsToIso('25041991')).toBe('1991-04-25')
    expect(dateDigitsToIso('31021991')).toBeNull()
  })
})

describe('XP e níveis', () => {
  it('sobe de nível e não dá pontos livres', () => {
    G.setDataForTest(G.gainXp(base(), 210, 'FORCA', 'teste'))
    expect(d().player.level).toBe(2)
    expect(d().player.xp).toBe(60)
    expect(d().player.freePoints).toBe(0)
  })
  it('atributo sobe a cada 100 XP e divide pelo peso', () => {
    G.setDataForTest(G.gainXpSplit(base(), 100, { FORCA: 60, VITALIDADE: 40 }, 't'))
    expect(d().player.statXp.FORCA).toBe(60)
    expect(d().player.statXp.VITALIDADE).toBe(40)
    G.setDataForTest(G.gainXp(d(), 50, 'FORCA', 't'))
    expect(d().player.stats.FORCA).toBe(2)
    expect(d().player.statXp.FORCA).toBe(10)
  })
  it('nível máximo 100 e prestígio dá bônus (arredonda como o Kotlin)', () => {
    let x = base({ player: { ...base().player, level: 99, xp: 0 } })
    x = G.gainXp(x, 100000, null, 't')
    expect(x.player.level).toBe(100)
    const p = { ...base().player, prestige: 1 }
    expect(G.gainXp(base({ player: p }), 100, null, 't').player.totalXp).toBe(110)
    expect(G.gainXp(base({ player: p }), 25, null, 't').player.totalXp).toBe(28) // 27,5 → 28 (par)
    expect(G.gainXp(base({ player: p }), 35, null, 't').player.totalXp).toBe(38) // 38,5 → 38 (par)
  })
  it('cristais: 1 a cada 5 XP', () => {
    expect(G.gainXp(base(), 100, null, 't').crystals).toBe(20)
    expect(G.crystalsFor(3)).toBe(1)
  })
  it('prestígio volta ao nível 1 e mantém atributos', () => {
    const stats = { FORCA: 40, AGILIDADE: 40, VITALIDADE: 40, INTELIGENCIA: 40, DISCIPLINA: 40 }
    G.setDataForTest(base({ player: { ...base().player, level: 100, stats } }))
    G.doPrestige()
    expect(d().player.level).toBe(1)
    expect(d().player.prestige).toBe(1)
    expect(d().player.stats).toEqual(stats)
  })
})

describe('quests e missão diária', () => {
  it('quest dá XP uma vez só', () => {
    G.setDataForTest(base({ quests: [quest(1, 'Ler', false, { difficulty: 'B' })] }))
    G.completeQuest(1); G.completeQuest(1)
    expect(d().player.totalXp).toBe(50)
  })
  it('missão diária completa: sequência, bônus e HP', () => {
    G.setDataForTest(base({ hp: 50, quests: [quest(1, 'A', true), quest(2, 'B', true)] }))
    G.completeQuest(1)
    expect(d().player.streak).toBe(0)
    G.completeQuest(2)
    expect(d().player.streak).toBe(1)
    expect(d().player.totalXp).toBe(120)
    expect(d().hp).toBeGreaterThan(70)
  })
  it('7 dias seguidos dão escudo', () => {
    G.setDataForTest(base({ player: { ...base().player, streak: 6 }, quests: [quest(1, 'A', true)] }))
    G.completeQuest(1)
    expect(d().streakShields).toBe(1)
  })
  it('quest que repete (garrafa 4x)', () => {
    G.setDataForTest(base({ quests: [quest(1, 'Garrafa', true, { stat: 'VITALIDADE', times: 4 })] }))
    for (let i = 0; i < 3; i++) G.completeQuest(1)
    expect(G.questCount(d().quests[0])).toBe(3)
    expect(G.isDone(d().quests[0])).toBe(false)
    G.completeQuest(1)
    expect(G.isDone(d().quests[0])).toBe(true)
    expect(d().player.totalXp).toBe(140)
    expect(G.questCount(quest(1, 'x', true, { times: 4, doneCount: 3, countDate: '2020-01-01' }))).toBe(0)
  })
  it('duplicar e editar', () => {
    G.setDataForTest(base({ quests: [quest(1, 'Ler', false, { lastDone: '2026-01-01' }), quest(2, 'Outra', false)] }))
    G.duplicateQuest(1)
    expect(d().quests.length).toBe(3)
    expect(d().quests[1].title).toBe('Ler')
    expect(d().quests[1].lastDone).toBeNull()
    G.editQuest({ ...d().quests[2], title: 'Nova', times: 50 })
    expect(d().quests[2].title).toBe('Nova')
    expect(d().quests[2].times).toBe(20)
  })
  it('modelos prontos válidos', () => {
    expect(QUEST_TEMPLATES.flatMap(c => c.items).length).toBeGreaterThanOrEqual(30)
    expect(GOAL_TEMPLATES.flatMap(c => c.items).every(g => g.target > 0 && g.unit)).toBe(true)
  })
})

describe('virada de dia', () => {
  const q1 = quest(1, 'A', true)
  it('dois dias sem abrir com dois escudos', () => {
    const r = G.rolloverDay(base({ player: { ...base().player, streak: 12 }, streakShields: 2, quests: [q1], lastDayChecked: '2026-12-17', lastDailyClear: '2026-12-17' }), '2026-12-20')
    expect(r.player.streak).toBe(12)
    expect(r.streakShields).toBe(0)
    expect(r.shieldDays).toEqual(expect.arrayContaining(['2026-12-18', '2026-12-19']))
  })
  it('mais dias perdidos que escudos zera a sequência', () => {
    const r = G.rolloverDay(base({ player: { ...base().player, streak: 12 }, streakShields: 2, quests: [q1], lastDayChecked: '2026-12-15', lastDailyClear: '2026-12-15' }), '2026-12-20')
    expect(r.player.streak).toBe(0)
    expect(r.streakShields).toBe(2)
    expect(r.quests.filter(q => q.penalty).length).toBe(1)
  })
  it('penalidade não acumula', () => {
    const r = G.rolloverDay(base({ player: { ...base().player, streak: 3 }, quests: [q1, quest(2, 'P', false, { penalty: true })], lastDayChecked: '2026-12-18', lastDailyClear: '2026-12-10' }), '2026-12-20')
    expect(r.quests.filter(q => q.penalty).length).toBe(1)
  })
  it('folga ontem: sem penalidade e a sequência continua', () => {
    const r = G.rolloverDay(base({ player: { ...base().player, streak: 5 }, quests: [q1], lastDayChecked: '2026-12-19', lastDailyClear: '2026-12-18', dayOffs: ['2026-12-19'] }), '2026-12-20')
    expect(r.player.streak).toBe(5)
    expect(r.lastDailyClear).toBe('2026-12-19')
    expect(r.quests.filter(q => q.penalty).length).toBe(0)
  })
  it('folga cobre um dia e o escudo cobre o outro', () => {
    const r = G.rolloverDay(base({ player: { ...base().player, streak: 5 }, streakShields: 1, quests: [q1], lastDayChecked: '2026-12-17', lastDailyClear: '2026-12-17', dayOffs: ['2026-12-18'] }), '2026-12-20')
    expect(r.player.streak).toBe(5)
    expect(r.streakShields).toBe(0)
  })
  it('ontem cumprida: tudo certo', () => {
    const r = G.rolloverDay(base({ player: { ...base().player, streak: 3 }, quests: [q1], lastDayChecked: '2026-12-19', lastDailyClear: '2026-12-19' }), '2026-12-20')
    expect(r.player.streak).toBe(3)
    expect(r.quests.length).toBe(1)
  })
})

describe('objetivos, loja e HP', () => {
  it('objetivo: marcos de 25% e conclusão', () => {
    G.addGoal('Ler 12 livros', 'INTELIGENCIA', 12, 'livros', null)
    const id = d().goals[0].id
    G.setGoalProgress(id, 2); expect(d().player.totalXp).toBe(0)
    G.setGoalProgress(id, 6); expect(d().player.totalXp).toBe(50)
    G.setGoalProgress(id, 5); G.setGoalProgress(id, 6); expect(d().player.totalXp).toBe(50)
    G.setGoalProgress(id, 12)
    expect(d().player.totalXp).toBe(350)
    expect(d().goals[0].doneOn).not.toBeNull()
    expect(d().crystals).toBe(50 + 2 * G.crystalsFor(25) + G.crystalsFor(300))
  })
  it('loja e escudos', () => {
    G.setDataForTest(base({ crystals: 20 }))
    G.buyReward(1)
    expect(d().crystals).toBe(20)
    G.setDataForTest(base({ crystals: 1000 }))
    for (let i = 0; i < 5; i++) G.buyShield()
    expect(d().streakShields).toBe(3)
    expect(d().crystals).toBe(1000 - 3 * 150)
  })
  it('HP zerado dá penalidade', () => {
    G.setDataForTest(base({ hp: 10, crystals: 80, badHabits: [{ id: 1, name: 'Doce', damage: 15 }] }))
    G.registerBadHabit(1)
    expect(d().hp).toBe(50)
    expect(d().crystals).toBe(30)
    expect(d().quests.filter(q => q.penalty).length).toBe(1)
  })
})

describe('limpeza e treino', () => {
  it('XP pela frequência e dungeon em ordem', () => {
    G.setDataForTest(base({ cleanTasks: [{ id: 1, room: 'C', title: 'Louça', everyDays: 1, lastDone: null, weekdays: [] }, { id: 2, room: 'B', title: 'Ban', everyDays: 7, lastDone: null, weekdays: [] }] }))
    G.completeClean(1); G.completeClean(2); G.completeClean(2)
    expect(d().player.totalXp).toBe(60)
    G.setDataForTest(base({ dungeon: [{ id: 1, title: 'Lixo', tip: '', blocks: 1, done: false }, { id: 2, title: 'Louça', tip: '', blocks: 2, done: false }] }))
    G.completeDungeonStep(2)
    expect(d().player.totalXp).toBe(0)
    G.completeDungeonStep(1); G.completeDungeonStep(2)
    expect(d().dungeonClears).toBe(1)
    // 150 cheio + 300: 250 cheio até 400 no dia e 50 pela metade (cansaço)
    expect(d().player.totalXp).toBe(50 + 100 + 250 + 25)
  })
  it('modo 15 minutos cabe no tempo', () => {
    const picked = G.quickClean(15, newGameData().cleanTasks)
    expect(picked.reduce((a, t) => a + G.estimateMinutes(t), 0)).toBeLessThanOrEqual(15)
    expect(picked.length).toBeGreaterThan(0)
  })
  it('recorde de carga dá bônus', () => {
    G.logLift('Supino', 60, 8); G.logLift('Supino', 70, 8); G.logLift('Supino', 50, 8)
    expect(d().player.totalXp).toBe(70)
    G.logLift('Supino', -5, 8); G.logLift('Supino', 60, 0)
    expect(d().lifts.length).toBe(3)
  })
  it('penalidade pendente corta o XP pela metade; a própria penalidade vale cheio', () => {
    G.setDataForTest(base({ quests: [quest(1, 'Flexões', false, { difficulty: 'B' }), quest(2, 'PENALIDADE: 50 polichinelos', false, { penalty: true, difficulty: 'C' }), quest(3, 'Ler', false, { difficulty: 'B' })] }))
    expect(G.penaltyActive()).toBe(true)
    G.completeQuest(1)
    expect(d().player.totalXp).toBe(25)
    G.completeQuest(2)
    expect(d().player.totalXp).toBe(60)
    expect(G.penaltyActive()).toBe(false)
    G.completeQuest(3)
    expect(d().player.totalXp).toBe(110)
  })
  it('hábito bom: conta, dá XP e HP até o limite do dia e nunca some', () => {
    G.setDataForTest(base({ hp: 90, goodHabits: [{ id: 7, name: 'Água', stat: 'VITALIDADE', difficulty: 'E', maxPerDay: 2, count: 0, countDate: '', total: 0 }] }))
    G.doGoodHabit(7); G.doGoodHabit(7)
    expect(d().player.totalXp).toBe(20)
    expect(d().hp).toBeGreaterThan(90)
    G.doGoodHabit(7)
    expect(d().player.totalXp).toBe(20)
    const h = d().goodHabits[0]
    expect(G.habitCount(h)).toBe(3)
    expect(h.total).toBe(3)
    expect(d().goodHabits.length).toBe(1)
    G.setDataForTest({ ...d(), goodHabits: [{ ...h, countDate: '2020-01-01' }] })
    expect(G.habitCount(d().goodHabits[0])).toBe(0)
    G.doGoodHabit(7)
    expect(d().player.totalXp).toBe(30)
  })
  it('série sem peso: recorde por repetições', () => {
    G.logLift('Flexão', 0, 15)
    expect(d().player.totalXp).toBe(10)
    G.logLift('Flexão', 0, 20)
    expect(d().player.totalXp).toBe(60)
    G.logLift('Flexão', 0, 12)
    expect(d().player.totalXp).toBe(70)
    expect(G.bestLift('Flexão')!.reps).toBe(20)
    expect(G.liftLabel(G.bestLift('Flexão')!)).toBe('peso do corpo x 20')
    G.logLift('Flexão', 10, 5) // primeira com peso: não compara com as sem peso
    expect(d().player.totalXp).toBe(80)
    expect(G.bestLift('Flexão')!.weightKg).toBe(10)
  })
})

describe('finanças', () => {
  const wallets = () => base({
    wallets: [
      { id: 1, name: 'Nubank', kind: 'BANCO', balance: 1000, parentId: null, limit: 0 },
      { id: 2, name: 'Reserva', kind: 'CAIXINHA', balance: 0, parentId: 1, limit: 0 },
      { id: 3, name: 'Caixa', kind: 'BANCO', balance: 500, parentId: null, limit: 0 }
    ]
  })
  const bal = (id: number) => d().wallets.find(w => w.id === id)!.balance
  it('gasto, transferência, caixinha', () => {
    G.setDataForTest(wallets())
    F.addExpense(45.9, 'DELIVERY', 'iFood', false, 1)
    expect(bal(1)).toBeCloseTo(954.1)
    F.transfer(1, 3, 200)
    expect(F.gold()).toBeCloseTo(1454.1)
    F.transfer(1, 2, 100)
    expect(d().player.totalXp).toBe(5 + 15)
  })
  it('apagar e editar devolvem o saldo', () => {
    G.setDataForTest(wallets())
    F.addExpense(100, 'MERCADO', 'Mercado', true, 1)
    F.editTransaction({ ...d().transactions[0], amount: 30 })
    expect(bal(1)).toBeCloseTo(970)
    F.editTransaction({ ...d().transactions[0], walletId: 3 })
    expect(bal(1)).toBeCloseTo(1000)
    expect(bal(3)).toBeCloseTo(470)
    F.deleteTransaction(d().transactions[0].id)
    expect(bal(3)).toBeCloseTo(500)
  })
  it('contas: parcelada, fixa e única', () => {
    const p = { id: 1, name: 'TV', amount: 100, kind: 'PARCELADA' as const, dueDay: 31, startMonth: '2026-11', installments: 3, paidMonths: [], category: 'COMPRAS' as const, walletId: null, active: true }
    expect(F.dueFor(p, '2026-10')).toBeNull()
    expect(F.dueFor({ ...p, kind: 'FIXA' }, '2027-02')?.dueDate).toBe('2027-02-28')
    expect(F.dueFor(p, '2027-01')?.index).toBe(3)
    expect(F.dueFor(p, '2027-02')).toBeNull()
    expect(F.dueFor({ ...p, kind: 'FIXA' }, '2030-05')?.total).toBe(0)
  })
  it('pagar conta uma vez por mês e apagar reabre', () => {
    const mes = todayIso().substring(0, 7)
    const conta = { id: 10, name: 'Internet', amount: 150, kind: 'FIXA' as const, dueDay: 10, startMonth: mes, installments: 1, paidMonths: [], category: 'CONTAS' as const, walletId: null, active: true }
    G.setDataForTest({ ...wallets(), bills: [conta] })
    const due = F.dueFor(conta, mes)!
    F.payBill(due, 150, 1); F.payBill({ ...due, bill: d().bills[0] }, 150, 1)
    expect(bal(1)).toBeCloseTo(850)
    F.deleteTransaction(d().transactions[0].id)
    expect(d().bills[0].paidMonths).not.toContain(mes)
  })
  it('XP de registro limitado a 5 por dia e ids únicos', () => {
    G.setDataForTest(wallets())
    for (let i = 0; i < 7; i++) F.addExpense(1, 'OUTROS', 'x', true, 1)
    expect(d().player.totalXp).toBe(25)
    expect(new Set(d().transactions.map(t => t.id)).size).toBe(7)
  })
  it('alerta de orçamento', () => {
    expect(F.budgetAlert(70, 85, 100)).toBe('80')
    expect(F.budgetAlert(90, 120, 100)).toBe('estourou')
    expect(F.budgetAlert(10, 20, 0)).toBeNull()
  })
  it('olho esconde os valores só na tela', () => {
    G.setDataForTest(wallets())
    expect(F.showMoney(F.gold())).toBe('R$ 1.500,00')
    F.setHideMoney(true)
    expect(F.showMoney(F.gold())).toBe('R$ •••••')
    expect(F.maskMoney('Gasto registrado: R$ 1.032,90 (+5 XP)')).toBe('Gasto registrado: R$ ••••• (+5 XP)')
    F.addExpense(45.9, 'DELIVERY', 'iFood', false, 1)
    expect(d().log[0].text).toContain('45,90')
    F.setHideMoney(false)
    expect(F.maskMoney('Gasto: R$ 45,90')).toBe('Gasto: R$ 45,90')
  })
  it('dinheiro no formato brasileiro', () => {
    expect(F.money(1032.9)).toBe('R$ 1.032,90')
    expect(F.parseMoney('1.234,56')).toBeCloseTo(1234.56)
    expect(F.parseMoney('12.50')).toBeCloseTo(12.5)
    expect(F.parseMoney('abc')).toBeNull()
  })
})

describe('dieta', () => {
  const perfil = (goal: 'EMAGRECER' | 'MANTER' = 'EMAGRECER') => base({
    dietProfile: { sex: 'MASCULINO', birthDate: addDays(String(+hoje().substring(0, 4) - 35) + hoje().substring(4), -1), heightCm: 169, activity: 'SEDENTARIO', goal, addExerciseKcal: false, stepGoal: 8000, conditions: [], style: 'EQUILIBRADA' },
    weights: [{ date: '2026-01-01', kg: 90 }]
  })
  it('TMB de Mifflin e piso', () => {
    G.setDataForTest(perfil())
    expect(D.bmr()).toBe(1786)
    expect(D.tdee()).toBe(Math.trunc(1786 * 1.2))
    expect(D.calorieTarget()!).toBeGreaterThanOrEqual(1786)
  })
  it('fechar o dia dentro e acima da meta', () => {
    G.setDataForTest(perfil('MANTER'))
    const alvo = D.calorieTarget()!
    G.setDataForTest({ ...d(), meals: [{ id: 1, date: hoje(), type: 'ALMOCO', description: '', healthy: true, kcal: alvo, protein: 0, carbs: 0 }] })
    D.closeCalorieDay()
    expect(d().player.totalXp).toBe(30)
  })
  it('água dá XP uma vez por dia; pesagem corrige sem XP', () => {
    G.setDataForTest(base({ waterGoalMl: 500 }))
    D.addWater(1); D.addWater(1); D.addWater(1)
    expect(d().player.totalXp).toBe(15)
    D.logWeight(5); D.logWeight(90); D.logWeight(89.5)
    expect(d().weights.length).toBe(1)
    expect(d().player.totalXp).toBe(25)
  })
  it('meta de proteína', () => {
    expect(D.proteinTarget(base({ weights: [{ date: '2026-01-01', kg: 122 }], dietProfile: { ...base().dietProfile, heightCm: 169 } }))).toBe(114)
    expect(D.proteinTarget(base({ weightGoal: 90, weights: [{ date: '2026-01-01', kg: 122 }] }))).toBe(144)
  })
  it('progresso do peso, ritmo e previsão', () => {
    const p = G.weightProgress([{ date: '2026-10-01', kg: 120 }, { date: '2026-12-20', kg: 110 }], 100, '2026-12-20')!
    expect(p.goalFraction).toBeCloseTo(0.5)
    const ws = [0, 1, 2, 3, 4].map(w => ({ date: addDays('2026-12-20', -7 * (4 - w)), kg: 112 - 0.5 * w }))
    const r = G.weightProgress(ws, 100, '2026-12-20')!
    expect(r.weeklyRate!).toBeCloseTo(-0.5, 2)
    expect(Math.abs(daysBetween(r.eta!, addDays('2026-12-20', 140))!)).toBeLessThanOrEqual(2)
  })
  it('inventário: validade, consumir e jogar fora', () => {
    G.setDataForTest(base({ items: [
      { id: 1, name: 'Pão', category: 'ALIMENTOS', quantity: 2, value: 0, location: '', notes: '', addedAt: '', expiry: addDays(hoje(), 1), kcal: 0, protein: 0 },
      { id: 2, name: 'Arroz', category: 'ALIMENTOS', quantity: 1, value: 0, location: '', notes: '', addedAt: '', expiry: addDays(hoje(), 30), kcal: 0, protein: 0 },
      { id: 3, name: 'Leite', category: 'ALIMENTOS', quantity: 1, value: 0, location: '', notes: '', addedAt: '', expiry: '2020-01-01', kcal: 0, protein: 0 }
    ] }))
    expect(D.expiringItems(3).map(i => i.id)).toEqual([3, 1])
    D.consumeItem(1); expect(d().items[0].quantity).toBe(1)
    D.discardItem(3); expect(d().items.some(i => i.id === 3)).toBe(false)
  })
})

describe('enfraquecimento, água, IMC e músculos', () => {
  const stats = (v: number) => ({ FORCA: v, AGILIDADE: v, VITALIDADE: v, INTELIGENCIA: v, DISCIPLINA: v })
  const all = (date: string) => ({ FORCA: date, AGILIDADE: date, VITALIDADE: date, INTELIGENCIA: date, DISCIPLINA: date })
  it('atributo parado enfraquece depois da tolerância', () => {
    const e = base({ player: { ...base().player, stats: stats(3), statXp: stats(10) }, lastDayChecked: '2026-12-19', statLastXp: { ...all('2026-12-20'), FORCA: '2026-12-01' } })
    const r = G.rolloverDay(e, '2026-12-20')
    expect(r.player.stats.FORCA).toBe(2)
    expect(r.player.statXp.FORCA).toBe(65)
    expect(r.player.stats.INTELIGENCIA).toBe(3)
    expect(G.rolloverDay(r, '2026-12-21').player.statXp.FORCA).toBe(60)
  })
  it('nunca abaixo de 1; desligado não enfraquece; dados antigos começam hoje', () => {
    const r = G.rolloverDay(base({ player: { ...base().player, stats: stats(1), statXp: stats(0) }, lastDayChecked: '2026-12-19', statLastXp: all('2025-01-01') }), '2026-12-20')
    expect(r.player.stats.FORCA).toBe(1)
    const off = base({ settings: { ...base().settings, statDecay: false }, player: { ...base().player, stats: stats(5) }, lastDayChecked: '2026-12-19', statLastXp: all('2026-01-01') })
    expect(G.rolloverDay(off, '2026-12-20').player.stats.FORCA).toBe(5)
    const old = G.rolloverDay(base({ player: { ...base().player, stats: stats(4) }, lastDayChecked: '2026-12-19' }), '2026-12-20')
    expect(old.player.stats.FORCA).toBe(4)
    expect(old.statLastXp.FORCA).toBe('2026-12-20')
    G.logLift('Supino', 60, 8)
    expect(d().statLastXp.FORCA).toBe(G.today())
  })
  it('água em ml', () => {
    G.setDataForTest(base({ waterGoalMl: 1000 }))
    D.addWaterMl(250); D.addWaterMl(500)
    expect(d().player.totalXp).toBe(0)
    D.addWaterMl(250); D.addWaterMl(300)
    expect(d().player.totalXp).toBe(15)
    expect(D.waterToday()).toBe(1300)
    D.addWaterMl(-5000)
    expect(D.waterToday()).toBe(0)
    expect(D.fmtMl(1500)).toBe('1,5 L')
    expect(D.fmtMl(2000)).toBe('2 L')
    expect(D.fmtMl(750)).toBe('750 ml')
  })
  it('migra copos para ml', () => {
    const m = G.migrate({ ...base(), fixVersion: 1, waterDate: G.today(), waterCups: 3, waterGoal: 8 })
    expect(m.waterMl).toBe(750)
    expect(m.waterGoalMl).toBe(2000)
  })
  it('IMC e faixas', () => {
    G.setDataForTest(base({ dietProfile: { ...base().dietProfile, heightCm: 169 }, weights: [{ date: '2026-01-01', kg: 95 }] }))
    expect(D.bmi()!).toBeCloseTo(33.26, 2)
    expect(D.bmiClass(D.bmi()!)).toBe('OBESIDADE_1')
    expect(D.bmiClass(18)).toBe('ABAIXO'); expect(D.bmiClass(22)).toBe('ADEQUADO'); expect(D.bmiClass(27)).toBe('SOBREPESO'); expect(D.bmiClass(41)).toBe('OBESIDADE_3')
    const [a, b] = D.healthyWeightRange(169)!
    expect(a).toBeCloseTo(52.8, 1); expect(b).toBeCloseTo(71.1, 1)
  })
  it('treino guarda músculos; mapa e sugestão de atributos', () => {
    const plano = { id: 1, name: 'Peito e tríceps', place: 'ACADEMIA' as const, notes: '', statSplit: { FORCA: 100 },
      exercises: [{ name: 'Supino', sets: 3, reps: '10', weightKg: 0, muscles: ['PEITO', 'TRICEPS'] as const }, { name: 'Tríceps corda', sets: 3, reps: '12', weightKg: 0, muscles: ['TRICEPS'] as const }].map(e => ({ ...e, muscles: [...e.muscles] })) }
    G.setDataForTest(base({ plans: [plano] }))
    G.logPlan(plano, 50, ['Supino'], '')
    expect(d().workouts[0].muscles).toEqual(['PEITO', 'TRICEPS'])
    G.logLift('Supino', 60, 8)
    expect(G.muscleActivity(7).PEITO).toBe(2)
    expect(G.lastTrained('TRICEPS')).toBe(G.today())
    expect(G.splitForMuscles(['PEITO', 'TRICEPS'])).toEqual({ FORCA: 100 })
    const legs = G.splitForMuscles(['QUADRICEPS', 'GLUTEOS'])
    expect(legs.FORCA).toBe(60); expect(legs.AGILIDADE).toBe(40)
  })
  it('modelos de limpeza e mapa do corpo', async () => {
    const { CLEAN_TEMPLATES } = await import('../src/game/templates')
    expect(CLEAN_TEMPLATES.flatMap(c => c.items).length).toBeGreaterThanOrEqual(30)
    const { MUSCLE_SHAPES } = await import('../src/ui/bodyMapData')
    const { MUSCLES } = await import('../src/game/models')
    for (const m of MUSCLES) expect(MUSCLE_SHAPES.some(s => s.muscle === m)).toBe(true)
  })
})

describe('arquivo histórico, backup e dados do Android', () => {
  const tx = (id: number, date: string) => ({ id, date, amount: 10, income: false, walletId: null, category: null, description: '', essential: true, billId: null, billMonth: null, transferTo: null })
  it('registros antigos vão pro arquivo e voltam no backup', () => {
    const e = base({ transactions: [tx(1, '2026-12-01'), tx(2, '2025-12-21'), tx(3, '2025-12-19')] })
    const [fica, vai] = G.splitForArchive(e, '2026-12-20')
    expect(fica.transactions.map(t => t.id)).toEqual([1, 2])
    expect(vai.transactions.map(t => t.id)).toEqual([3])
    expect(G.withArchive(fica, vai).transactions.map(t => t.id)).toEqual([1, 2, 3])
  })
  it('lê um backup do Android (campos faltando e enums)', () => {
    const android = {
      version: 1,
      player: { name: 'Douglas', level: 3, xp: 20, totalXp: 270, stats: { FORCA: 2 }, statXp: { FORCA: 10 }, streak: 2, bestStreak: 5 },
      quests: [{ id: 1, title: 'Ler', stat: 'INTELIGENCIA', difficulty: 'D', daily: true, lastDone: null }],
      settings: { theme: 'MONARCA', budgets: { DELIVERY: 200 } },
      transactions: [tx(5, '2026-12-01')],
      financeVersion: 1, fixVersion: 1, campoNovoDesconhecido: 123
    }
    const g = normalize(android)
    expect(g.player.name).toBe('Douglas')
    expect(g.player.stats.FORCA).toBe(2)
    expect(g.player.stats.AGILIDADE).toBe(1)
    expect(g.quests[0].times).toBe(1)
    expect(g.settings.budgets.DELIVERY).toBe(200)
    expect(g.settings.sfxVolume).toBe(0.8)
    expect(g.cleanTasks.length).toBeGreaterThan(0)
    expect(JSON.parse(JSON.stringify(g)).campoNovoDesconhecido).toBeUndefined()
  })
  it('migra dados da versão 1.0 (gastos e dívidas antigos)', () => {
    const old = normalize({ player: { name: 'X' }, expenses: [{ id: 1, date: '2026-01-01', amount: 30, category: 'MERCADO', essential: true }], incomes: [{ id: 2, date: '2026-01-02', amount: 100 }], debts: [{ id: 3, name: 'Cartão', total: 500, paid: 100 }] })
    const m = G.migrate(old)
    expect(m.transactions.length).toBe(2)
    expect(m.bills[0].amount).toBe(400)
    expect(m.financeVersion).toBe(1)
  })
  it('backup com senha (mesmo formato do Android)', async () => {
    const enc = await encrypt('{"oi":1}', 'senha123')
    expect(JSON.parse(enc).lifeLevelingBackup).toBe(2)
    expect(await decrypt(enc, 'senha123')).toBe('{"oi":1}')
    expect(await decrypt(enc, 'errada')).toBeNull()
  })
  it('desfazer volta o estado', () => {
    G.setDataForTest(base({ wallets: [{ id: 1, name: 'N', kind: 'BANCO', balance: 100, parentId: null, limit: 0 }] }))
    F.addExpense(50, 'MERCADO', 'x', true, 1)
    G.undo()
    expect(d().wallets[0].balance).toBe(100)
  })
  it('ids nunca repetem', () => {
    const ids = Array.from({ length: 5000 }, () => G.nextId())
    expect(new Set(ids).size).toBe(5000)
  })
  it('semana de dados não quebra o relatório', () => {
    const r = G.weekReport(base())
    expect(r.xp).toBe(0)
  })
})

describe('saúde e lesões', () => {
  const perfil = (...conditions: GameData['dietProfile']['conditions']) => base({
    dietProfile: { sex: 'MASCULINO', birthDate: '1990-01-01', heightCm: 169, activity: 'SEDENTARIO', goal: 'EMAGRECER', addExerciseKcal: false, stepGoal: 8000, conditions, style: 'EQUILIBRADA' },
    weights: [{ date: '2026-01-01', kg: 90 }]
  })
  it('gestante: jejum bloqueado e sem déficit', () => {
    G.setDataForTest(perfil('GESTANTE'))
    expect(H.fastingBlockReason()).not.toBeNull()
    D.startFast(16)
    expect(d().activeFast).toBeNull()
    expect(D.calorieTarget()).toBe(Math.max(D.tdee()!, D.calorieFloor()))
  })
  it('diabetes: pede liberação médica e conta carboidratos', () => {
    G.setDataForTest(perfil('DIABETES_2'))
    expect(H.fastingBlockReason()).toBeNull()
    expect(H.fastingNeedsDoctor()).toBe(true)
    expect(H.tracksCarbs()).toBe(true)
    expect(H.healthTips().some(t => t[0] === 'Diabetes')).toBe(true)
    D.addMeal('ALMOCO', 'Arroz e feijão', true, 600, 30, 70)
    expect(H.carbsToday()).toBe(70)
  })
  it('doença renal desliga a meta de proteína', () => {
    G.setDataForTest(perfil('DOENCA_RENAL'))
    expect(D.proteinTarget()).toBeNull()
    G.setDataForTest(perfil())
    expect(D.proteinTarget()).not.toBeNull()
  })
  it('lesão no joelho avisa no agachamento e não no supino', () => {
    G.setDataForTest(base())
    H.addInjury('JOELHO', null, 'Direito', '')
    const agacho = { name: 'Agachamento', sets: 4, reps: '10', weightKg: 0, muscles: ['QUADRICEPS', 'GLUTEOS'] as const }
    const supino = { name: 'Supino', sets: 4, reps: '10', weightKg: 0, muscles: ['PEITO', 'TRICEPS'] as const }
    expect(H.injuriesFor({ ...agacho, muscles: [...agacho.muscles] })).toHaveLength(1)
    expect(H.injuriesFor({ ...supino, muscles: [...supino.muscles] })).toHaveLength(0)
    H.healInjury(d().injuries[0].id)
    expect(H.activeInjuries()).toHaveLength(0)
  })
  it('músculo específico exige escolher o músculo', () => {
    G.setDataForTest(base())
    H.addInjury('MUSCULO', null, '', '')
    expect(d().injuries).toHaveLength(0)
    H.addInjury('MUSCULO', 'LOMBAR', '', '')
    expect([...H.injuredMuscles()]).toEqual(['LOMBAR'])
  })
  it('atividades prontas somam 100% e muay thai não é fixo', () => {
    const todas = ACTIVITY_TEMPLATES.flatMap(c => c.items)
    expect(todas.length).toBeGreaterThanOrEqual(20)
    for (const a of todas) expect(Object.values(a.split).reduce((x, y) => x + (y ?? 0), 0)).toBe(100)
    expect(newGameData().plans.some(p => /muay/i.test(p.name))).toBe(false)
  })
  it('backup antigo ganha os campos novos', () => {
    const n = normalize({ dietProfile: { sex: 'FEMININO', conditions: ['DIABETES_1', 'XYZ'] }, injuries: [{ id: 1, area: 'JOELHO', since: '2026-01-01' }, { id: 2, area: 'NADA' }] })
    expect(n.dietProfile.conditions).toEqual(['DIABETES_1'])
    expect(n.dietProfile.style).toBe('EQUILIBRADA')
    expect(n.injuries.map(i => i.id)).toEqual([1])
  })
})

describe('acessibilidade e transferência', () => {
  it('tamanho do texto fica entre limites e backup antigo ganha o padrão', () => {
    G.setDataForTest(base())
    G.setA11y({ ...d().settings.a11y, fontScale: 5, bold: true })
    expect(d().settings.a11y.fontScale).toBe(2)
    expect(d().settings.a11y.bold).toBe(true)
    const n = normalize({ settings: { theme: 'SISTEMA' } })
    expect(n.settings.a11y.fontScale).toBe(1)
    expect(n.settings.a11y.highContrast).toBe(false)
  })
  it('QR code: volta igual, fora de ordem; código errado ou parte faltando falha', async () => {
    const T = await import('../src/game/transfer')
    const json = JSON.stringify({ log: Array.from({ length: 400 }, (_, i) => ({ date: '2026-12-21', text: `linha ${i}` })) })
    const s = await T.encodeTransfer(json, 'ABC234')
    expect(s.frames.length).toBeGreaterThan(1)
    expect(s.frames.every(f => f.startsWith('LLT1:') && f.length < 420)).toBe(true)
    const frames = s.frames.map(T.parseFrame).filter(f => f !== null).reverse()
    expect(await T.decodeTransfer(frames, T.cleanCode('abc 234'))).toBe(json)
    expect(await T.decodeTransfer(frames, 'ZZZ999')).toBeNull()
    expect(await T.decodeTransfer(frames.slice(1), 'ABC234')).toBeNull()
    expect(T.parseFrame('qualquer coisa')).toBeNull()
  })
})

describe('cansaço do dia', () => {
  it('XP cheio até 400, metade até 700, um quarto depois', () => {
    expect(G.fatigueXp(100, 0, 'x')).toBe(100)
    expect(G.fatigueXp(100, 350, 'x')).toBe(50 + 25)
    expect(G.fatigueXp(100, 500, 'x')).toBe(50)
    expect(G.fatigueXp(100, 700, 'x')).toBe(25)
    expect(G.fatigueXp(100, 900, 'MISSÃO DIÁRIA CONCLUÍDA')).toBe(100)
    expect(G.fatigueXp(50, 900, 'CONQUISTA: x')).toBe(50)
    expect(G.fatigueXp(2, 5000, 'x')).toBe(1)
  })
  it('marcar a limpeza toda de uma vez não sobe 5 níveis', () => {
    G.setDataForTest(newGameData())
    for (const t of d().cleanTasks) G.completeClean(t.id)
    for (const s of d().dungeon) G.completeDungeonStep(s.id)
    expect(d().player.level).toBeLessThanOrEqual(4)
  })
})

describe('dias da semana, datas e duplicar', () => {
  it('diária só em alguns dias não conta nos outros', () => {
    G.setDataForTest(base())
    const hoje = isoWeekday(G.today())!
    const outro = hoje === 7 ? 1 : hoje + 1
    G.addQuest('Levar o lixo', 'DISCIPLINA', 'E', true, 1, [outro])
    const lixo = d().quests[d().quests.length - 1]
    expect(G.activeOn(lixo)).toBe(false)
    expect(G.dailyToday().some(q => q.id === lixo.id)).toBe(false)
    expect(G.activeOn(lixo, addDays(G.today(), 1))).toBe(true)
    G.addQuest('Água', 'VITALIDADE', 'E', true, 1, [1, 2, 3, 4, 5, 6, 7])
    expect(d().quests[d().quests.length - 1].weekdays).toEqual([])
  })
  it('quest com data fica agendada e depois atrasada', () => {
    G.setDataForTest(base())
    G.addQuest('Pagar boleto', 'DISCIPLINA', 'D', false, 1, [], addDays(G.today(), 1))
    G.addQuest('Levar o carro', 'DISCIPLINA', 'D', false, 1, [], addDays(G.today(), -1))
    const qs = d().quests
    expect(G.isScheduled(qs[qs.length - 2])).toBe(true)
    expect(G.isLate(qs[qs.length - 1])).toBe(true)
    G.addQuest('Diária', 'DISCIPLINA', 'D', true, 1, [], addDays(G.today(), 1))
    expect(d().quests[d().quests.length - 1].dueDate).toBeNull()
  })
  it('limpeza em dias fixos (igual ao Android)', () => {
    expect(G.weekdayDueIn([2, 5], null, '2026-12-22')).toBe(0)
    expect(G.weekdayDueIn([2, 5], '2026-12-22', '2026-12-22')).toBe(3)
    expect(G.weekdayDueIn([2, 5], '2026-12-18', '2026-12-23')).toBe(-1)
    expect(isoWeekday('2026-12-21')).toBe(1)
    expect(isoWeekday('2026-12-27')).toBe(7)
  })
  it('duplicar limpeza, objetivo, treino e recompensa', () => {
    G.setDataForTest(newGameData())
    const t = d().cleanTasks[0]
    G.duplicateCleanTask(t.id)
    expect(d().cleanTasks.filter(x => x.title === t.title).length).toBe(2)
    G.addGoal('Ler 12 livros', 'INTELIGENCIA', 12, 'livros', null)
    G.duplicateGoal(d().goals[d().goals.length - 1].id)
    expect(d().goals.filter(g => g.title === 'Ler 12 livros').length).toBe(2)
    const n = d().plans.length
    G.duplicatePlan(d().plans[0].id)
    expect(d().plans.length).toBe(n + 1)
    const r = d().rewards.length
    G.duplicateReward(d().rewards[0].id)
    expect(d().rewards.length).toBe(r + 1)
  })
  it('limites de altura', async () => {
    const { parseHeight } = await import('../src/ui/components')
    expect(parseHeight('53')).toBeNull()
    expect(parseHeight('54')).toBe(54)
    expect(parseHeight('280')).toBe(280)
    expect(parseHeight('281')).toBeNull()
  })
})

describe('desmarcar, repetir e pets', () => {
  const semConquistas = (g: GameData): GameData => ({ ...g, achievements: Object.fromEntries(ACHIEVEMENTS.map(a => [a.id, '2026-01-01'])) })
  it('desmarcar devolve XP e cristais', () => {
    G.setDataForTest(semConquistas(base()))
    G.addQuest('Ler', 'INTELIGENCIA', 'C', false)
    const q = d().quests[d().quests.length - 1]
    const xp0 = d().player.totalXp, c0 = d().crystals
    G.completeQuest(q.id)
    expect(d().player.totalXp).toBeGreaterThan(xp0)
    G.uncheckQuest(q.id)
    expect(d().player.totalXp).toBe(xp0)
    expect(d().crystals).toBe(c0)
    expect(G.isDone(d().quests[d().quests.length - 1])).toBe(false)
  })
  it('desmarcar diária tira o bônus da missão', () => {
    G.setDataForTest(semConquistas(base({ quests: [] })))
    G.addQuest('Beber água', 'VITALIDADE', 'E', true)
    const q = d().quests[0]
    const s0 = d().player.streak, xp0 = d().player.totalXp
    G.completeQuest(q.id)
    expect(d().lastDailyClear).toBe(G.today())
    G.uncheckQuest(q.id)
    expect(d().lastDailyClear).toBe('')
    expect(d().player.streak).toBe(s0)
    expect(d().player.totalXp).toBe(xp0)
  })
  it('mensal vai para o próximo mês (e volta ao desmarcar)', () => {
    G.setDataForTest(base())
    const t = G.today()
    G.addQuest('Pagar aluguel', 'DISCIPLINA', 'C', false, 1, [], t, 'MENSAL')
    const q = d().quests[d().quests.length - 1]
    G.completeQuest(q.id)
    const after = d().quests[d().quests.length - 1]
    expect(after.dueDate).toBe(G.nextRecur(t, 'MENSAL'))
    expect(G.isScheduled(after)).toBe(true)
    G.uncheckQuest(q.id)
    expect(d().quests[d().quests.length - 1].dueDate).toBe(t)
    expect(G.nextRecur('2027-01-31', 'MENSAL')).toBe('2027-02-28')
    expect(G.nextRecur('2028-02-29', 'ANUAL')).toBe('2029-02-28')
    expect(G.nextRecur('2026-12-28', 'SEMANAL')).toBe('2027-01-04')
  })
  it('cuidar do pet aumenta o vínculo', async () => {
    const P = await import('../src/game/pets')
    G.setDataForTest(base())
    const id = P.savePet({ ...P.emptyPet(), name: 'Mingau' })
    expect(P.petCareFor('GATO').some(c => c.title.includes('areia'))).toBe(true)
    expect(P.petCareFor('CACHORRO').some(c => c.title.includes('areia'))).toBe(false)
    G.addQuest('Dar comida (Mingau)', 'DISCIPLINA', 'E', true, 1, [], null, '', id)
    G.completeQuest(d().quests[d().quests.length - 1].id)
    expect(d().pets[0].bond).toBe(1)
    G.uncheckQuest(d().quests[d().quests.length - 1].id)
    expect(d().pets[0].bond).toBe(0)
    const n = normalize({ pets: [{ id: 5, name: 'Rex', species: 'CACHORRO', vaccines: [{ id: 1, name: 'V10', date: '2026-01-01', nextDate: '2027-01-01' }] }, { id: 6, name: '' }] })
    expect(n.pets.map(p => p.name)).toEqual(['Rex'])
    expect(n.pets[0].vaccines[0].nextDate).toBe('2027-01-01')
  })
})

describe('objetivos ligados a outras telas', () => {
  it('dinheiro: segue o saldo das contas e conclui sozinho', () => {
    G.setDataForTest(base({ wallets: [{ id: 1, name: 'Nubank', kind: 'BANCO', balance: 100, parentId: null, limit: 0 }, { id: 2, name: 'Reserva', kind: 'CAIXINHA', balance: 400, parentId: 1, limit: 0 }] }))
    G.addGoal('Juntar R$ 1.000', 'DISCIPLINA', 1000, '', null, 'SALDO')
    expect(d().goals[0].current).toBe(500)
    expect(d().goals[0].milestones).toBe(2)
    G.addGoal('Reserva', 'DISCIPLINA', 600, '', null, 'CONTA', 1)
    expect(d().goals[1].current).toBe(500)
    const c0 = d().crystals
    F.saveWallet({ ...d().wallets[1], balance: 900 })
    expect(d().goals[0].doneOn).toBe(G.today())
    expect(d().goals[1].doneOn).toBe(G.today())
    expect(d().crystals).toBeGreaterThanOrEqual(c0 + 100)
  })
  it('peso: conta a partir do peso do dia em que criou', () => {
    G.setDataForTest(base({ weights: [{ date: '2026-01-01', kg: 82 }] }))
    G.addGoal('Perder 7 kg', 'VITALIDADE', 7, '', null, 'PESO_PERDER')
    const g = d().goals[0]
    expect(g.base).toBe(82)
    expect(G.goalWeightTarget(g)).toBe(75)
    D.logWeight(78.5)
    expect(d().goals[0].current).toBe(3.5)
    G.addGoal('Ganhar 2 kg', 'VITALIDADE', 2, '', null, 'PESO_GANHAR')
    expect(d().goals[1].current).toBe(0)
  })
  it('peso sem pesagem: começa na primeira pesagem', () => {
    G.setDataForTest(base({ weights: [] }))
    G.addGoal('Perder 10 kg', 'VITALIDADE', 10, 'kg', null, 'PESO_PERDER')
    expect(d().goals[0].base).toBe(0)
    D.logWeight(90)
    expect(d().goals[0].base).toBe(90)
    expect(d().goals[0].current).toBe(0)
  })
  it('quest: conta as vezes feitas a partir de hoje, e desmarcar desconta', () => {
    G.setDataForTest(base())
    G.addQuest('Ler 10 páginas', 'INTELIGENCIA', 'E', false)
    const q = d().quests[d().quests.length - 1]
    G.addGoal('Ler 3 vezes', 'INTELIGENCIA', 3, '', null, 'QUEST', q.id)
    G.completeQuest(q.id)
    expect(d().goals[0].current).toBe(1)
    G.uncheckQuest(q.id)
    expect(d().goals[0].current).toBe(0)
  })
  it('objetivo manual não muda sozinho', () => {
    G.setDataForTest(base())
    G.addGoal('Ler 12 livros', 'INTELIGENCIA', 12, 'livros', null)
    G.setGoalProgress(d().goals[0].id, 4)
    G.addQuest('x', 'FORCA', 'E', false)
    expect(d().goals[0].current).toBe(4)
  })
})

describe('barra de atalhos', () => {
  it('fixa, troca a última quando cheia e tira', () => {
    G.setDataForTest(base())
    expect(d().settings.navBar).toEqual(['QUESTS', 'LIMPEZA', 'TREINO'])
    G.togglePin('FINANCAS', 'Finanças')
    expect(d().settings.navBar).toEqual(['QUESTS', 'LIMPEZA', 'FINANCAS'])
    G.togglePin('LIMPEZA', 'Limpeza')
    expect(d().settings.navBar).toEqual(['QUESTS', 'FINANCAS'])
    const n = normalize({ settings: { navBar: ['DIETA', 'XYZ', 'DIETA', 'PETS', 'LOJA', 'CONFIG'] } })
    expect(n.settings.navBar).toEqual(['DIETA', 'PETS', 'LOJA'])
    expect(normalize({}).settings.navBar).toEqual(['QUESTS', 'LIMPEZA', 'TREINO'])
  })
})

describe('crédito e parcelas que começam depois', () => {
  const cards = () => [
    { id: 1, name: 'Nubank', kind: 'BANCO' as const, balance: 1000, parentId: null, limit: 0 },
    { id: 2, name: 'Cartão', kind: 'CREDITO' as const, balance: 0, parentId: null, limit: 2000 }
  ]
  it('gasto no cartão usa o limite e não mexe no Gold', () => {
    G.setDataForTest(base({ wallets: cards() }))
    expect(F.gold()).toBe(1000)
    F.addExpense(300, 'MERCADO', 'mercado', true, 2)
    expect(F.gold()).toBe(1000)
    const s = F.creditSummary()
    expect(s.used).toBe(300)
    expect(s.available).toBe(1700)
    expect(F.monthSpending(G.today().substring(0, 7)).reduce((a, t) => a + t.amount, 0)).toBe(300)
  })
  it('pagar a fatura tira da conta e libera o limite', () => {
    G.setDataForTest(base({ wallets: cards() }))
    F.addExpense(300, 'MERCADO', '', true, 2)
    F.transfer(1, 2, 300)
    expect(F.gold()).toBe(700)
    expect(F.creditSummary().used).toBe(0)
  })
  it('meta de dinheiro ignora o cartão', () => {
    G.setDataForTest(base({ wallets: cards() }))
    G.addGoal('Juntar', 'DISCIPLINA', 5000, '', null, 'SALDO')
    F.addExpense(500, 'MERCADO', '', true, 2)
    expect(d().goals[0].current).toBe(1000)
  })
  it('parcelado que começa no mês que vem não aparece neste mês', () => {
    G.setDataForTest(base())
    const cur = G.today().substring(0, 7)
    const next = addMonths(cur, 1)
    F.saveBill({ id: 0, name: 'Celular', amount: 100, kind: 'PARCELADA', dueDay: 10, startMonth: next, installments: 6, paidMonths: [], category: 'CONTAS', walletId: null, active: true })
    expect(F.duesForMonth(cur)).toHaveLength(0)
    const due = F.duesForMonth(next)[0]
    expect(due.index).toBe(1)
    expect(due.total).toBe(6)
    expect(F.duesForMonth(addMonths(next, 5))[0].index).toBe(6)
    expect(F.duesForMonth(addMonths(next, 6))).toHaveLength(0)
  })
  it('cartão antigo sem limite no backup vira limite 0', () => {
    const n = normalize({ wallets: [{ id: 3, name: 'X', kind: 'CREDITO', balance: -50, parentId: 9 }, { id: 4, name: 'Y', kind: 'ZZZ', balance: 1 }] })
    expect(n.wallets[0].limit).toBe(0)
    expect(n.wallets[0].parentId).toBe(null)
    expect(n.wallets[1].kind).toBe('BANCO')
  })
})

describe('feitas vão para baixo', () => {
  it('doneLast mantém a ordem e joga os feitos para o fim', async () => {
    const { doneLast } = await import('../src/ui/components')
    expect(doneLast([1, 2, 3, 4, 5], x => x % 2 === 1)).toEqual([2, 4, 1, 3, 5])
  })
})

describe('XP de atributo escalona', () => {
  it('custo cresce 15 por ponto', () => {
    expect(G.statXpToNext(1)).toBe(100)
    expect(G.statXpToNext(2)).toBe(115)
    expect(G.statXpToNext(10)).toBe(235)
    expect(G.statXpToNext(30)).toBe(535)
  })
  it('subir e descer usam o custo do valor atual', () => {
    const up = G.gainXp(base(), 250, 'INTELIGENCIA', 'teste')
    expect(up.player.stats.INTELIGENCIA).toBe(3)
    expect(up.player.statXp.INTELIGENCIA).toBe(35)
    const back = G.removeXp(up, 250, 'INTELIGENCIA')
    expect(back.player.stats.INTELIGENCIA).toBe(1)
    expect(back.player.statXp.INTELIGENCIA).toBe(0)
  })
})

describe('treino ligado a quest', () => {
  const plano = () => ({ id: 77, name: 'Peito', place: 'ACADEMIA' as const, exercises: [{ name: 'Supino', sets: 3, reps: '10', weightKg: 0, muscles: [] }, { name: 'Flexão', sets: 3, reps: '10', weightKg: 0, muscles: [] }], statSplit: { FORCA: 100 }, notes: '' })
  it('registrar o treino conclui a quest ligada', () => {
    G.setDataForTest(base({ plans: [plano()] }))
    G.addPlanQuest(plano(), [], false)
    expect(d().quests[d().quests.length - 1].planId).toBe(77)
    G.logPlan(plano(), 40, ['Supino'], '')
    expect(G.isDone(d().quests[d().quests.length - 1])).toBe(true)
  })
  it('exercício ligado só conclui quando feito; série também conta', () => {
    G.setDataForTest(base({ plans: [plano()] }))
    G.addQuest('50 flexões', 'FORCA', 'D', true, 1, [], null, '', null, 77, 'Flexão')
    G.logPlan(plano(), 30, ['Supino'], '')
    expect(G.isDone(d().quests[d().quests.length - 1])).toBe(false)
    G.logPlan(plano(), 30, ['Supino', 'Flexão'], '')
    expect(G.isDone(d().quests[d().quests.length - 1])).toBe(true)
    G.addQuest('Supino do dia', 'FORCA', 'D', true, 1, [], null, '', null, null, 'Supino')
    G.logLift('supino', 60, 8)
    expect(G.isDone(d().quests[d().quests.length - 1])).toBe(true)
  })
  it('apagar o treino mantém a quest sem a ligação', () => {
    G.setDataForTest(base({ plans: [plano()] }))
    G.addPlanQuest(plano(), [1, 3, 5], false)
    G.deletePlan(77)
    const q = d().quests[d().quests.length - 1]
    expect(q.planId).toBe(null)
    expect(q.weekdays).toEqual([1, 3, 5])
  })
  it('novos grupos musculares existem e entram nas lesões', async () => {
    const M = await import('../src/game/models')
    expect(M.MUSCLES.length).toBe(21)
    expect(M.AREA_INFO.QUADRIL.muscles).toContain('ADUTORES')
    expect(normalize({ quests: [{ id: 1, title: 'x', planId: 5, exercise: 'Supino' }] }).quests[0].planId).toBe(5)
  })
})

describe('faixa de atributo que subiu', () => {
  it('entra na fila e junta subidas seguidas do mesmo atributo', () => {
    G.setDataForTest(base())
    G.S.initialized = true
    G.S.statUps = []
    try {
      const a = G.gainXp(base(), 100, 'FORCA', 't')
      G.gainXp(a, 115, 'FORCA', 't')
      expect(G.S.statUps).toHaveLength(1)
      expect(G.S.statUps[0]).toMatchObject({ stat: 'FORCA', from: 1, to: 3 })
      G.shiftStatUp(G.S.statUps[0].id)
      expect(G.S.statUps).toHaveLength(0)
    } finally { G.S.initialized = false }
  })
})

describe('agenda e modo raid', () => {
  const at = (h: number, m = 0) => { const [y, mo, dd] = todayIso().split('-').map(Number); return new Date(y, mo - 1, dd, h, m) }
  const clock = (h: number, m = 0) => { AG.AgendaClock.now = () => at(h, m) }
  const blocks = [
    { id: 1, name: 'Sono', start: '23:00', end: '07:00', weekdays: [], kind: 'SONO' },
    { id: 2, name: 'Trabalho', start: '08:00', end: '12:00', weekdays: [], kind: 'TRABALHO' }
  ]
  const appt = { id: 50, date: todayIso(), time: '12:00', title: 'Dentista', minutes: 60, note: '', done: false }
  const setup = () => G.setDataForTest(base({
    fixedBlocks: blocks, appointments: [appt],
    quests: [quest(1, 'Arrumar', false, { difficulty: 'C' }), quest(2, 'Ler', false, { time: '13:00' }), quest(3, 'Treinar', false, { difficulty: 'B' })]
  }))

  it('encaixa as quests sem horário nos horários livres', () => {
    clock(7); setup()
    const a = AG.agendaFor()
    const q = (id: number) => a.find(e => e.key === `Q${id}`)!
    expect(q(1).start).toBe(7 * 60)
    expect(q(1).suggested).toBe(true)
    expect(q(2).start).toBe(13 * 60)
    expect(q(2).suggested).toBe(false)
    expect(q(3).start).toBe(13 * 60 + 15) // não cabe antes do trabalho; depois do dentista e da leitura
    expect(a.filter(e => e.kind === 'FIXO').length).toBe(3) // sono da madrugada, trabalho, sono da noite
    expect(AG.cleanTime('7:5')).toBe('07:05')
    expect(AG.cleanTime('25:00')).toBe('')
  })

  it('raid: bônus no horário, HP perdido e fora do horário sem bônus', () => {
    clock(7); setup()
    AG.startRaid()
    expect(G.S.data.raid!.items.map(i => i.time)).toEqual(['07:00', '12:00', '13:00', '13:15'])
    clock(7, 10)
    G.completeQuest(1)
    expect(G.S.data.player.totalXp).toBe(35 + 17)
    expect(G.S.data.raid!.items[0].status).toBe('FEITO')
    clock(13)
    const hp = G.S.data.hp
    AG.tickRaid()
    expect(G.S.data.raid!.items[1].status).toBe('PERDIDO')
    expect(G.S.data.hp).toBe(hp - AG.RAID_MISS_HP)
    G.completeQuest(2)
    expect(G.S.data.raid!.items[2].status).toBe('FEITO')
    clock(14)
    G.completeQuest(3)
    expect(G.S.data.raid!.items[3].status).toBe('FORA')
    expect(G.S.data.raid!.finished).toBe(true)
    expect(G.S.data.raidWins).toBe(0)
  })

  it('raid completo dá o bônus final', () => {
    clock(9, 50)
    G.setDataForTest(base({ quests: [quest(1, 'Ler', false, { time: '10:00' })] }))
    AG.startRaid()
    clock(10, 5)
    G.completeQuest(1)
    expect(G.S.data.raid!.finished).toBe(true)
    expect(G.S.data.raidWins).toBe(1)
    expect(G.S.data.player.totalXp).toBe(10 + 5 + 20)
    AG.startRaid() // só um raid por dia
    expect(G.S.data.raid!.items.length).toBe(1)
  })

  it('compromisso feito dá XP e o salvamento guarda a agenda', () => {
    clock(11, 50); setup()
    AG.startRaid()
    clock(12, 10)
    AG.completeAppointment(50)
    expect(G.S.data.appointments[0].done).toBe(true)
    const back = normalize(JSON.parse(JSON.stringify(G.S.data)))
    expect(back.fixedBlocks.length).toBe(2)
    expect(back.raid!.items.find(i => i.key === 'C50')!.status).toBe('FEITO')
    expect(back.quests.find(q => q.id === 2)!.time).toBe('13:00')
    AG.AgendaClock.now = () => new Date()
  })
})

describe('folga, lista de compras e despensa', () => {
  const item = (id: number, name: string, quantity: number, over: Partial<Item> = {}): Item =>
    ({ id, name, category: 'ALIMENTOS', quantity, value: 0, location: '', notes: '', addedAt: '', expiry: null, kcal: 0, protein: 0, ...over })

  it('folga: até 4 por mês e nunca no passado', () => {
    AG.AgendaClock.now = () => new Date(2027, 0, 2, 10, 0)
    G.setDataForTest(base())
    AG.toggleDayOff('2027-01-01')
    expect(G.S.data.dayOffs).toEqual([])
    for (const dd of ['03', '05', '07', '09', '11']) AG.toggleDayOff(`2027-01-${dd}`)
    expect(G.S.data.dayOffs).toEqual(['2027-01-03', '2027-01-05', '2027-01-07', '2027-01-09'])
    AG.toggleDayOff('2027-01-05')
    expect(G.S.data.dayOffs.length).toBe(3)
    AG.AgendaClock.now = () => new Date()
  })

  it('comprar leva o item para o inventário e soma com o existente', () => {
    G.setDataForTest(base({ items: [item(1, 'Arroz', 1)] }))
    D.saveShopping({ id: 0, name: 'arroz', category: 'ALIMENTOS', quantity: 2, notes: '', addedAt: '' })
    D.saveShopping({ id: 0, name: 'Pilha AA', category: 'CASA', quantity: 4, notes: '', addedAt: '' })
    const [a, b] = G.S.data.shopping
    D.buyShopping(a.id, '2027-06-01')
    D.buyShopping(b.id)
    expect(G.S.data.shopping.length).toBe(0)
    expect(G.S.data.items.find(i => i.id === 1)!.quantity).toBe(3)
    expect(G.S.data.items.find(i => i.id === 1)!.expiry).toBe('2027-06-01')
    expect(G.S.data.items.find(i => i.name === 'Pilha AA')!.quantity).toBe(4)
  })

  it('refeição com itens da despensa: desconta e o que acaba vai para a lista', () => {
    G.setDataForTest(base({ items: [item(1, 'Ovo', 6, { kcal: 70, protein: 6 }), item(2, 'Pão', 1, { kcal: 140, protein: 4 })] }))
    expect(D.pantry().map(i => i.name)).toEqual(['Ovo', 'Pão'])
    D.addMeal('CAFE', '', true, 210, 10, 0, [1, 2])
    expect(G.S.data.meals[0].description).toBe('Ovo, Pão')
    expect(G.S.data.items.find(i => i.id === 1)!.quantity).toBe(5)
    expect(G.S.data.items.some(i => i.id === 2)).toBe(false)
    expect(G.S.data.shopping.map(s => s.name)).toEqual(['Pão'])
    D.addToShopping(G.S.data.items[0])
    expect(G.S.data.shopping.length).toBe(2)
    D.addToShopping(G.S.data.items[0])
    expect(G.S.data.shopping.length).toBe(2)
  })
})
