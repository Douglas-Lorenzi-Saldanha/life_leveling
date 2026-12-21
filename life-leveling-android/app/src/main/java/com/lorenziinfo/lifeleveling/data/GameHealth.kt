package com.lorenziinfo.lifeleveling.data

// Saúde: tipos de dieta, condições (diabetes etc.), avisos e lesões.
// O app NÃO substitui médico, nutricionista ou fisioterapeuta: as regras aqui são
// travas de segurança e orientações gerais, sempre indicando procurar um profissional.

import java.time.LocalDate

fun Game.hasCondition(c: HealthCondition, d: GameData = data) = c in d.dietProfile.conditions
fun Game.hasDiabetes(d: GameData = data) = d.dietProfile.conditions.any {
    it == HealthCondition.DIABETES_1 || it == HealthCondition.DIABETES_2 || it == HealthCondition.PRE_DIABETES
}

/** Quando o jejum fica bloqueado no app (motivo), ou null. */
fun Game.fastingBlockReason(d: GameData = data): String? {
    val c = d.dietProfile.conditions
    val age = age(d.dietProfile)
    return when {
        HealthCondition.GESTANTE in c -> "Jejum não é indicado na gestação. Converse com quem faz seu pré-natal."
        HealthCondition.LACTANTE in c -> "Jejum não é indicado amamentando. Converse com seu médico ou nutricionista."
        HealthCondition.TRANSTORNO_ALIMENTAR in c -> "Com histórico de transtorno alimentar, o jejum fica desligado no app. Converse com seu médico ou terapeuta."
        age != null && age < 18 -> "Jejum não é indicado para menores de 18 anos."
        else -> null
    }
}

/** Condições em que o jejum só deve ser feito com liberação médica. */
fun Game.fastingNeedsDoctor(d: GameData = data): Boolean =
    d.dietProfile.conditions.any { it == HealthCondition.DIABETES_1 || it == HealthCondition.DIABETES_2 || it == HealthCondition.DOENCA_RENAL }

/** Sem déficit calórico nessas situações: a meta vira "manter". */
fun Game.deficitBlocked(d: GameData = data): Boolean =
    d.dietProfile.conditions.any { it == HealthCondition.GESTANTE || it == HealthCondition.LACTANTE || it == HealthCondition.TRANSTORNO_ALIMENTAR }

fun Game.carbsToday(d: GameData = data): Int = d.meals.filter { it.date == today() }.sumOf { it.carbs }

/** Mostrar o campo de carboidratos (diabetes ou low carb). */
fun Game.tracksCarbs(d: GameData = data): Boolean = hasDiabetes(d) || d.dietProfile.style == DietStyle.LOW_CARB

/** Aviso geral, sempre visível na Dieta. */
const val HEALTH_DISCLAIMER =
    "O Life Leveling não substitui médico ou nutricionista. Antes de começar uma dieta restritiva ou jejum, " +
        "procure um profissional de saúde, principalmente se você tem alguma condição, usa remédios contínuos, está gestante ou amamentando."

/** Sinais para interromper o jejum na hora. */
const val FAST_STOP_SIGNS =
    "Pare o jejum e coma se sentir tontura, tremor, suor frio, fraqueza forte, confusão, palpitação ou visão turva. " +
        "Se os sintomas não passarem, procure atendimento."

