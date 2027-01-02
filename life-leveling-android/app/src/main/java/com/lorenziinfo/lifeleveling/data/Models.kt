package com.lorenziinfo.lifeleveling.data

import kotlinx.serialization.Serializable

/** Os cinco atributos do jogador. */
@Serializable
enum class Stat(val label: String, val short: String, val description: String) {
    FORCA("Força", "FOR", "Musculação e cargas"),
    AGILIDADE("Agilidade", "AGI", "Esportes, lutas, dança e coordenação"),
    VITALIDADE("Vitalidade", "VIT", "Cardio, saúde e resistência"),
    INTELIGENCIA("Inteligência", "INT", "Estudos e aprendizado"),
    DISCIPLINA("Disciplina", "DIS", "Limpeza, rotina e foco")
}

/** Dificuldade de uma quest: define o XP. */
@Serializable
enum class Difficulty(val label: String, val xp: Int) {
    E("E", 10), D("D", 20), C("C", 35), B("B", 50), A("A", 80), S("S", 120)
}

@Serializable
data class Player(
    val name: String = "Caçador",
    val level: Int = 1,
    val xp: Int = 0,
    val totalXp: Int = 0,
    val freePoints: Int = 0,
    /** Pontos de atributo (sobem por uso e por pontos livres). */
    val stats: Map<Stat, Int> = Stat.entries.associateWith { 1 },
    /** XP acumulado em cada atributo; a cada 100 vira +1 ponto. */
    val statXp: Map<Stat, Int> = Stat.entries.associateWith { 0 },
    val streak: Int = 0,
    val bestStreak: Int = 0,
    /** Quantas vezes o jogador fez Prestígio (resetou do nível 100). */
    val prestige: Int = 0
)

@Serializable
data class Quest(
    val id: Long,
    val title: String,
    val stat: Stat,
    val difficulty: Difficulty,
    /** true = faz parte da Missão Diária (reinicia todo dia). */
    val daily: Boolean,
    /** Data (yyyy-MM-dd) em que foi concluída pela última vez. */
    val lastDone: String? = null,
    /** Quest gerada por falhar a Missão Diária. */
    val penalty: Boolean = false,
    /** Quantas vezes precisa ser feita (ex.: encher a garrafa 4 vezes). Cada vez dá o XP da dificuldade. */
    val times: Int = 1,
    /** Quantas vezes já foi feita (no dia, se for diária). */
    val doneCount: Int = 0,
    /** Dia do contador acima (para zerar as diárias no dia seguinte). */
    val countDate: String? = null,
    /** Diária só em alguns dias da semana (1 = segunda ... 7 = domingo). Vazio = todo dia. */
    val weekdays: List<Int> = emptyList(),
    /** Quest única marcada para um dia (yyyy-MM-dd): só aparece a partir dessa data. */
    val dueDate: String? = null,
    /** Repetição além de "todo dia": "SEMANAL", "MENSAL", "ANUAL" (usa dueDate como próxima data). Vazio = não repete. */
    val recur: String = "",
    /** XP que esta quest deu hoje (para poder desmarcar e devolver). */
    val earned: Int = 0,
    /** Data anterior de uma quest que repete (para desmarcar). */
    val prevDueDate: String? = null,
    /** Pet ligado à quest (cuidados do companheiro). */
    val petId: Long? = null,
    /** Quantas vezes a quest foi concluída no total (para objetivos ligados a ela). */
    val timesDone: Int = 0,
    /** Treino ligado: registrar esse treino conclui a quest sozinha. */
    val planId: Long? = null,
    /** Exercício ligado: fazer esse exercício (no treino ou numa série) conclui a quest sozinha. */
    val exercise: String = "",
    /** Horário marcado na Agenda ("HH:MM"). Vazio = a Agenda sugere um horário livre. */
    val time: String = ""
)

/** Horário fixo da rotina (sono, trabalho, trajeto...). A Agenda não sugere quests por cima dele. */
@Serializable
data class FixedBlock(
    val id: Long,
    val name: String,
    /** "HH:MM". Se o fim for antes do início (ex.: sono 23:00 às 07:00), passa da meia-noite. */
    val start: String,
    val end: String,
    /** 1 = segunda ... 7 = domingo. Vazio = todo dia. */
    val weekdays: List<Int> = emptyList(),
    /** SONO, TRABALHO, TRAJETO, REFEICAO ou OUTRO. */
    val kind: String = "OUTRO"
)

