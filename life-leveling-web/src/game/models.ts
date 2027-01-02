// Modelos do jogo. O formato é o MESMO do app Android (nomes dos campos e dos enums),
// para que um backup feito num aparelho possa ser restaurado no outro.

export type Stat = 'FORCA' | 'AGILIDADE' | 'VITALIDADE' | 'INTELIGENCIA' | 'DISCIPLINA'
export const STATS: Stat[] = ['FORCA', 'AGILIDADE', 'VITALIDADE', 'INTELIGENCIA', 'DISCIPLINA']
export const STAT_INFO: Record<Stat, { label: string; short: string; description: string }> = {
  FORCA: { label: 'Força', short: 'FOR', description: 'Musculação e cargas' },
  AGILIDADE: { label: 'Agilidade', short: 'AGI', description: 'Esportes, lutas, dança e coordenação' },
  VITALIDADE: { label: 'Vitalidade', short: 'VIT', description: 'Cardio, saúde e resistência' },
  INTELIGENCIA: { label: 'Inteligência', short: 'INT', description: 'Estudos e aprendizado' },
  DISCIPLINA: { label: 'Disciplina', short: 'DIS', description: 'Limpeza, rotina e foco' }
}

export type Difficulty = 'E' | 'D' | 'C' | 'B' | 'A' | 'S'
export const DIFFICULTIES: Difficulty[] = ['E', 'D', 'C', 'B', 'A', 'S']
export const DIFF_XP: Record<Difficulty, number> = { E: 10, D: 20, C: 35, B: 50, A: 80, S: 120 }

export type StatMap = Partial<Record<Stat, number>>

export interface Player {
  name: string
  level: number
  xp: number
  totalXp: number
  freePoints: number
  stats: StatMap
  statXp: StatMap
  streak: number
  bestStreak: number
  prestige: number
}

export interface Quest {
  id: number
  title: string
  stat: Stat
  difficulty: Difficulty
  daily: boolean
  lastDone: string | null
  penalty: boolean
  times: number
  doneCount: number
  countDate: string | null
  /** Diária só em alguns dias da semana (1 = segunda ... 7 = domingo). Vazio = todo dia. */
  weekdays: number[]
  /** Quest única marcada para um dia (aaaa-mm-dd): só aparece a partir dessa data. */
  dueDate: string | null
  /** Repetição além de "todo dia": 'SEMANAL' | 'MENSAL' | 'ANUAL' (usa dueDate como próxima data). '' = não repete. */
  recur: string
  /** XP que esta quest deu hoje (para poder desmarcar e devolver). */
  earned: number
  /** Data anterior de uma quest que repete (para desmarcar). */
  prevDueDate: string | null
  /** Pet ligado à quest (cuidados do companheiro). */
  petId: number | null
  /** Quantas vezes a quest foi concluída no total (para objetivos ligados a ela). */
  timesDone: number
  /** Treino ligado: registrar esse treino conclui a quest sozinha. */
  planId: number | null
  /** Exercício ligado: fazer esse exercício (no treino ou numa série) conclui a quest sozinha. */
  exercise: string
  /** Horário marcado na Agenda ("HH:MM"). Vazio = a Agenda sugere um horário livre. */
  time: string
}

/** Horário fixo da rotina (sono, trabalho, trajeto...). Se o fim for antes do início, passa da meia-noite. */
export interface FixedBlock { id: number; name: string; start: string; end: string; weekdays: number[]; kind: string }
/** Compromisso marcado na Agenda. */
export interface Appointment { id: number; date: string; time: string; title: string; minutes: number; note: string; done: boolean }
/** Alvo do Modo Raid. status: PENDENTE, FEITO (no horário), FORA (fora do horário) ou PERDIDO. */
export interface RaidItem { key: string; title: string; time: string; kind: string; refId: number; status: string }
export interface RaidDay { date: string; items: RaidItem[]; finished: boolean; bonusXp: number }

