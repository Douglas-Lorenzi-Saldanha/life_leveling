/** Seções que podem ir para a barra de baixo (mesmos nomes do Android). */
export const NAV_SECTIONS = ['QUESTS', 'AGENDA', 'LIMPEZA', 'TREINO', 'FINANCAS', 'DIETA', 'ESTUDOS', 'INVENTARIO', 'PETS', 'LOJA', 'CONFIG']
export const NAV_MAX = 3
import type {
  Injury, Pet, PetVaccine,
  Exercise, BadHabit, GoodHabit, Bill, CleanTask, DietProfile, DungeonStep, Exam, Fast, GameData, Goal, Item, LiftRecord, Meal,
  Player, Quest, Reward, SavedFood, Settings, StudySession, TimerState, Transaction, Wallet, Workout, WorkoutPlan
} from './models'
import { STATS, HEALTH_CONDITIONS, DIET_STYLES, BODY_AREAS, PET_SPECIES, GOAL_LINKS, WALLET_KINDS, defaultA11y } from './models'

// Conteúdo inicial: o mesmo do app Android.

export const defaultQuests = (): Quest[] => [
  q(1, 'Lavar a louça do dia', 'DISCIPLINA', 'D', true),
  q(2, '30 min de estudo', 'INTELIGENCIA', 'D', true),
  q(3, 'Treino ou 20 min de exercício', 'VITALIDADE', 'D', true)
]

function q(id: number, title: string, stat: Quest['stat'], difficulty: Quest['difficulty'], daily: boolean): Quest {
  return { id, title, stat, difficulty, daily, lastDone: null, penalty: false, times: 1, doneCount: 0, countDate: null, weekdays: [], dueDate: null, recur: '', earned: 0, prevDueDate: null, petId: null, timesDone: 0, planId: null, exercise: '', time: '' }
}

export const PENALTIES = [
  'PENALIDADE: 2 blocos de limpeza (50 min)',
  'PENALIDADE: lavar toda a louça e tirar todo o lixo da casa',
  'PENALIDADE: 100 flexões ao longo do dia',
  'PENALIDADE: 1 bloco de limpeza + 1 bloco de estudo'
]

export const ROOMS = ['Cozinha', 'Banheiro', 'Quarto', 'Sala', 'Área de serviço']

export function defaultCleanTasks(): CleanTask[] {
  let id = 100
  const t = (room: string, title: string, everyDays: number): CleanTask => ({ id: id++, room, title, everyDays, lastDone: null, weekdays: [] })
  return [
    t('Cozinha', 'Lavar a louça', 1),
    t('Cozinha', 'Limpar pia e bancada', 2),
    t('Cozinha', 'Limpar o fogão', 7),
    t('Cozinha', 'Tirar o lixo', 2),
    t('Cozinha', 'Limpar a geladeira (jogar fora o vencido)', 30),
    t('Banheiro', 'Limpar vaso, pia e box', 7),
    t('Banheiro', 'Trocar a toalha', 7),
    t('Banheiro', 'Tirar o lixo do banheiro', 3),
    t('Quarto', 'Arrumar a cama', 1),
    t('Quarto', 'Guardar roupas', 3),
    t('Quarto', 'Trocar a roupa de cama', 14),
    t('Quarto', 'Limpar embaixo da cama', 30),
    t('Sala', 'Recolher objetos fora do lugar', 2),
    t('Sala', 'Tirar o pó dos móveis', 7),
    t('Sala', 'Organizar a mesa do computador', 7),
    t('Área de serviço', 'Lavar uma máquina de roupa', 4),
    t('Área de serviço', 'Varrer e passar pano no chão da casa', 7),
    t('Área de serviço', 'Limpar as janelas', 30)
  ]
}