/** Compromisso marcado na Agenda (consulta, reunião, aula...). */
@Serializable
data class Appointment(
    val id: Long,
    val date: String,
    val time: String,
    val title: String,
    val minutes: Int = 60,
    val note: String = "",
    val done: Boolean = false
)

/** Alvo do Modo Raid: um item da agenda com o horário que valia quando o raid começou. */
@Serializable
data class RaidItem(
    val key: String,
    val title: String,
    val time: String,
    val kind: String,
    val refId: Long,
    /** PENDENTE, FEITO (no horário), FORA (feito fora do horário) ou PERDIDO. */
    val status: String = "PENDENTE"
)

/** Raid do dia: seguir a agenda à risca. */
@Serializable
data class RaidDay(
    val date: String,
    val items: List<RaidItem>,
    val finished: Boolean = false,
    val bonusXp: Int = 0
)

/** Objetivo de longo prazo: uma meta com número (ex.: ler 12 livros, guardar R$ 5.000). */
@Serializable
data class Goal(
    val id: Long,
    val title: String,
    val stat: Stat,
    val target: Double,
    val unit: String,
    val current: Double = 0.0,
    /** Prazo opcional (yyyy-MM-dd). */
    val deadline: String? = null,
    /** Quantos marcos de 25% já deram XP (0 a 3). */
    val milestones: Int = 0,
    /** Dia em que foi concluído. */
    val doneOn: String? = null,
    /** Acompanhamento automático: "" = manual, ou o nome de um GoalLink. */
    val link: String = "",
    /** Conta/caixinha ou quest ligada. */
    val linkId: Long? = null,
    /** Valor no dia em que foi criado (peso inicial, vezes que a quest já tinha sido feita). */
    val base: Double = 0.0,
    /** Dia em que começou a contar (yyyy-MM-dd). */
    val since: String = ""
)

/** De onde um objetivo tira o progresso sozinho. Mesmos nomes da versão web. */
enum class GoalLink(val label: String, val unit: String, val section: String, val icon: String) {
    SALDO("Dinheiro guardado (todas as contas)", "R$", "FINANCAS", "caixinha"),
    CONTA("Saldo de uma conta ou caixinha", "R$", "FINANCAS", "banco"),
    PESO_PERDER("Perder peso", "kg", "DIETA", "peso"),
    PESO_GANHAR("Ganhar peso", "kg", "DIETA", "peso"),
    TREINOS("Treinos registrados", "treinos", "TREINO", "treino"),
    ESTUDO("Horas de estudo", "horas", "ESTUDOS", "estudos"),
    QUEST("Vezes que fiz uma quest", "vezes", "QUESTS", "quests"),
    MISSAO("Missões diárias completas", "dias", "QUESTS", "fogo"),
    SEQUENCIA("Sequência de dias (seguidos)", "dias", "QUESTS", "fogo");

    companion object {
        fun of(s: String): GoalLink? = entries.find { it.name == s }
    }
}

@Serializable
data class Settings(
    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 30,
    /** Limite mensal para gastos supérfluos (0 = sem limite). */
    val monthlyNonEssentialLimit: Int = 0,
    val theme: String = "SISTEMA",
    val soundEnabled: Boolean = true,
    /** Muda quando a foto de perfil é trocada (força recarregar a imagem). */
    val avatarVersion: Long = 0,
    /** Já passou pela tela de boas-vindas (primeira abertura). */
    val onboarded: Boolean = false,
    /** Volume dos efeitos sonoros, de 0 a 1. */
    val sfxVolume: Float = 0.8f,
    /** O tema muda sozinho conforme o nível (evolução do personagem). */
    val careerTheme: Boolean = true,
    /** Último dia em que a abertura completa foi mostrada. */
    val lastSplashDate: String = "",
    /** Ler notificações do banco para sugerir lançamentos. */
    val bankReading: Boolean = true,
    /** Orçamento mensal por categoria (R$). */
    val budgets: Map<ExpenseCategory, Int> = emptyMap(),
    /** Esconde os valores em dinheiro na tela (para mostrar o app a outras pessoas). */
    val hideMoney: Boolean = false,
    /** Atributos enfraquecem quando ficam muito tempo sem uso. */
    val statDecay: Boolean = true,
    /** Tamanho do copo de água, em ml. */
    val cupMl: Int = 250,
    /** Opções de acessibilidade. */
    val a11y: Accessibility = Accessibility(),
    /** Seções fixadas na barra de baixo, entre Status e Mais (até 3). */
    val navBar: List<String> = listOf("QUESTS", "LIMPEZA", "TREINO")
)