export type PetSpecies = 'GATO' | 'CACHORRO' | 'AVE' | 'PEIXE' | 'ROEDOR' | 'REPTIL' | 'OUTRO'
export const PET_SPECIES: PetSpecies[] = ['GATO', 'CACHORRO', 'AVE', 'PEIXE', 'ROEDOR', 'REPTIL', 'OUTRO']
export const SPECIES_INFO: Record<PetSpecies, { label: string; icon: string }> = {
  GATO: { label: 'Gato', icon: 'gato' }, CACHORRO: { label: 'Cachorro', icon: 'cachorro' }, AVE: { label: 'Ave', icon: 'ave' },
  PEIXE: { label: 'Peixe', icon: 'peixe' }, ROEDOR: { label: 'Roedor', icon: 'roedor' }, REPTIL: { label: 'Réptil', icon: 'reptil' }, OUTRO: { label: 'Outro', icon: 'pata' }
}
/** Vacina ou remédio de rotina do pet (mesmo formato do Android). */
export interface PetVaccine { id: number; name: string; date: string; nextDate: string | null }
/** Pet: companheiro do Jogador (mesmo formato do Android). */
export interface Pet {
  id: number; name: string; species: PetSpecies; breed: string; sex: string; birthDate: string; weightKg: number
  neutered: boolean; microchip: string; insurance: string; insuranceNotes: string; vet: string; vetPhone: string
  vaccines: PetVaccine[]; notes: string; bond: number; photoVersion: number
}

export interface Goal {
  id: number
  title: string
  stat: Stat
  target: number
  unit: string
  current: number
  deadline: string | null
  milestones: number
  doneOn: string | null
  /** Acompanhamento automático: '' = manual, ou um de GOAL_LINKS. */
  link: GoalLink
  /** Conta/caixinha ou quest ligada. */
  linkId: number | null
  /** Valor no dia em que o objetivo foi criado (peso inicial, vezes que a quest já tinha sido feita). */
  base: number
  /** Dia em que começou a contar (yyyy-mm-dd). */
  since: string
}

export type GoalLink = '' | 'SALDO' | 'CONTA' | 'PESO_PERDER' | 'PESO_GANHAR' | 'TREINOS' | 'ESTUDO' | 'QUEST' | 'MISSAO' | 'SEQUENCIA'
export const GOAL_LINKS: GoalLink[] = ['', 'SALDO', 'CONTA', 'PESO_PERDER', 'PESO_GANHAR', 'TREINOS', 'ESTUDO', 'QUEST', 'MISSAO', 'SEQUENCIA']
/** Nome, unidade e a seção que mostra esse objetivo. Mesmos valores do Android (GoalLink). */
export const GOAL_LINK_INFO: Record<GoalLink, { label: string; unit: string; section: string; icon: string }> = {
  '': { label: 'Manual (eu atualizo)', unit: '', section: 'QUESTS', icon: 'alvo' },
  SALDO: { label: 'Dinheiro guardado (todas as contas)', unit: 'R$', section: 'FINANCAS', icon: 'caixinha' },
  CONTA: { label: 'Saldo de uma conta ou caixinha', unit: 'R$', section: 'FINANCAS', icon: 'banco' },
  PESO_PERDER: { label: 'Perder peso', unit: 'kg', section: 'DIETA', icon: 'peso' },
  PESO_GANHAR: { label: 'Ganhar peso', unit: 'kg', section: 'DIETA', icon: 'peso' },
  TREINOS: { label: 'Treinos registrados', unit: 'treinos', section: 'TREINO', icon: 'treino' },
  ESTUDO: { label: 'Horas de estudo', unit: 'horas', section: 'ESTUDOS', icon: 'estudos' },
  QUEST: { label: 'Vezes que fiz uma quest', unit: 'vezes', section: 'QUESTS', icon: 'quests' },
  MISSAO: { label: 'Missões diárias completas', unit: 'dias', section: 'QUESTS', icon: 'fogo' },
  SEQUENCIA: { label: 'Sequência de dias (seguidos)', unit: 'dias', section: 'QUESTS', icon: 'fogo' }
}

