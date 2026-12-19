package com.lorenziinfo.lifeleveling.data

/** Conteúdo inicial do jogo. Tudo pode ser editado dentro do app. */
object Defaults {

    fun quests(): List<Quest> = listOf(
        Quest(1, "Lavar a louça do dia", Stat.DISCIPLINA, Difficulty.D, daily = true),
        Quest(2, "30 min de estudo", Stat.INTELIGENCIA, Difficulty.D, daily = true),
        Quest(3, "Treino ou 20 min de exercício", Stat.VITALIDADE, Difficulty.D, daily = true)
    )

    /** Quests de penalidade, sorteadas quando a Missão Diária falha. */
    val penalties = listOf(
        "PENALIDADE: 2 blocos de limpeza (50 min)",
        "PENALIDADE: lavar toda a louça e tirar todo o lixo da casa",
        "PENALIDADE: 100 flexões ao longo do dia",
        "PENALIDADE: 1 bloco de limpeza + 1 bloco de estudo"
    )

    val rooms = listOf("Cozinha", "Banheiro", "Quarto", "Sala", "Área de serviço")

    fun cleanTasks(): List<CleanTask> {
        var id = 100L
        fun t(room: String, title: String, every: Int) = CleanTask(id++, room, title, every)
        return listOf(
            t("Cozinha", "Lavar a louça", 1),
            t("Cozinha", "Limpar pia e bancada", 2),
            t("Cozinha", "Limpar o fogão", 7),
            t("Cozinha", "Tirar o lixo", 2),
            t("Cozinha", "Limpar a geladeira (jogar fora o vencido)", 30),
            t("Banheiro", "Limpar vaso, pia e box", 7),
            t("Banheiro", "Trocar a toalha", 7),
            t("Banheiro", "Tirar o lixo do banheiro", 3),
            t("Quarto", "Arrumar a cama", 1),
            t("Quarto", "Guardar roupas", 3),
            t("Quarto", "Trocar a roupa de cama", 14),
            t("Quarto", "Limpar embaixo da cama", 30),
            t("Sala", "Recolher objetos fora do lugar", 2),
            t("Sala", "Tirar o pó dos móveis", 7),
            t("Sala", "Organizar a mesa do computador", 7),
            t("Área de serviço", "Lavar uma máquina de roupa", 4),
            t("Área de serviço", "Varrer e passar pano no chão da casa", 7),
            t("Área de serviço", "Limpar as janelas", 30)
        )
    }

    /** A Dungeon "Resgate": o plano para tirar o apartamento do caos, na ordem certa. */
    fun dungeon(): List<DungeonStep> = listOf(
        DungeonStep(1, "Lixo", "Passe em todos os cômodos com um saco grande recolhendo SÓ lixo. Não arrume nada ainda.", 1),
        DungeonStep(2, "Louça", "Lave toda a louça e deixe secando no escorredor.", 2),
        DungeonStep(3, "Roupas", "Junte toda a roupa espalhada num cesto e coloque uma máquina pra lavar.", 1),
        DungeonStep(4, "Banheiro", "Produto no vaso, pia e box. Espere agir, esfregue e enxágue. Troque a toalha.", 2),
        DungeonStep(5, "Cozinha", "Fogão, pia e bancada. Jogue fora o que estragou na geladeira.", 2),
        DungeonStep(6, "Superfícies", "Pano úmido em mesas, móveis e prateleiras. Sempre de cima pra baixo.", 1),
        DungeonStep(7, "Chão (Chefe da Dungeon)", "Varra ou aspire tudo e depois passe pano. O chão é sempre por último.", 1)
    )

    val exercises = listOf("Supino", "Agachamento", "Levantamento terra", "Rosca direta", "Desenvolvimento", "Remada")
}