/** Acessibilidade: o mesmo formato no Android e no iPhone/computador (o backup leva junto). */
@Serializable
data class Accessibility(
    /** Tamanho do texto: 1.0 = normal, até 2.0. Soma com o tamanho do texto do sistema. */
    val fontScale: Float = 1f,
    /** Texto em negrito. */
    val bold: Boolean = false,
    /** Alto contraste: textos mais claros, contornos mais fortes, sem brilhos. */
    val highContrast: Boolean = false,
    /** Reduzir animações (abertura curta, sem pulsar nem brilhar). */
    val reduceMotion: Boolean = false,
    /** Botões e opções maiores, mais fáceis de tocar. */
    val largeTouch: Boolean = false,
    /** Cores seguras para daltonismo (vermelho/verde trocados por laranja/azul) e ✓ nas opções marcadas. */
    val colorBlind: Boolean = false,
    /** Mais espaço entre letras e linhas (ajuda dislexia e baixa visão). */
    val wideSpacing: Boolean = false,
    /** Avisos do Sistema ficam mais tempo na tela (para ler com calma). */
    val longNotices: Boolean = false
)

/** Lançamento detectado numa notificação do banco, esperando confirmação. */
@Serializable
data class PendingTx(
    val id: Long,
    val at: Long,
    val amount: Double,
    val income: Boolean,
    val merchant: String,
    val source: String
)

/** Recompensa da loja: algo real que você "compra" com Cristais ganhos nas missões. */
@Serializable
data class Reward(val id: Long, val name: String, val cost: Int, val glyph: String = "presente")

/**
 * Hábito bom do dia a dia: uma quest que nunca some. Cada toque dá XP (e cristais).
 * Depois de [maxPerDay] toques no dia, continua contando, mas sem XP (para não virar farm).
 */
@Serializable
data class GoodHabit(
    val id: Long,
    val name: String,
    val stat: Stat = Stat.DISCIPLINA,
    val difficulty: Difficulty = Difficulty.E,
    val maxPerDay: Int = 5,
    val count: Int = 0,
    val countDate: String = "",
    val total: Int = 0
)

/** Hábito ruim: marcar tira HP. */
@Serializable
data class BadHabit(val id: Long, val name: String, val damage: Int)

@Serializable
data class CleanTask(
    val id: Long,
    val room: String,
    val title: String,
    /** A cada quantos dias a tarefa vence. */
    val everyDays: Int,
    val lastDone: String? = null,
    /** Em vez de "a cada X dias": dias fixos da semana (1 = segunda ... 7 = domingo), ex.: lixo na terça e sexta. */
    val weekdays: List<Int> = emptyList()
)

@Serializable
data class DungeonStep(
    val id: Int,
    val title: String,
    val tip: String,
    val blocks: Int,
    val done: Boolean = false
)

@Serializable
enum class WorkoutType(val label: String, val stat: Stat) {
    MUSCULACAO("Musculação", Stat.FORCA),
    MUAY_THAI("Luta / artes marciais", Stat.AGILIDADE),
    CARDIO("Cardio / corrida", Stat.VITALIDADE),
    CALISTENIA("Calistenia (flexão, barra...)", Stat.FORCA),
    OUTRO("Outro", Stat.VITALIDADE)
}

@Serializable
enum class TrainPlace(val label: String, val glyph: String) {
    ACADEMIA("Academia", "🏋"),
    CASA("Casa", "🏠"),
    LUTA("Luta / artes marciais", "🥊"),
    RUA("Rua / ar livre", "🏃"),
    QUADRA("Quadra / esporte", "⚽"),
    PISCINA("Piscina", "🏊"),
    ESTUDIO("Estúdio (yoga, dança)", "🧘")
}

