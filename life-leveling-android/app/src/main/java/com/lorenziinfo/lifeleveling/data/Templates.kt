package com.lorenziinfo.lifeleveling.data

/**
 * Modelos prontos ("prefabs") de quests e objetivos.
 * O jogador toca e adiciona; depois pode editar à vontade.
 */
object Templates {

    data class QuestTemplate(
        val title: String,
        val stat: Stat,
        val difficulty: Difficulty,
        val daily: Boolean,
        val times: Int = 1
    )

    data class GoalTemplate(
        val title: String,
        val stat: Stat,
        val target: Double,
        val unit: String
    )

    data class Category<T>(val name: String, val icon: String, val items: List<T>)

    val quests: List<Category<QuestTemplate>> = listOf(
        Category("Saúde", "💧", listOf(
            QuestTemplate("Encher a garrafa de água", Stat.VITALIDADE, Difficulty.E, daily = true, times = 4),
            QuestTemplate("Dormir antes da meia-noite", Stat.VITALIDADE, Difficulty.D, daily = true),
            QuestTemplate("Comer uma fruta", Stat.VITALIDADE, Difficulty.E, daily = true, times = 2),
            QuestTemplate("Caminhar 20 minutos", Stat.VITALIDADE, Difficulty.D, daily = true),
            QuestTemplate("Alongar 10 minutos", Stat.AGILIDADE, Difficulty.E, daily = true),
            QuestTemplate("Tomar sol 15 minutos", Stat.VITALIDADE, Difficulty.E, daily = false),
            QuestTemplate("Marcar consulta/exame de rotina", Stat.VITALIDADE, Difficulty.C, daily = false)
        )),
        Category("Treino", "💪", listOf(
            QuestTemplate("Flexões", Stat.FORCA, Difficulty.E, daily = true, times = 3),
            QuestTemplate("Abdominais", Stat.FORCA, Difficulty.E, daily = true, times = 3),
            QuestTemplate("Agachamentos", Stat.FORCA, Difficulty.E, daily = true, times = 3),
            QuestTemplate("Treino de muay thai", Stat.AGILIDADE, Difficulty.B, daily = false),
            QuestTemplate("Pular corda 10 minutos", Stat.AGILIDADE, Difficulty.D, daily = false),
            QuestTemplate("Treino de academia", Stat.FORCA, Difficulty.C, daily = false)
        )),
        Category("Casa", "🏠", listOf(
            QuestTemplate("Lavar a louça", Stat.DISCIPLINA, Difficulty.E, daily = true),
            QuestTemplate("Arrumar a cama", Stat.DISCIPLINA, Difficulty.E, daily = true),
            QuestTemplate("Tirar o lixo", Stat.DISCIPLINA, Difficulty.E, daily = false),
            QuestTemplate("Lavar uma máquina de roupa", Stat.DISCIPLINA, Difficulty.D, daily = false),
            QuestTemplate("Organizar uma gaveta", Stat.DISCIPLINA, Difficulty.D, daily = false),
            QuestTemplate("Preparar as marmitas da semana", Stat.DISCIPLINA, Difficulty.B, daily = false),
            QuestTemplate("Fazer a lista do mercado", Stat.INTELIGENCIA, Difficulty.E, daily = false)
        )),
        Category("Estudos", "📚", listOf(
            QuestTemplate("Estudar 25 minutos (1 bloco)", Stat.INTELIGENCIA, Difficulty.D, daily = true),
            QuestTemplate("Ler 10 páginas", Stat.INTELIGENCIA, Difficulty.D, daily = true),
            QuestTemplate("Revisar a matéria da faculdade", Stat.INTELIGENCIA, Difficulty.C, daily = false),
            QuestTemplate("Praticar um idioma 15 minutos", Stat.INTELIGENCIA, Difficulty.D, daily = true),
            QuestTemplate("Entregar um trabalho/atividade", Stat.INTELIGENCIA, Difficulty.B, daily = false),
            QuestTemplate("Assistir uma aula do curso", Stat.INTELIGENCIA, Difficulty.D, daily = false)
        )),
        Category("Finanças", "🪙", listOf(
            QuestTemplate("Registrar os gastos do dia", Stat.DISCIPLINA, Difficulty.E, daily = true),
            QuestTemplate("Conferir o extrato do banco", Stat.INTELIGENCIA, Difficulty.D, daily = false),
            QuestTemplate("Guardar dinheiro na caixinha", Stat.DISCIPLINA, Difficulty.C, daily = false),
            QuestTemplate("Cancelar uma assinatura que não uso", Stat.DISCIPLINA, Difficulty.C, daily = false),
            QuestTemplate("Negociar uma dívida", Stat.DISCIPLINA, Difficulty.A, daily = false)
        )),
        Category("Mente e rotina", "🧠", listOf(
            QuestTemplate("Planejar o dia seguinte", Stat.DISCIPLINA, Difficulty.E, daily = true),
            QuestTemplate("Meditar 5 minutos", Stat.DISCIPLINA, Difficulty.E, daily = true),
            QuestTemplate("1 hora sem celular", Stat.DISCIPLINA, Difficulty.D, daily = false),
            QuestTemplate("Escrever 3 coisas boas do dia", Stat.DISCIPLINA, Difficulty.E, daily = true),
            QuestTemplate("Responder mensagens pendentes", Stat.DISCIPLINA, Difficulty.E, daily = false)
        )),
        Category("Criação", "🎬", listOf(
            QuestTemplate("Gravar um vídeo", Stat.INTELIGENCIA, Difficulty.B, daily = false),
            QuestTemplate("Editar um vídeo", Stat.INTELIGENCIA, Difficulty.B, daily = false),
            QuestTemplate("Escrever o roteiro de um vídeo", Stat.INTELIGENCIA, Difficulty.C, daily = false),
            QuestTemplate("Publicar um vídeo", Stat.DISCIPLINA, Difficulty.C, daily = false)
        ))
    )