export type ExpenseCategory = 'MERCADO' | 'CONTAS' | 'TRANSPORTE' | 'SAUDE' | 'DELIVERY' | 'LAZER' | 'COMPRAS' | 'OUTROS'
export const EXPENSE_CATEGORIES: ExpenseCategory[] = ['MERCADO', 'CONTAS', 'TRANSPORTE', 'SAUDE', 'DELIVERY', 'LAZER', 'COMPRAS', 'OUTROS']
export const CATEGORY_INFO: Record<ExpenseCategory, { label: string; essential: boolean }> = {
  MERCADO: { label: 'Mercado', essential: true },
  CONTAS: { label: 'Contas da casa', essential: true },
  TRANSPORTE: { label: 'Moto / transporte', essential: true },
  SAUDE: { label: 'Saúde', essential: true },
  DELIVERY: { label: 'Lanche / delivery', essential: false },
  LAZER: { label: 'Lazer / jogos', essential: false },
  COMPRAS: { label: 'Compras', essential: false },
  OUTROS: { label: 'Outros', essential: false }
}

export interface Settings {
  reminderEnabled: boolean
  reminderHour: number
  reminderMinute: number
  monthlyNonEssentialLimit: number
  theme: string
  soundEnabled: boolean
  avatarVersion: number
  onboarded: boolean
  sfxVolume: number
  careerTheme: boolean
  lastSplashDate: string
  bankReading: boolean
  budgets: Partial<Record<ExpenseCategory, number>>
  /** Esconde os valores em dinheiro na tela (para mostrar o app a outras pessoas). */
  hideMoney: boolean
  /** Atributos enfraquecem quando ficam muito tempo sem uso. */
  statDecay: boolean
  /** Tamanho do copo de água, em ml. */
  cupMl: number
  /** Opções de acessibilidade (mesmo formato do Android). */
  a11y: Accessibility
  /** Seções fixadas na barra de baixo, entre Status e Mais (até 3). */
  navBar: string[]
}

export interface Accessibility {
  /** Tamanho do texto: 1 = normal, até 2. */
  fontScale: number
  bold: boolean
  highContrast: boolean
  reduceMotion: boolean
  largeTouch: boolean
  colorBlind: boolean
  wideSpacing: boolean
  longNotices: boolean
}
export const defaultA11y = (): Accessibility => ({
  fontScale: 1, bold: false, highContrast: false, reduceMotion: false, largeTouch: false, colorBlind: false, wideSpacing: false, longNotices: false
})
export const FONT_SCALES: [number, string][] = [[1, 'Normal'], [1.15, 'Grande'], [1.3, 'Maior'], [1.5, 'Muito grande'], [1.75, 'Enorme'], [2, 'Máximo']]

export interface PendingTx { id: number; at: number; amount: number; income: boolean; merchant: string; source: string }
export interface Reward { id: number; name: string; cost: number; glyph: string }
/**
 * Hábito bom do dia a dia: uma quest que nunca some. Cada toque dá XP (e cristais).
 * Depois de maxPerDay toques no dia, continua contando, mas sem XP. Igual ao Android.
 */
export interface GoodHabit { id: number; name: string; stat: Stat; difficulty: Difficulty; maxPerDay: number; count: number; countDate: string; total: number }
export interface BadHabit { id: number; name: string; damage: number }
export interface CleanTask {
  id: number; room: string; title: string; everyDays: number; lastDone: string | null
  /** Dias fixos da semana (1 = segunda ... 7 = domingo), ex.: lixo na terça e sexta. Vazio = usa everyDays. */
  weekdays: number[]
}
export interface DungeonStep { id: number; title: string; tip: string; blocks: number; done: boolean }

export type WorkoutType = 'MUSCULACAO' | 'MUAY_THAI' | 'CARDIO' | 'CALISTENIA' | 'OUTRO'
export type TrainPlace = 'ACADEMIA' | 'CASA' | 'LUTA' | 'RUA' | 'QUADRA' | 'PISCINA' | 'ESTUDIO'
export const TRAIN_PLACES: TrainPlace[] = ['ACADEMIA', 'CASA', 'LUTA', 'RUA', 'QUADRA', 'PISCINA', 'ESTUDIO']
export const PLACE_INFO: Record<TrainPlace, { label: string; glyph: string; icon: string }> = {
  ACADEMIA: { label: 'Academia', glyph: '🏋', icon: 'academia' },
  CASA: { label: 'Casa', glyph: '🏠', icon: 'casa' },
  LUTA: { label: 'Luta / artes marciais', glyph: '🥊', icon: 'luta' },
  RUA: { label: 'Rua / ar livre', glyph: '🏃', icon: 'rua' },
  QUADRA: { label: 'Quadra / esporte', glyph: '⚽', icon: 'quadra' },
  PISCINA: { label: 'Piscina', glyph: '🏊', icon: 'piscina' },
  ESTUDIO: { label: 'Estúdio (yoga, dança)', glyph: '🧘', icon: 'estudio' }
}