@Serializable
data class Exercise(
    val name: String,
    val sets: Int = 3,
    /** Texto livre: "10", "8-12", "30 s", "até a falha"... */
    val reps: String = "10",
    val weightKg: Double = 0.0,
    /** Grupos musculares trabalhados (escolhidos no mapa do corpo). */
    val muscles: List<Muscle> = emptyList()
)

/** Grupos musculares do mapa do corpo (frente e costas). */
@Serializable
enum class Muscle(val label: String) {
    PESCOCO("Pescoço"),
    TRAPEZIO("Trapézio"),
    OMBROS("Ombros"),
    PEITO("Peito"),
    SERRATIL("Serrátil"),
    BICEPS("Bíceps"),
    TRICEPS("Tríceps"),
    ANTEBRACO("Antebraço"),
    ABDOMEN("Abdômen"),
    OBLIQUOS("Oblíquos"),
    COSTAS("Dorsais (costas)"),
    MEIO_COSTAS("Meio das costas (romboides)"),
    LOMBAR("Lombar"),
    GLUTEOS("Glúteos"),
    ABDUTORES("Abdutores (glúteo médio)"),
    FLEXORES_QUADRIL("Flexores do quadril"),
    QUADRICEPS("Quadríceps"),
    ADUTORES("Adutores (parte interna da coxa)"),
    POSTERIORES("Posteriores da coxa"),
    PANTURRILHAS("Panturrilhas"),
    TIBIAL("Tibial (canela)")
}

/** Um treino montado pelo jogador, com a divisão de XP entre atributos. */
@Serializable
data class WorkoutPlan(
    val id: Long,
    val name: String,
    val place: TrainPlace,
    val exercises: List<Exercise> = emptyList(),
    /** Peso de cada atributo (ex.: FOR 60, VIT 40). */
    val statSplit: Map<Stat, Int> = mapOf(Stat.FORCA to 100),
    val notes: String = ""
)

@Serializable
data class Workout(
    val id: Long,
    val date: String,
    /** Tipo antigo (versão 1.0); treinos novos usam o plano. */
    val type: WorkoutType = WorkoutType.OUTRO,
    val minutes: Int,
    val notes: String = "",
    val planName: String = "",
    val place: TrainPlace? = null,
    val statSplit: Map<Stat, Int> = emptyMap(),
    /** Exercícios marcados como feitos nesta sessão. */
    val exercisesDone: List<String> = emptyList(),
    /** Grupos musculares treinados nesta sessão. */
    val muscles: List<Muscle> = emptyList()
)

@Serializable
data class LiftRecord(
    val id: Long,
    val date: String,
    val exercise: String,
    val weightKg: Double,
    val reps: Int
) {
    /** Carga máxima estimada para 1 repetição (fórmula de Epley). */
    val oneRepMax: Double get() = if (reps <= 1) weightKg else weightKg * (1 + reps / 30.0)
}

@Serializable
enum class TimerPhase { PARADO, FOCO, PAUSA }

@Serializable
data class TimerState(
    val focusMin: Int = 25,
    val breakMin: Int = 5,
    val phase: TimerPhase = TimerPhase.PARADO,
    /** Momento (ms) em que a fase atual termina; 0 se pausado/parado. */
    val endAt: Long = 0,
    /** Tempo restante guardado quando o timer está pausado. */
    val pausedRemainingMs: Long = 0,
    val paused: Boolean = false,
    /** Para que atividade o bloco está sendo usado (ex.: "Limpeza"). */
    val label: String = "Limpeza",
    val stat: Stat = Stat.DISCIPLINA,
    val blocksToday: Int = 0,
    val blocksDate: String = "",
    /** Modo foco rígido: sair do app durante o foco faz o bloco falhar. */
    val strict: Boolean = false
)

@Serializable
data class LogEntry(val date: String, val text: String)

// --------------------------------------------------------------------- dieta

@Serializable
data class WeightEntry(val date: String, val kg: Double)

@Serializable
enum class MealType(val label: String) {
    CAFE("Café da manhã"), ALMOCO("Almoço"), LANCHE("Lanche"), JANTA("Janta")
}

@Serializable
data class Meal(
    val id: Long,
    val date: String,
    val type: MealType,
    val description: String = "",
    /** true = comida de verdade; false = besteira. */
    val healthy: Boolean,
    val kcal: Int = 0,
    /** Proteína em gramas. */
    val protein: Int = 0,
    /** Carboidratos em gramas (útil para diabetes e low carb). */
    val carbs: Int = 0
)