/** Orientações gerais pela condição e pelo tipo de alimentação. Sempre com indicação de profissional. */
fun Game.healthTips(d: GameData = data): List<Pair<String, String>> {
    val p = d.dietProfile
    val tips = mutableListOf<Pair<String, String>>()
    val c = p.conditions
    if (hasDiabetes(d)) tips += "Diabetes" to
        "Prefira carboidratos integrais e com fibras, divididos ao longo do dia e junto com proteína. Registre os carboidratos das refeições. " +
        "Siga as metas de glicemia e os horários de remédio do seu médico. Jejum só com liberação médica: há risco de hipoglicemia, principalmente com insulina."
    if (HealthCondition.HIPERTENSAO in c) tips += "Pressão alta" to
        "Menos sal e ultraprocessados (embutidos, salgadinhos, temperos prontos, miojo). Mais frutas, verduras e legumes. Acompanhe a pressão com seu médico."
    if (HealthCondition.COLESTEROL in c) tips += "Colesterol" to
        "Menos frituras e gordura de carne processada. Mais fibras (aveia, feijão, frutas), peixes e azeite. Os exames dizem se está funcionando."
    if (HealthCondition.DOENCA_RENAL in c) tips += "Rins" to
        "Proteína, sal, potássio e líquidos podem precisar de limite. Por isso a meta de proteína fica desligada. Siga o nefrologista e o nutricionista."
    if (HealthCondition.GESTANTE in c || HealthCondition.LACTANTE in c) tips += "Gestação / amamentação" to
        "Nada de dieta restritiva ou jejum: o app não calcula déficit de calorias. Coma comida de verdade e siga o acompanhamento médico."
    if (HealthCondition.CELIACO in c) tips += "Doença celíaca" to
        "Zero glúten (trigo, cevada, centeio e derivados). Cuidado com contaminação na cozinha e confira sempre o rótulo."
    if (HealthCondition.INTOLERANCIA_LACTOSE in c) tips += "Lactose" to
        "Prefira versões sem lactose. Fique de olho no cálcio (vegetais verde-escuros, bebidas vegetais enriquecidas)."
    if (HealthCondition.TRANSTORNO_ALIMENTAR in c) tips += "Cuidado com você" to
        "O jejum e a meta de déficit ficam desligados. Se contar calorias ou se pesar te fizer mal, pare e converse com seu médico ou terapeuta."
    when (p.style) {
        DietStyle.LOW_CARB -> tips += "Low carb" to "Menos pães, massas e açúcar; mais proteína, vegetais e gorduras boas. Quem tem diabetes e usa remédio deve ajustar isso com o médico."
        DietStyle.VEGETARIANA -> tips += "Vegetariana" to "Combine leguminosas (feijão, lentilha, grão-de-bico) com cereais, e inclua ovos e laticínios para bater a proteína. Vale checar ferro e B12."
        DietStyle.VEGANA -> tips += "Vegana" to "Leguminosas, tofu e grãos em todas as refeições. A vitamina B12 precisa de suplemento: combine com um profissional."
        DietStyle.MEDITERRANEA -> tips += "Mediterrânea" to "Base de vegetais, frutas, grãos integrais, leguminosas, peixe e azeite; pouca carne vermelha e ultraprocessados."
        DietStyle.SEM_GLUTEN -> tips += "Sem glúten" to "Arroz, batata, mandioca, milho e aveia certificada. Confira rótulos: \"contém glúten\" é obrigatório na embalagem."
        DietStyle.SEM_LACTOSE -> tips += "Sem lactose" to "Laticínios sem lactose ou bebidas vegetais enriquecidas com cálcio."
        DietStyle.EQUILIBRADA -> {}
    }
    return tips
}

// ------------------------------------------------------------- lesões

fun Game.activeInjuries(d: GameData = data): List<Injury> = d.injuries.filter { it.healedOn == null }

/** Músculos que pedem cuidado por causa de lesões ativas. */
fun Game.injuredMuscles(d: GameData = data): Set<Muscle> =
    activeInjuries(d).flatMap { i -> i.area.muscles + listOfNotNull(i.muscle) }.toSet()

/** Lesões ativas que um exercício pode afetar. */
fun Game.injuriesFor(e: Exercise, d: GameData = data): List<Injury> =
    activeInjuries(d).filter { i -> (i.area.muscles + listOfNotNull(i.muscle)).any { it in e.muscles } }

fun Game.injuryLabel(i: Injury): String =
    (if (i.area == BodyArea.MUSCULO) i.muscle?.label ?: i.area.label else i.area.label) + if (i.side.isNotBlank()) " (${i.side.lowercase()})" else ""

fun Game.addInjury(area: BodyArea, muscle: Muscle?, side: String, note: String) = update { d ->
    if (area == BodyArea.MUSCULO && muscle == null) return@update d
    val i = Injury(nextId(), area, muscle, side, note.trim(), LocalDate.now().toString())
    notify("Lesão registrada: ${injuryLabel(i)}. Os treinos que usam essa região vão mostrar um aviso.")
    d.copy(injuries = d.injuries + i)
}

fun Game.healInjury(id: Long) = act("lesão") { d ->
    d.copy(injuries = d.injuries.map { if (it.id == id) it.copy(healedOn = today()) else it })
}

fun Game.deleteInjury(id: Long) = update { d -> d.copy(injuries = d.injuries.filterNot { it.id == id }) }

const val INJURY_ALERT =
    "Dor forte, inchaço, estalo com dor, formigamento ou dor que piora com o treino: pare e procure um ortopedista ou fisioterapeuta. " +
        "O aviso do app só lembra de ter cuidado, não diz o que é seguro fazer."