export const defaultDungeon = (): DungeonStep[] => [
  { id: 1, title: 'Lixo', tip: 'Passe em todos os cômodos com um saco grande recolhendo SÓ lixo. Não arrume nada ainda.', blocks: 1, done: false },
  { id: 2, title: 'Louça', tip: 'Lave toda a louça e deixe secando no escorredor.', blocks: 2, done: false },
  { id: 3, title: 'Roupas', tip: 'Junte toda a roupa espalhada num cesto e coloque uma máquina pra lavar.', blocks: 1, done: false },
  { id: 4, title: 'Banheiro', tip: 'Produto no vaso, pia e box. Espere agir, esfregue e enxágue. Troque a toalha.', blocks: 2, done: false },
  { id: 5, title: 'Cozinha', tip: 'Fogão, pia e bancada. Jogue fora o que estragou na geladeira.', blocks: 2, done: false },
  { id: 6, title: 'Superfícies', tip: 'Pano úmido em mesas, móveis e prateleiras. Sempre de cima pra baixo.', blocks: 1, done: false },
  { id: 7, title: 'Chão (Chefe da Dungeon)', tip: 'Varra ou aspire tudo e depois passe pano. O chão é sempre por último.', blocks: 1, done: false }
]

export const defaultRewards = (): Reward[] => [
  { id: 1, name: '1 episódio de série', cost: 30, glyph: 'tv' },
  { id: 2, name: '1 hora de videogame', cost: 60, glyph: 'jogo' },
  { id: 3, name: 'Doce ou sobremesa', cost: 80, glyph: 'doce' },
  { id: 4, name: 'Dia de folga da limpeza', cost: 150, glyph: 'descanso' },
  { id: 5, name: 'Pedir um lanche (delivery)', cost: 200, glyph: 'lanche' }
]

const habit = (id: number, name: string, stat: GoodHabit['stat'], maxPerDay: number): GoodHabit =>
  ({ id, name, stat, difficulty: 'E', maxPerDay, count: 0, countDate: '', total: 0 })
export const defaultGoodHabits = (): GoodHabit[] => [
  habit(101, 'Bebi um copo de água', 'VITALIDADE', 8),
  habit(102, 'Arrumei a cama', 'DISCIPLINA', 1),
  habit(103, 'Alonguei 5 minutos', 'VITALIDADE', 3),
  habit(104, 'Guardei algo no lugar', 'DISCIPLINA', 5)
]

export const defaultBadHabits = (): BadHabit[] => [
  { id: 1, name: 'Pedi delivery sem necessidade', damage: 10 },
  { id: 2, name: 'Dormi depois da 1h', damage: 10 },
  { id: 3, name: 'Procrastinei uma tarefa importante', damage: 15 },
  { id: 4, name: 'Fiquei mais de 1h rolando o feed', damage: 10 }
]

const ex = (name: string, sets: number, reps: string) => ({ name, sets, reps, weightKg: 0, muscles: [] as Exercise['muscles'] })

export const defaultPlans = (): WorkoutPlan[] => [
  {
    id: 1, name: 'Academia A: superiores', place: 'ACADEMIA', notes: '',
    exercises: [ex('Supino reto', 4, '8-12'), ex('Remada curvada', 4, '8-12'), ex('Desenvolvimento', 3, '10'), ex('Rosca direta', 3, '12'), ex('Tríceps corda', 3, '12')],
    statSplit: { FORCA: 80, VITALIDADE: 20 }
  },
  {
    id: 2, name: 'Academia B: inferiores', place: 'ACADEMIA', notes: '',
    exercises: [ex('Agachamento', 4, '8-10'), ex('Leg press', 4, '12'), ex('Cadeira extensora', 3, '12'), ex('Mesa flexora', 3, '12'), ex('Panturrilha', 4, '15')],
    statSplit: { FORCA: 70, VITALIDADE: 30 }
  },
  {
    id: 3, name: 'Casa: calistenia', place: 'CASA', notes: '',
    exercises: [ex('Flexão', 4, 'até a falha'), ex('Agachamento livre', 4, '20'), ex('Prancha', 3, '40 s'), ex('Abdominal', 3, '20'), ex('Polichinelo', 3, '40')],
    statSplit: { FORCA: 50, VITALIDADE: 30, AGILIDADE: 20 }
  },
  {
    id: 5, name: 'Caminhada / corrida', place: 'RUA', notes: '',
    exercises: [ex('Caminhada ou corrida leve', 1, '30 min')],
    statSplit: { VITALIDADE: 70, AGILIDADE: 30 }
  }
]