@Serializable
enum class Sex(val label: String) { MASCULINO("Masculino"), FEMININO("Feminino") }

@Serializable
enum class ActivityLevel(val label: String, val factor: Double) {
    SEDENTARIO("Sedentário (quase sem exercício)", 1.2),
    LEVE("Leve (1 a 3 treinos por semana)", 1.375),
    MODERADO("Moderado (3 a 5 por semana)", 1.55),
    INTENSO("Intenso (6 a 7 por semana)", 1.725)
}

@Serializable
enum class DietGoal(val label: String, val delta: Int) {
    EMAGRECER("Emagrecer", -500),
    MANTER("Manter o peso", 0),
    GANHAR("Ganhar massa", 300)
}

@Serializable
data class DietProfile(
    val sex: Sex = Sex.MASCULINO,
    /** yyyy-MM-dd */
    val birthDate: String = "",
    val heightCm: Int = 0,
    val activity: ActivityLevel = ActivityLevel.SEDENTARIO,
    val goal: DietGoal = DietGoal.EMAGRECER,
    /** Somar as calorias gastas em exercício (do relógio) à meta do dia. */
    val addExerciseKcal: Boolean = false,
    val stepGoal: Int = 8000,
    /** Condições de saúde informadas pelo jogador (ficam só no aparelho). */
    val conditions: List<HealthCondition> = emptyList(),
    /** Tipo de alimentação. */
    val style: DietStyle = DietStyle.EQUILIBRADA
)

/** Condições que mudam as orientações da dieta e do jejum. */
@Serializable
enum class HealthCondition(val label: String) {
    DIABETES_1("Diabetes tipo 1"),
    DIABETES_2("Diabetes tipo 2"),
    PRE_DIABETES("Pré-diabetes"),
    HIPERTENSAO("Pressão alta"),
    COLESTEROL("Colesterol alto"),
    DOENCA_RENAL("Doença nos rins"),
    GESTANTE("Gestante"),
    LACTANTE("Amamentando"),
    CELIACO("Doença celíaca"),
    INTOLERANCIA_LACTOSE("Intolerância à lactose"),
    TRANSTORNO_ALIMENTAR("Histórico de transtorno alimentar")
}

/** Tipos de alimentação. */
@Serializable
enum class DietStyle(val label: String) {
    EQUILIBRADA("Equilibrada"),
    LOW_CARB("Low carb"),
    VEGETARIANA("Vegetariana"),
    VEGANA("Vegana"),
    MEDITERRANEA("Mediterrânea"),
    SEM_GLUTEN("Sem glúten"),
    SEM_LACTOSE("Sem lactose")
}

/** Regiões do corpo para registrar lesões e limitações. */
@Serializable
enum class BodyArea(val label: String, val muscles: List<Muscle>) {
    PESCOCO("Pescoço", listOf(Muscle.PESCOCO, Muscle.TRAPEZIO)),
    OMBRO("Ombro", listOf(Muscle.OMBROS)),
    COTOVELO("Cotovelo", listOf(Muscle.BICEPS, Muscle.TRICEPS, Muscle.ANTEBRACO)),
    PUNHO("Punho / mão", listOf(Muscle.ANTEBRACO)),
    COLUNA("Coluna / lombar", listOf(Muscle.LOMBAR, Muscle.COSTAS, Muscle.MEIO_COSTAS)),
    QUADRIL("Quadril", listOf(Muscle.GLUTEOS, Muscle.ABDUTORES, Muscle.ADUTORES, Muscle.FLEXORES_QUADRIL)),
    JOELHO("Joelho", listOf(Muscle.QUADRICEPS, Muscle.POSTERIORES)),
    TORNOZELO("Tornozelo / pé", listOf(Muscle.PANTURRILHAS, Muscle.TIBIAL)),
    MUSCULO("Músculo específico", emptyList())
}

/** Lesão ou limitação registrada. */
@Serializable
data class Injury(
    val id: Long,
    val area: BodyArea,
    /** Para "músculo específico". */
    val muscle: Muscle? = null,
    /** Esquerdo, Direito ou Ambos. */
    val side: String = "",
    val note: String = "",
    val since: String,
    /** Dia em que marcou como recuperada (null = ainda ativa). */
    val healedOn: String? = null
)

