package com.lorenziinfo.lifeleveling.data

/**
 * Conquistas: cada uma dá +50 XP e libera um título que pode ser equipado no Status.
 * [progress] devolve (atual, alvo) para mostrar quanto falta.
 */
class Achievement(
    val id: String,
    val name: String,
    val description: String,
    val title: String,
    val progress: (GameData) -> Pair<Int, Int>
) {
    fun done(d: GameData): Boolean = progress(d).let { it.first >= it.second }
}

object Achievements {
    private fun flag(b: Boolean) = (if (b) 1 else 0) to 1

    val all = listOf(
        Achievement("despertar", "Despertar", "Aceitar o chamado do Sistema", "Jogador") { flag(it.settings.onboarded) },
        Achievement("primeira_quest", "Primeiro passo", "Concluir a primeira quest", "Iniciante") { d ->
            flag(d.quests.any { it.lastDone != null })
        },
        Achievement("streak7", "Uma semana firme", "7 dias seguidos de Missão Diária", "Persistente") { (it.player.bestStreak) to 7 },
        Achievement("streak30", "Um mês sem falhar", "30 dias seguidos de Missão Diária", "Inabalável") { it.player.bestStreak to 30 },
        Achievement("streak100", "Cem dias", "100 dias seguidos de Missão Diária", "Lenda da Rotina") { it.player.bestStreak to 100 },
        Achievement("dungeon", "Dungeon limpa", "Concluir a Dungeon Resgate", "Purificador") { it.dungeonClears to 1 },
        Achievement("nivel10", "Rank D", "Chegar ao nível 10", "Caçador Rank D") { it.player.level.coerceAtLeast(if (it.player.prestige > 0) 100 else 0) to 10 },
        Achievement("nivel50", "Rank A", "Chegar ao nível 50", "Caçador Rank A") { it.player.level.coerceAtLeast(if (it.player.prestige > 0) 100 else 0) to 50 },
        Achievement("prestigio", "Renascido", "Fazer o primeiro Prestígio", "Monarca Renascido") { it.player.prestige to 1 },
        Achievement("treino1", "Primeiro treino", "Registrar um treino", "Guerreiro") { it.workouts.size to 1 },
        Achievement("treino50", "Cinquenta treinos", "Registrar 50 treinos", "Máquina") { it.workouts.size to 50 },
        Achievement("estudo10h", "Dez horas de estudo", "Somar 600 minutos de estudo", "Estudioso") { d ->
            d.studySessions.sumOf { it.minutes } to 600
        },
        Achievement("poupador", "Guardião do Gold", "Guardar dinheiro numa caixinha", "Poupador") { d ->
            flag(d.transactions.any { t -> t.transferTo != null && d.wallets.find { it.id == t.transferTo }?.kind == WalletKind.CAIXINHA })
        },
        Achievement("quitador", "Chefe derrotado", "Quitar um parcelamento", "Livre de Dívidas") { d ->
            flag(d.bills.any { it.kind == BillKind.PARCELADA && it.paidMonths.size >= it.installments })
        },
        Achievement("asceta", "Sete dias sem supérfluo", "7 dias seguidos sem gasto supérfluo", "Asceta") { it.noSpendStreak to 7 },
        Achievement("jejum", "Disciplina de ferro", "Completar um jejum", "Mestre do Jejum") { d ->
            flag(d.fasts.any { f -> f.end != null && (f.end - f.start) >= f.targetHours * 3_600_000L })
        },
        Achievement("passos", "Andarilho", "Bater a meta de passos do relógio", "Andarilho") { flag(it.stepsRewardDate.isNotEmpty()) },
        Achievement("colecionador", "Inventário cheio", "Catalogar 20 itens", "Colecionador") { it.items.size to 20 },
        Achievement("transformado", "Transformação", "Alcançar a meta de peso", "Transformado") { d ->
            val last = d.weights.lastOrNull()?.kg
            flag(d.weightGoal > 0 && last != null && last <= d.weightGoal)
        }
    )

    fun byId(id: String) = all.find { it.id == id }
}