export type Muscle = 'PESCOCO' | 'TRAPEZIO' | 'OMBROS' | 'PEITO' | 'SERRATIL' | 'BICEPS' | 'TRICEPS' | 'ANTEBRACO' | 'ABDOMEN' | 'OBLIQUOS' | 'COSTAS' | 'MEIO_COSTAS' | 'LOMBAR' | 'GLUTEOS' | 'ABDUTORES' | 'FLEXORES_QUADRIL' | 'QUADRICEPS' | 'ADUTORES' | 'POSTERIORES' | 'PANTURRILHAS' | 'TIBIAL'
export const MUSCLES: Muscle[] = ['PESCOCO', 'TRAPEZIO', 'OMBROS', 'PEITO', 'SERRATIL', 'BICEPS', 'TRICEPS', 'ANTEBRACO', 'ABDOMEN', 'OBLIQUOS', 'COSTAS', 'MEIO_COSTAS', 'LOMBAR', 'GLUTEOS', 'ABDUTORES', 'FLEXORES_QUADRIL', 'QUADRICEPS', 'ADUTORES', 'POSTERIORES', 'PANTURRILHAS', 'TIBIAL']
export const MUSCLE_LABEL: Record<Muscle, string> = {
  PESCOCO: 'Pescoço',
  TRAPEZIO: 'Trapézio',
  OMBROS: 'Ombros',
  PEITO: 'Peito',
  SERRATIL: 'Serrátil',
  BICEPS: 'Bíceps',
  TRICEPS: 'Tríceps',
  ANTEBRACO: 'Antebraço',
  ABDOMEN: 'Abdômen',
  OBLIQUOS: 'Oblíquos',
  COSTAS: 'Dorsais (costas)',
  MEIO_COSTAS: 'Meio das costas (romboides)',
  LOMBAR: 'Lombar',
  GLUTEOS: 'Glúteos',
  ABDUTORES: 'Abdutores (glúteo médio)',
  FLEXORES_QUADRIL: 'Flexores do quadril',
  QUADRICEPS: 'Quadríceps',
  ADUTORES: 'Adutores (parte interna da coxa)',
  POSTERIORES: 'Posteriores da coxa',
  PANTURRILHAS: 'Panturrilhas',
  TIBIAL: 'Tibial (canela)'
}

export interface Exercise { name: string; sets: number; reps: string; weightKg: number; muscles: Muscle[] }
export interface WorkoutPlan { id: number; name: string; place: TrainPlace; exercises: Exercise[]; statSplit: StatMap; notes: string }
export interface Workout {
  id: number; date: string; type: WorkoutType; minutes: number; notes: string
  planName: string; place: TrainPlace | null; statSplit: StatMap; exercisesDone: string[]; muscles: Muscle[]
}
export interface LiftRecord { id: number; date: string; exercise: string; weightKg: number; reps: number }
export const oneRepMax = (l: LiftRecord) => (l.reps <= 1 ? l.weightKg : l.weightKg * (1 + l.reps / 30))

export type TimerPhase = 'PARADO' | 'FOCO' | 'PAUSA'
export interface TimerState {
  focusMin: number; breakMin: number; phase: TimerPhase; endAt: number; pausedRemainingMs: number
  paused: boolean; label: string; stat: Stat; blocksToday: number; blocksDate: string; strict: boolean
}

export interface LogEntry { date: string; text: string }
export interface WeightEntry { date: string; kg: number }

export type MealType = 'CAFE' | 'ALMOCO' | 'LANCHE' | 'JANTA'
export const MEAL_TYPES: MealType[] = ['CAFE', 'ALMOCO', 'LANCHE', 'JANTA']
export const MEAL_LABEL: Record<MealType, string> = { CAFE: 'Café da manhã', ALMOCO: 'Almoço', LANCHE: 'Lanche', JANTA: 'Janta' }
export interface Meal { id: number; date: string; type: MealType; description: string; healthy: boolean; kcal: number; protein: number; carbs: number }