@Serializable
data class SavedFood(val id: Long, val name: String, val kcal: Int, val protein: Int = 0)

@Serializable
data class Fast(
    val id: Long,
    /** Início e fim em milissegundos. */
    val start: Long,
    val end: Long? = null,
    val targetHours: Int
)

// ------------------------------------------------------------------- estudos

@Serializable
data class StudySession(
    val id: Long,
    val date: String,
    val subject: String,
    val minutes: Int,
    val questions: Int = 0
)

@Serializable
data class Exam(
    val id: Long,
    val subject: String,
    val title: String,
    /** yyyy-MM-dd */
    val date: String,
    val done: Boolean = false
)

// ---------------------------------------------------------------- inventário

@Serializable
enum class ItemCategory(val label: String, val glyph: String) {
    ELETRONICOS("Eletrônicos", "⚡"),
    FERRAMENTAS("Ferramentas", "⚒"),
    ROUPAS("Roupas", "👕"),
    TREINO("Equip. de treino", "🥊"),
    MOTO("Moto", "🏍"),
    CASA("Casa", "🏠"),
    ALIMENTOS("Alimentos", "🍎"),
    COLECAO("Games / coleção", "🎮"),
    DOCUMENTOS("Documentos", "📄"),
    OUTROS("Outros", "✦")
}

@Serializable
data class Item(
    val id: Long,
    val name: String,
    val category: ItemCategory,
    val quantity: Int = 1,
    /** Valor estimado de uma unidade, em R$ (0 = não informado). */
    val value: Double = 0.0,
    val location: String = "",
    val notes: String = "",
    val addedAt: String = "",
    /** Data de validade (yyyy-MM-dd), usada principalmente em alimentos. */
    val expiry: String? = null,
    /** Alimentos: calorias e proteína (g) de 1 unidade/porção, para puxar na refeição da Dieta. */
    val kcal: Int = 0,
    val protein: Int = 0
)

/** Item da lista de compras. Ao comprar, vai para o inventário. */
@Serializable
data class ShoppingItem(
    val id: Long,
    val name: String,
    val category: ItemCategory = ItemCategory.ALIMENTOS,
    val quantity: Int = 1,
    val notes: String = "",
    val addedAt: String = ""
)

// ------------------------------------------------------------------ finanças

@Serializable
enum class ExpenseCategory(val label: String, val essential: Boolean) {
    MERCADO("Mercado", true),
    CONTAS("Contas da casa", true),
    TRANSPORTE("Moto / transporte", true),
    SAUDE("Saúde", true),
    DELIVERY("Lanche / delivery", false),
    LAZER("Lazer / jogos", false),
    COMPRAS("Compras", false),
    OUTROS("Outros", false)
}

@Serializable
data class Expense(
    val id: Long,
    val date: String,
    val amount: Double,
    val category: ExpenseCategory,
    val description: String = "",
    /** false = supérfluo (algo que dava pra evitar). */
    val essential: Boolean
)

@Serializable
data class Income(val id: Long, val date: String, val amount: Double, val description: String = "")

/** Conta, caixinha ou carteira. O Gold é a soma de todos os saldos. */
@Serializable
enum class WalletKind(val label: String, val glyph: String) {
    BANCO("Conta bancária", "🏦"),
    CAIXINHA("Caixinha / investimento", "📦"),
    VOUCHER("Vale (Flash, VR...)", "💳"),
    DINHEIRO("Dinheiro vivo", "💵"),
    CREDITO("Cartão de crédito", "💳")
}

@Serializable
data class Wallet(
    val id: Long,
    val name: String,
    val kind: WalletKind,
    val balance: Double = 0.0,
    /** Caixinhas ficam dentro de uma conta bancária. */
    val parentId: Long? = null,
    /**
     * Limite do cartão de crédito. No cartão, o saldo fica negativo com o que já foi usado
     * (gastar tira do saldo; pagar a fatura é transferir para ele). Cartão não entra no Gold.
     */
    val limit: Double = 0.0
)