export const EXERCISE_SUGGESTIONS = ['Supino', 'Agachamento', 'Levantamento terra', 'Rosca direta', 'Desenvolvimento', 'Remada']

const allStats = (v: number) => Object.fromEntries(STATS.map(s => [s, v]))

export const defaultPlayer = (): Player => ({
  name: 'Caçador', level: 1, xp: 0, totalXp: 0, freePoints: 0,
  stats: allStats(1), statXp: allStats(0), streak: 0, bestStreak: 0, prestige: 0
})

export const defaultSettings = (): Settings => ({
  reminderEnabled: true, reminderHour: 19, reminderMinute: 30, monthlyNonEssentialLimit: 0,
  theme: 'SISTEMA', soundEnabled: true, avatarVersion: 0, onboarded: false, sfxVolume: 0.8,
  careerTheme: true, lastSplashDate: '', bankReading: true, budgets: {}, hideMoney: false, statDecay: true, cupMl: 250, navBar: ['QUESTS', 'LIMPEZA', 'TREINO'],
  a11y: defaultA11y()
})

export const defaultTimer = (): TimerState => ({
  focusMin: 25, breakMin: 5, phase: 'PARADO', endAt: 0, pausedRemainingMs: 0, paused: false,
  label: 'Limpeza', stat: 'DISCIPLINA', blocksToday: 0, blocksDate: '', strict: false
})

export const defaultDietProfile = (): DietProfile => ({
  sex: 'MASCULINO', birthDate: '', heightCm: 0, activity: 'SEDENTARIO', goal: 'EMAGRECER', addExerciseKcal: false, stepGoal: 8000,
  conditions: [], style: 'EQUILIBRADA'
})

export function newGameData(over: Partial<GameData> = {}): GameData {
  return {
    version: 1,
    player: defaultPlayer(),
    quests: defaultQuests(),
    cleanTasks: defaultCleanTasks(),
    dungeon: defaultDungeon(),
    dungeonClears: 0,
    workouts: [],
    lifts: [],
    timer: defaultTimer(),
    lastDayChecked: '',
    lastDailyClear: '',
    dailyBonusXp: 0,
    log: [],
    settings: defaultSettings(),
    expenses: [], incomes: [], debts: [],
    lastNoSpendDay: '',
    noSpendStreak: 0,
    wallets: [],
    transactions: [],
    bills: [],
    financeVersion: 1,
    weights: [],
    weightGoal: 0,
    waterDate: '', waterCups: 0, waterGoal: 8, waterRewardDate: '',
    meals: [],
    mealPrepWeek: '',
    dietProfile: defaultDietProfile(),
    savedFoods: [],
    fasts: [],
    activeFast: null,
    calorieDayClosed: '',
    hcDate: '', hcSteps: 0, hcActiveKcal: 0, hcSyncAt: 0, stepsRewardDate: '',
    subjects: ['Faculdade', 'Inglês', 'Programação'],
    studySessions: [],
    exams: [],
    items: [],
    plans: defaultPlans(),
    xpByDate: {},
    dailyClears: [],
    achievements: {},
    equippedTitle: '',
    fixVersion: 2,
    crystals: 0,
    rewards: defaultRewards(),
    streakShields: 0,
    shieldDays: [],
    hp: 100,
    badHabits: defaultBadHabits(),
    goodHabits: defaultGoodHabits(),
    fixedBlocks: [],
    appointments: [],
    raid: null,
    raidWins: 0,
    dayOffs: [],
    shopping: [],
    pendingTx: [],
    archivedTx: 0,
    archivedMeals: 0,
    goals: [],
    statLastXp: {},
    statDecayedThrough: {},
    waterMl: 0,
    waterGoalMl: 2000,
    injuries: [],
    pets: [],
    ...over
  }
}