export type Sex = 'MASCULINO' | 'FEMININO'
export type ActivityLevel = 'SEDENTARIO' | 'LEVE' | 'MODERADO' | 'INTENSO'
export const ACTIVITY_INFO: Record<ActivityLevel, { label: string; factor: number }> = {
  SEDENTARIO: { label: 'Sedentário (quase sem exercício)', factor: 1.2 },
  LEVE: { label: 'Leve (1 a 3 treinos por semana)', factor: 1.375 },
  MODERADO: { label: 'Moderado (3 a 5 por semana)', factor: 1.55 },
  INTENSO: { label: 'Intenso (6 a 7 por semana)', factor: 1.725 }
}
export type DietGoal = 'EMAGRECER' | 'MANTER' | 'GANHAR'
export const GOAL_INFO: Record<DietGoal, { label: string; delta: number }> = {
  EMAGRECER: { label: 'Emagrecer', delta: -500 },
  MANTER: { label: 'Manter o peso', delta: 0 },
  GANHAR: { label: 'Ganhar massa', delta: 300 }
}
export interface DietProfile {
  sex: Sex; birthDate: string; heightCm: number; activity: ActivityLevel; goal: DietGoal
  addExerciseKcal: boolean; stepGoal: number
  /** Condições de saúde (ficam só no aparelho). */
  conditions: HealthCondition[]
  style: DietStyle
}

export type HealthCondition = 'DIABETES_1' | 'DIABETES_2' | 'PRE_DIABETES' | 'HIPERTENSAO' | 'COLESTEROL' | 'DOENCA_RENAL' |
  'GESTANTE' | 'LACTANTE' | 'CELIACO' | 'INTOLERANCIA_LACTOSE' | 'TRANSTORNO_ALIMENTAR'
export const HEALTH_CONDITIONS: HealthCondition[] = ['DIABETES_1', 'DIABETES_2', 'PRE_DIABETES', 'HIPERTENSAO', 'COLESTEROL',
  'DOENCA_RENAL', 'GESTANTE', 'LACTANTE', 'CELIACO', 'INTOLERANCIA_LACTOSE', 'TRANSTORNO_ALIMENTAR']
export const CONDITION_LABEL: Record<HealthCondition, string> = {
  DIABETES_1: 'Diabetes tipo 1', DIABETES_2: 'Diabetes tipo 2', PRE_DIABETES: 'Pré-diabetes', HIPERTENSAO: 'Pressão alta',
  COLESTEROL: 'Colesterol alto', DOENCA_RENAL: 'Doença nos rins', GESTANTE: 'Gestante', LACTANTE: 'Amamentando',
  CELIACO: 'Doença celíaca', INTOLERANCIA_LACTOSE: 'Intolerância à lactose', TRANSTORNO_ALIMENTAR: 'Histórico de transtorno alimentar'
}
export type DietStyle = 'EQUILIBRADA' | 'LOW_CARB' | 'VEGETARIANA' | 'VEGANA' | 'MEDITERRANEA' | 'SEM_GLUTEN' | 'SEM_LACTOSE'
export const DIET_STYLES: DietStyle[] = ['EQUILIBRADA', 'LOW_CARB', 'VEGETARIANA', 'VEGANA', 'MEDITERRANEA', 'SEM_GLUTEN', 'SEM_LACTOSE']
export const STYLE_LABEL: Record<DietStyle, string> = {
  EQUILIBRADA: 'Equilibrada', LOW_CARB: 'Low carb', VEGETARIANA: 'Vegetariana', VEGANA: 'Vegana',
  MEDITERRANEA: 'Mediterrânea', SEM_GLUTEN: 'Sem glúten', SEM_LACTOSE: 'Sem lactose'
}