@Serializable
data class Transaction(
    val id: Long,
    val date: String,
    val amount: Double,
    val income: Boolean,
    val walletId: Long? = null,
    val category: ExpenseCategory? = null,
    val description: String = "",
    val essential: Boolean = true,
    val billId: Long? = null,
    /** Mês da cobrança paga (yyyy-MM), quando é pagamento de conta. */
    val billMonth: String? = null,
    /** Se preenchido, é uma transferência entre carteiras (não conta como gasto). */
    val transferTo: Long? = null
)

@Serializable
enum class BillKind(val label: String) {
    FIXA("Conta fixa mensal"),
    PARCELADA("Parcelada"),
    UNICA("Pagamento único")
}

/** Conta a pagar, no estilo dos pagamentos do Nubank. */
@Serializable
data class Bill(
    val id: Long,
    val name: String,
    val amount: Double,
    val kind: BillKind,
    val dueDay: Int,
    /** Mês da primeira parcela/cobrança (yyyy-MM). */
    val startMonth: String,
    val installments: Int = 1,
    /** Meses (yyyy-MM) já pagos. */
    val paidMonths: List<String> = emptyList(),
    val category: ExpenseCategory = ExpenseCategory.CONTAS,
    val walletId: Long? = null,
    val active: Boolean = true
)

/** Uma cobrança de um mês específico. */
data class BillDue(
    val bill: Bill,
    val month: String,
    val index: Int,
    val total: Int,
    val dueDate: java.time.LocalDate,
    val paid: Boolean
)

/** (Versão 1.0) Uma dívida era um chefe. Hoje é convertida em pagamento. */
@Serializable
data class Debt(val id: Long, val name: String, val total: Double, val paid: Double = 0.0) {
    val remaining: Double get() = (total - paid).coerceAtLeast(0.0)
    val defeated: Boolean get() = paid >= total - 0.005
}

@Serializable
data class GameData(
    val version: Int = 1,
    val player: Player = Player(),
    val quests: List<Quest> = Defaults.quests(),
    val cleanTasks: List<CleanTask> = Defaults.cleanTasks(),
    val dungeon: List<DungeonStep> = Defaults.dungeon(),
    val dungeonClears: Int = 0,
    val workouts: List<Workout> = emptyList(),
    val lifts: List<LiftRecord> = emptyList(),
    val timer: TimerState = TimerState(),
    /** Último dia em que a Missão Diária foi verificada. */
    val lastDayChecked: String = "",
    /** Último dia em que a Missão Diária foi completada inteira. */
    val lastDailyClear: String = "",
    /** XP do bônus da Missão Diária de hoje (para poder desmarcar). */
    val dailyBonusXp: Int = 0,
    val log: List<LogEntry> = emptyList(),
    val settings: Settings = Settings(),
    val expenses: List<Expense> = emptyList(),
    val incomes: List<Income> = emptyList(),
    val debts: List<Debt> = emptyList(),
    /** Último dia fechado sem gasto supérfluo. */
    val lastNoSpendDay: String = "",
    val noSpendStreak: Int = 0,
    val wallets: List<Wallet> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val bills: List<Bill> = emptyList(),
    /** Versão do formato dos dados financeiros (para migrar sem perder nada). */
    val financeVersion: Int = 0,
    // dieta
    val weights: List<WeightEntry> = emptyList(),
    val weightGoal: Double = 0.0,
    val waterDate: String = "",
    val waterCups: Int = 0,
    val waterGoal: Int = 8,
    val waterRewardDate: String = "",
    val meals: List<Meal> = emptyList(),
    /** Semana (ex.: 2026-W51) em que a marmita da semana foi preparada. */
    val mealPrepWeek: String = "",
    val dietProfile: DietProfile = DietProfile(),
    val savedFoods: List<SavedFood> = emptyList(),
    val fasts: List<Fast> = emptyList(),
    val activeFast: Fast? = null,
    val calorieDayClosed: String = "",
    // dados do relógio (Health Connect)
    val hcDate: String = "",
    val hcSteps: Long = 0,
    val hcActiveKcal: Int = 0,
    val hcSyncAt: Long = 0,
    val stepsRewardDate: String = "",
    // estudos
    val subjects: List<String> = listOf("Faculdade", "Inglês", "Programação"),
    val studySessions: List<StudySession> = emptyList(),
    val exams: List<Exam> = emptyList(),
    // inventário
    val items: List<Item> = emptyList(),
    // treinos personalizados
    val plans: List<WorkoutPlan> = Defaults.plans(),
    /** XP ganho por dia (últimos 90 dias), para o relatório semanal. */
    val xpByDate: Map<String, Int> = emptyMap(),
    /** Dias em que a Missão Diária foi completada. */
    val dailyClears: List<String> = emptyList(),
    /** Conquistas desbloqueadas (id -> data). */
    val achievements: Map<String, String> = emptyMap(),
    /** Título escolhido para aparecer no Status ("" = título do nível). */
    val equippedTitle: String = "",
    /** Versão das correções aplicadas aos dados salvos. */
    val fixVersion: Int = 0,
    // loja, escudos e vida
    val crystals: Int = 0,
    val rewards: List<Reward> = Defaults.rewards(),
    val streakShields: Int = 0,
    /** Dias em que um escudo salvou a sequência. */
    val shieldDays: List<String> = emptyList(),
    val hp: Int = 100,
    val badHabits: List<BadHabit> = Defaults.badHabits(),
    val goodHabits: List<GoodHabit> = Defaults.goodHabits(),
    val fixedBlocks: List<FixedBlock> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val raid: RaidDay? = null,
    val raidWins: Int = 0,
    /** Dias de folga marcados na Agenda (yyyy-MM-dd): a Missão Diária não cobra penalidade. */
    val dayOffs: List<String> = emptyList(),
    val shopping: List<ShoppingItem> = emptyList(),
    val pendingTx: List<PendingTx> = emptyList(),
    /** Quantos registros antigos estão no arquivo histórico (fora deste arquivo principal). */
    val archivedTx: Int = 0,
    val archivedMeals: Int = 0,
    val goals: List<Goal> = emptyList(),
    /** Último dia em que cada atributo ganhou XP. */
    val statLastXp: Map<Stat, String> = emptyMap(),
    /** Até que dia o enfraquecimento já foi aplicado, por atributo. */
    val statDecayedThrough: Map<Stat, String> = emptyMap(),
    /** Água de hoje em ml (substitui os copos). */
    val waterMl: Int = 0,
    val waterGoalMl: Int = 2000,
    val injuries: List<Injury> = emptyList(),
    /** Pets: companheiros do Jogador. */
    val pets: List<Pet> = emptyList()
)