// --------------------------------------------------------------------------
// Normalização: preenche o que faltar com os valores padrão (como o Android faz
// ao ler dados de uma versão mais antiga) e ignora campos desconhecidos.

type Obj = Record<string, unknown>
const isObj = (v: unknown): v is Obj => typeof v === 'object' && v !== null && !Array.isArray(v)

function fill<T>(defaults: T, raw: unknown): T {
  if (!isObj(raw)) return defaults
  const out: Obj = { ...(defaults as Obj) }
  for (const k of Object.keys(defaults as Obj)) {
    const v = raw[k]
    if (v === undefined) continue
    const d = (defaults as Obj)[k]
    // tipo errado → mantém o padrão (equivale ao coerceInputValues do Android)
    if (d !== null && v !== null && typeof d !== typeof v) continue
    if (d !== null && v === null) continue
    out[k] = v
  }
  return out as T
}

const list = <T extends object>(raw: unknown, make: (r: unknown) => T): T[] =>
  Array.isArray(raw) ? raw.filter(isObj).map(make) : []

/** Lista de dias da semana válida (1 a 7, sem repetir, em ordem). */
const days = (v: unknown): number[] => Array.isArray(v) ? [...new Set(v.filter(x => Number.isInteger(x) && x >= 1 && x <= 7))].sort() : []

const questD: Quest = { ...q(0, '', 'DISCIPLINA', 'E', false) }
const goalD: Goal = { id: 0, title: '', stat: 'DISCIPLINA', target: 1, unit: '', current: 0, deadline: null, milestones: 0, doneOn: null, link: '', linkId: null, base: 0, since: '' }
const cleanD: CleanTask = { id: 0, room: '', title: '', everyDays: 1, lastDone: null, weekdays: [] }
const workoutD: Workout = { id: 0, date: '', type: 'OUTRO', minutes: 0, notes: '', planName: '', place: null, statSplit: {}, exercisesDone: [], muscles: [] }
const liftD: LiftRecord = { id: 0, date: '', exercise: '', weightKg: 0, reps: 0 }
const walletD: Wallet = { id: 0, name: '', kind: 'BANCO', balance: 0, parentId: null, limit: 0 }
export const txD: Transaction = {
  id: 0, date: '', amount: 0, income: false, walletId: null, category: null, description: '', essential: true,
  billId: null, billMonth: null, transferTo: null
}
const billD: Bill = {
  id: 0, name: '', amount: 0, kind: 'FIXA', dueDay: 10, startMonth: '', installments: 1, paidMonths: [],
  category: 'CONTAS', walletId: null, active: true
}
export const mealD: Meal = { id: 0, date: '', type: 'ALMOCO', description: '', healthy: true, kcal: 0, protein: 0, carbs: 0 }
const foodD: SavedFood = { id: 0, name: '', kcal: 0, protein: 0 }
const fastD: Fast = { id: 0, start: 0, end: null, targetHours: 16 }
const studyD: StudySession = { id: 0, date: '', subject: '', minutes: 0, questions: 0 }
const examD: Exam = { id: 0, subject: '', title: '', date: '', done: false }
const itemD: Item = { id: 0, name: '', category: 'OUTROS', quantity: 1, value: 0, location: '', notes: '', addedAt: '', expiry: null, kcal: 0, protein: 0 }
const planD: WorkoutPlan = { id: 0, name: '', place: 'ACADEMIA', exercises: [], statSplit: { FORCA: 100 }, notes: '' }