    val goals: List<Category<GoalTemplate>> = listOf(
        Category("Corpo", "💪", listOf(
            GoalTemplate("Perder 10 kg", Stat.VITALIDADE, 10.0, "kg"),
            GoalTemplate("Treinar 100 vezes", Stat.FORCA, 100.0, "treinos"),
            GoalTemplate("Correr 5 km sem parar", Stat.VITALIDADE, 5.0, "km"),
            GoalTemplate("Fazer 50 flexões seguidas", Stat.FORCA, 50.0, "flexões"),
            GoalTemplate("Graduar no muay thai", Stat.AGILIDADE, 1.0, "graduação")
        )),
        Category("Dinheiro", "🪙", listOf(
            GoalTemplate("Montar reserva de emergência", Stat.DISCIPLINA, 5000.0, "R$"),
            GoalTemplate("Quitar todas as dívidas", Stat.DISCIPLINA, 100.0, "%"),
            GoalTemplate("Juntar para um celular novo", Stat.DISCIPLINA, 2000.0, "R$")
        )),
        Category("Mente", "📚", listOf(
            GoalTemplate("Ler 12 livros", Stat.INTELIGENCIA, 12.0, "livros"),
            GoalTemplate("Estudar 100 horas", Stat.INTELIGENCIA, 100.0, "horas"),
            GoalTemplate("Aprender 500 palavras de um idioma", Stat.INTELIGENCIA, 500.0, "palavras"),
            GoalTemplate("Concluir um curso", Stat.INTELIGENCIA, 100.0, "%")
        )),
        Category("Vida", "🏠", listOf(
            GoalTemplate("Casa limpa 4 semanas seguidas", Stat.DISCIPLINA, 4.0, "semanas"),
            GoalTemplate("Missão Diária 30 dias seguidos", Stat.DISCIPLINA, 30.0, "dias"),
            GoalTemplate("Publicar 20 vídeos", Stat.INTELIGENCIA, 20.0, "vídeos")
        ))
    )
}