/**
 * Arquivo histórico: lançamentos com mais de 12 meses e refeições com mais de 90 dias.
 * Fica num arquivo separado para o app abrir rápido; entra no backup.
 */
@Serializable
data class Archive(
    val transactions: List<Transaction> = emptyList(),
    val meals: List<Meal> = emptyList()
)


/** Espécie do pet. */
@Serializable
enum class PetSpecies(val label: String, val icon: String) {
    GATO("Gato", "gato"), CACHORRO("Cachorro", "cachorro"), AVE("Ave", "ave"), PEIXE("Peixe", "peixe"),
    ROEDOR("Roedor", "roedor"), REPTIL("Réptil", "reptil"), OUTRO("Outro", "pata")
}

/** Vacina ou remédio de rotina do pet (vermífugo, antipulgas...). */
@Serializable
data class PetVaccine(
    val id: Long,
    val name: String,
    /** Dia em que tomou (yyyy-MM-dd). */
    val date: String,
    /** Próxima dose (yyyy-MM-dd), se tiver. */
    val nextDate: String? = null
)

/** Pet: companheiro do Jogador, com ficha, saúde e vínculo. */
@Serializable
data class Pet(
    val id: Long,
    val name: String,
    val species: PetSpecies = PetSpecies.GATO,
    val breed: String = "",
    /** "Macho" / "Fêmea" / "". */
    val sex: String = "",
    val birthDate: String = "",
    val weightKg: Double = 0.0,
    val neutered: Boolean = false,
    val microchip: String = "",
    /** Plano de saúde do pet (nome do plano). */
    val insurance: String = "",
    /** Observações do plano: carteirinha, carências, telefone... */
    val insuranceNotes: String = "",
    val vet: String = "",
    val vetPhone: String = "",
    val vaccines: List<PetVaccine> = emptyList(),
    /** Alergias, ração, remédios, manias... */
    val notes: String = "",
    /** Vínculo: sobe a cada cuidado (quest do pet) concluído. */
    val bond: Int = 0,
    /** Muda quando a foto é trocada (para recarregar). */
    val photoVersion: Long = 0
)
