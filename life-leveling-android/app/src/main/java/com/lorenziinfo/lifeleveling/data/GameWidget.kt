package com.lorenziinfo.lifeleveling.data

/** O que o widget lista: a Missão Diária e, quando ela acaba, as outras quests. */
data class WidgetQuests(val title: String, val quests: List<Quest>, val dailyCleared: Boolean)

/**
 * Penalidades vêm primeiro. Enquanto falta alguma diária, lista a Missão Diária (o que falta em cima).
 * Com a Missão Diária concluída (ou sem diárias hoje), lista as outras quests pendentes.
 */
fun Game.widgetQuests(d: GameData = data): WidgetQuests {
    val penalties = d.quests.filter { it.penalty && !isDone(it) }
    val daily = dailyToday(d)
    val done = daily.count { isDone(it) }
    val cleared = daily.isNotEmpty() && done == daily.size
    if (daily.isNotEmpty() && !cleared) {
        return WidgetQuests("MISSÃO DIÁRIA $done/${daily.size}", penalties + daily.sortedBy { isDone(it) }, false)
    }
    val others = d.quests
        .filter { !it.daily && !it.penalty && !isDone(it) && !isScheduled(it) }
        .sortedBy { it.dueDate ?: "9999" }
    return WidgetQuests(if (cleared && others.isEmpty() && penalties.isEmpty()) "MISSÃO DIÁRIA $done/${daily.size}" else "QUESTS (${penalties.size + others.size})", penalties + others, cleared)
}

/** Marca uma quest pelo widget. Ignora toque repetido numa lista antiga (quest já feita ou que já foi para a próxima data). */
fun Game.completeFromWidget(id: Long) {
    val q = data.quests.find { it.id == id } ?: return
    if (isDone(q) || isScheduled(q)) return
    if (q.daily && !activeOn(q)) return
    completeQuest(id)
}