export type BodyArea = 'PESCOCO' | 'OMBRO' | 'COTOVELO' | 'PUNHO' | 'COLUNA' | 'QUADRIL' | 'JOELHO' | 'TORNOZELO' | 'MUSCULO'
export const BODY_AREAS: BodyArea[] = ['PESCOCO', 'OMBRO', 'COTOVELO', 'PUNHO', 'COLUNA', 'QUADRIL', 'JOELHO', 'TORNOZELO', 'MUSCULO']
export const AREA_INFO: Record<BodyArea, { label: string; muscles: Muscle[] }> = {
  PESCOCO: { label: 'Pescoço', muscles: ['PESCOCO', 'TRAPEZIO'] },
  OMBRO: { label: 'Ombro', muscles: ['OMBROS'] },
  COTOVELO: { label: 'Cotovelo', muscles: ['BICEPS', 'TRICEPS', 'ANTEBRACO'] },
  PUNHO: { label: 'Punho / mão', muscles: ['ANTEBRACO'] },
  COLUNA: { label: 'Coluna / lombar', muscles: ['LOMBAR', 'COSTAS', 'MEIO_COSTAS'] },
  QUADRIL: { label: 'Quadril', muscles: ['GLUTEOS', 'ABDUTORES', 'ADUTORES', 'FLEXORES_QUADRIL'] },
  JOELHO: { label: 'Joelho', muscles: ['QUADRICEPS', 'POSTERIORES'] },
  TORNOZELO: { label: 'Tornozelo / pé', muscles: ['PANTURRILHAS', 'TIBIAL'] },
  MUSCULO: { label: 'Músculo específico', muscles: [] }
}
/** Lesão ou limitação registrada (mesmo formato do Android). */
export interface Injury { id: number; area: BodyArea; muscle: Muscle | null; side: string; note: string; since: string; healedOn: string | null }
export interface SavedFood { id: number; name: string; kcal: number; protein: number }
export interface Fast { id: number; start: number; end: number | null; targetHours: number }
export interface StudySession { id: number; date: string; subject: string; minutes: number; questions: number }
export interface Exam { id: number; subject: string; title: string; date: string; done: boolean }

export type ItemCategory = 'ELETRONICOS' | 'FERRAMENTAS' | 'ROUPAS' | 'TREINO' | 'MOTO' | 'CASA' | 'ALIMENTOS' | 'COLECAO' | 'DOCUMENTOS' | 'OUTROS'
export const ITEM_CATEGORIES: ItemCategory[] = ['ELETRONICOS', 'FERRAMENTAS', 'ROUPAS', 'TREINO', 'MOTO', 'CASA', 'ALIMENTOS', 'COLECAO', 'DOCUMENTOS', 'OUTROS']
export const ITEM_INFO: Record<ItemCategory, { label: string; glyph: string; icon: string }> = {
  ELETRONICOS: { label: 'Eletrônicos', glyph: '⚡', icon: 'raio' },
  FERRAMENTAS: { label: 'Ferramentas', glyph: '⚒', icon: 'ferramenta' },
  ROUPAS: { label: 'Roupas', glyph: '👕', icon: 'roupa' },
  TREINO: { label: 'Equip. de treino', glyph: '🥊', icon: 'academia' },
  MOTO: { label: 'Moto', glyph: '🏍', icon: 'moto' },
  CASA: { label: 'Casa', glyph: '🏠', icon: 'casa' },
  ALIMENTOS: { label: 'Alimentos', glyph: '🍎', icon: 'comida' },
  COLECAO: { label: 'Games / coleção', glyph: '🎮', icon: 'controle' },
  DOCUMENTOS: { label: 'Documentos', glyph: '📄', icon: 'documento' },
  OUTROS: { label: 'Outros', glyph: '✦', icon: 'caixa' }
}
export interface Item {
  id: number; name: string; category: ItemCategory; quantity: number; value: number
  location: string; notes: string; addedAt: string; expiry: string | null
  /** Alimentos: calorias e proteína (g) de 1 unidade/porção, para puxar na refeição da Dieta. */
  kcal: number; protein: number
}

/** Item da lista de compras. Ao comprar, vai para o inventário. */
export interface ShoppingItem { id: number; name: string; category: ItemCategory; quantity: number; notes: string; addedAt: string }