export function normalize(raw: unknown): GameData {
  const base = newGameData()
  if (!isObj(raw)) return base
  // Campos que faltam numa instalação antiga usam o padrão de uma instalação NOVA,
  // mas listas que existem no backup são respeitadas (mesmo vazias).
  const d = fill(base, raw)
  d.player = fill(defaultPlayer(), raw.player)
  d.player.stats = { ...allStats(1), ...(isObj(raw.player) && isObj(raw.player.stats) ? raw.player.stats as Obj : {}) }
  d.player.statXp = { ...allStats(0), ...(isObj(raw.player) && isObj(raw.player.statXp) ? raw.player.statXp as Obj : {}) }
  d.settings = fill(defaultSettings(), raw.settings)
  d.settings.a11y = fill(defaultA11y(), isObj(raw.settings) ? raw.settings.a11y : undefined)
  d.settings.a11y.fontScale = Math.min(2, Math.max(0.85, d.settings.a11y.fontScale))
  const nav = isObj(raw.settings) && Array.isArray(raw.settings.navBar) ? raw.settings.navBar : null
  d.settings.navBar = nav ? [...new Set(nav.filter((x: unknown): x is string => typeof x === 'string' && NAV_SECTIONS.includes(x)))].slice(0, NAV_MAX) : ['QUESTS', 'LIMPEZA', 'TREINO']
  d.timer = fill(defaultTimer(), raw.timer)
  d.dietProfile = fill(defaultDietProfile(), raw.dietProfile)
  d.dietProfile.conditions = Array.isArray(d.dietProfile.conditions)
    ? d.dietProfile.conditions.filter(c => (HEALTH_CONDITIONS as string[]).includes(c)) : []
  if (!(DIET_STYLES as string[]).includes(d.dietProfile.style)) d.dietProfile.style = 'EQUILIBRADA'
  d.pets = list(raw.pets, r => {
    const p = fill<Pet>({ id: 0, name: '', species: 'GATO', breed: '', sex: '', birthDate: '', weightKg: 0, neutered: false, microchip: '', insurance: '',
      insuranceNotes: '', vet: '', vetPhone: '', vaccines: [], notes: '', bond: 0, photoVersion: 0 }, r)
    p.vaccines = list(isObj(r) ? r.vaccines : null, v => fill<PetVaccine>({ id: 0, name: '', date: '', nextDate: null }, v))
    if (!(PET_SPECIES as string[]).includes(p.species)) p.species = 'OUTRO'
    return p
  }).filter(p => p.name)
  d.injuries = list(raw.injuries, r => fill<Injury>({ id: 0, area: 'JOELHO', muscle: null, side: '', note: '', since: '', healedOn: null }, r))
    .filter(i => (BODY_AREAS as string[]).includes(i.area))
  if ('quests' in raw) d.quests = list(raw.quests, r => ({ ...fill(questD, r), weekdays: days(isObj(r) ? r.weekdays : null), dueDate: isObj(r) && typeof r.dueDate === 'string' ? r.dueDate : null,
    prevDueDate: isObj(r) && typeof r.prevDueDate === 'string' ? r.prevDueDate : null, petId: isObj(r) && typeof r.petId === 'number' ? r.petId : null, planId: isObj(r) && typeof r.planId === 'number' ? r.planId : null,
    recur: isObj(r) && ['SEMANAL', 'MENSAL', 'ANUAL'].includes(r.recur as string) ? r.recur as string : '' }))
  if ('cleanTasks' in raw) d.cleanTasks = list(raw.cleanTasks, r => ({ ...fill(cleanD, r), weekdays: days(isObj(r) ? r.weekdays : null) }))
  if ('dungeon' in raw) d.dungeon = list(raw.dungeon, r => fill({ id: 0, title: '', tip: '', blocks: 1, done: false }, r))
  d.goals = list(raw.goals, r => fill(goalD, r)).map(g => ({ ...g, link: GOAL_LINKS.includes(g.link) ? g.link : '', linkId: typeof g.linkId === 'number' ? g.linkId : null }))
  d.workouts = list(raw.workouts, r => fill(workoutD, r))
  d.lifts = list(raw.lifts, r => fill(liftD, r))
  d.wallets = list(raw.wallets, r => fill(walletD, r)).map(w => ({ ...w, kind: WALLET_KINDS.includes(w.kind) ? w.kind : 'BANCO', limit: Math.max(0, w.limit), parentId: w.kind === 'CREDITO' ? null : w.parentId }))
  d.transactions = list(raw.transactions, r => fill(txD, r))
  d.bills = list(raw.bills, r => fill(billD, r))
  d.meals = list(raw.meals, r => fill(mealD, r))
  d.savedFoods = list(raw.savedFoods, r => fill(foodD, r))
  d.fasts = list(raw.fasts, r => fill(fastD, r))
  d.activeFast = isObj(raw.activeFast) ? fill(fastD, raw.activeFast) : null
  d.studySessions = list(raw.studySessions, r => fill(studyD, r))
  d.exams = list(raw.exams, r => fill(examD, r))
  d.items = list(raw.items, r => fill(itemD, r))
  if ('plans' in raw) d.plans = list(raw.plans, r => {
    const p = fill(planD, r)
    p.exercises = list((r as unknown as Obj).exercises, e => fill({ name: '', sets: 3, reps: '10', weightKg: 0, muscles: [] as Exercise['muscles'] }, e))
    return p
  })
  if ('rewards' in raw) d.rewards = list(raw.rewards, r => fill({ id: 0, name: '', cost: 1, glyph: 'presente' }, r))
  if ('badHabits' in raw) d.badHabits = list(raw.badHabits, r => fill({ id: 0, name: '', damage: 10 }, r))
  if ('goodHabits' in raw) d.goodHabits = list(raw.goodHabits, r => fill(habit(0, '', 'DISCIPLINA', 5), r))
  if ('fixedBlocks' in raw) d.fixedBlocks = list(raw.fixedBlocks, r => ({ ...fill({ id: 0, name: '', start: '', end: '', weekdays: [] as number[], kind: 'OUTRO' }, r), weekdays: days(isObj(r) ? r.weekdays : null) }))
  if ('appointments' in raw) d.appointments = list(raw.appointments, r => fill({ id: 0, date: '', time: '', title: '', minutes: 60, note: '', done: false }, r))
  if ('raidWins' in raw && typeof raw.raidWins === 'number') d.raidWins = raw.raidWins
  if (Array.isArray(raw.dayOffs)) d.dayOffs = raw.dayOffs.filter((s): s is string => typeof s === 'string')
  if ('shopping' in raw) d.shopping = list(raw.shopping, r => fill({ id: 0, name: '', category: 'ALIMENTOS' as Item['category'], quantity: 1, notes: '', addedAt: '' }, r))
  if (isObj(raw.raid) && typeof raw.raid.date === 'string') {
    const r = raw.raid
    d.raid = { date: r.date as string, finished: r.finished === true, bonusXp: typeof r.bonusXp === 'number' ? r.bonusXp : 0,
      items: list(r.items, x => fill({ key: '', title: '', time: '', kind: '', refId: 0, status: 'PENDENTE' }, x)) }
  }
  d.weights = list(raw.weights, r => fill({ date: '', kg: 0 }, r))
  d.log = list(raw.log, r => fill({ date: '', text: '' }, r))
  d.pendingTx = list(raw.pendingTx, r => fill({ id: 0, at: 0, amount: 0, income: false, merchant: '', source: '' }, r))
  d.statLastXp = isObj(raw.statLastXp) ? raw.statLastXp as GameData['statLastXp'] : {}
  d.statDecayedThrough = isObj(raw.statDecayedThrough) ? raw.statDecayedThrough as GameData['statDecayedThrough'] : {}
  d.xpByDate = isObj(raw.xpByDate) ? raw.xpByDate as Record<string, number> : {}
  d.achievements = isObj(raw.achievements) ? raw.achievements as Record<string, string> : {}
  d.subjects = Array.isArray(raw.subjects) ? raw.subjects.filter(s => typeof s === 'string') : base.subjects
  d.dailyClears = Array.isArray(raw.dailyClears) ? raw.dailyClears.filter(s => typeof s === 'string') : []
  d.shieldDays = Array.isArray(raw.shieldDays) ? raw.shieldDays.filter(s => typeof s === 'string') : []
  // dados muito antigos (versão 1.0) sem a correção de finanças: começa sem as listas antigas
  if (typeof raw.financeVersion !== 'number') d.financeVersion = 0
  if (typeof raw.fixVersion !== 'number') d.fixVersion = 0
  return d
}