export type WalletKind = 'BANCO' | 'CAIXINHA' | 'VOUCHER' | 'DINHEIRO' | 'CREDITO'
export const WALLET_KINDS: WalletKind[] = ['BANCO', 'CAIXINHA', 'VOUCHER', 'DINHEIRO', 'CREDITO']
export const WALLET_INFO: Record<WalletKind, { label: string; glyph: string; icon: string }> = {
  BANCO: { label: 'Conta bancária', glyph: '🏦', icon: 'banco' },
  CAIXINHA: { label: 'Caixinha / investimento', glyph: '📦', icon: 'caixinha' },
  VOUCHER: { label: 'Vale (Flash, VR...)', glyph: '💳', icon: 'voucher' },
  DINHEIRO: { label: 'Dinheiro vivo', glyph: '💵', icon: 'dinheiro' },
  CREDITO: { label: 'Cartão de crédito', glyph: '💳', icon: 'credito' }
}
/**
 * Conta, caixinha, vale, dinheiro ou cartão de crédito. No cartão, o saldo fica negativo com o que já foi usado
 * (gastar no cartão tira do saldo; pagar a fatura é uma transferência para ele) e [limit] é o limite.
 * Cartão de crédito não entra no Gold.
 */
export interface Wallet { id: number; name: string; kind: WalletKind; balance: number; parentId: number | null; limit: number }
export interface Transaction {
  id: number; date: string; amount: number; income: boolean; walletId: number | null
  category: ExpenseCategory | null; description: string; essential: boolean
  billId: number | null; billMonth: string | null; transferTo: number | null
}
export type BillKind = 'FIXA' | 'PARCELADA' | 'UNICA'
export const BILL_LABEL: Record<BillKind, string> = { FIXA: 'Conta fixa mensal', PARCELADA: 'Parcelada', UNICA: 'Pagamento único' }
export interface Bill {
  id: number; name: string; amount: number; kind: BillKind; dueDay: number; startMonth: string
  installments: number; paidMonths: string[]; category: ExpenseCategory; walletId: number | null; active: boolean
}
export interface BillDue { bill: Bill; month: string; index: number; total: number; dueDate: string; paid: boolean }

export interface GameData {
  version: number
  player: Player
  quests: Quest[]
  cleanTasks: CleanTask[]
  dungeon: DungeonStep[]
  dungeonClears: number
  workouts: Workout[]
  lifts: LiftRecord[]
  timer: TimerState
  lastDayChecked: string
  lastDailyClear: string
  /** XP do bônus da Missão Diária de hoje (para poder desmarcar). */
  dailyBonusXp: number
  log: LogEntry[]
  settings: Settings
  expenses: unknown[]
  incomes: unknown[]
  debts: unknown[]
  lastNoSpendDay: string
  noSpendStreak: number
  wallets: Wallet[]
  transactions: Transaction[]
  bills: Bill[]
  financeVersion: number
  weights: WeightEntry[]
  weightGoal: number
  waterDate: string
  waterCups: number
  waterGoal: number
  waterRewardDate: string
  meals: Meal[]
  mealPrepWeek: string
  dietProfile: DietProfile
  savedFoods: SavedFood[]
  fasts: Fast[]
  activeFast: Fast | null
  calorieDayClosed: string
  hcDate: string
  hcSteps: number
  hcActiveKcal: number
  hcSyncAt: number
  stepsRewardDate: string
  subjects: string[]
  studySessions: StudySession[]
  exams: Exam[]
  items: Item[]
  plans: WorkoutPlan[]
  xpByDate: Record<string, number>
  dailyClears: string[]
  achievements: Record<string, string>
  equippedTitle: string
  fixVersion: number
  crystals: number
  rewards: Reward[]
  streakShields: number
  shieldDays: string[]
  hp: number
  badHabits: BadHabit[]
  goodHabits: GoodHabit[]
  fixedBlocks: FixedBlock[]
  appointments: Appointment[]
  raid: RaidDay | null
  raidWins: number
  /** Dias de folga marcados na Agenda: a Missão Diária não cobra penalidade. */
  dayOffs: string[]
  shopping: ShoppingItem[]
  pendingTx: PendingTx[]
  archivedTx: number
  archivedMeals: number
  goals: Goal[]
  /** Último dia em que cada atributo ganhou XP. */
  statLastXp: Partial<Record<Stat, string>>
  /** Até que dia o enfraquecimento já foi aplicado, por atributo. */
  statDecayedThrough: Partial<Record<Stat, string>>
  /** Água de hoje em ml (substitui os copos). */
  waterMl: number
  waterGoalMl: number
  injuries: Injury[]
  pets: Pet[]
}

export interface Archive { transactions: Transaction[]; meals: Meal[] }
