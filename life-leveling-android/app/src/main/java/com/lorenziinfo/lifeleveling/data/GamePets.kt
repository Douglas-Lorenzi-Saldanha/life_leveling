package com.lorenziinfo.lifeleveling.data

// Pets: companheiros do Jogador. Ficha, foto, vacinas, plano de saúde e quests de cuidado que aumentam o vínculo.

import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Fotos dos pets ficam na pasta "pets", que entra no Backup do Google do Android. */
fun Game.petPhotoDir(): File = File(appContext.filesDir, "pets").also { it.mkdirs() }

fun Game.petPhotoFile(id: Long): File = File(petPhotoDir(), "pet_$id.jpg")

/** Foto sem estilo, para poder trocar de estilo depois sem perder qualidade. */
fun Game.petPhotoOriginalFile(id: Long): File = File(petPhotoDir(), "pet_${id}_orig.jpg")

/** Versões antigas guardavam as fotos soltas; move para a pasta "pets" (uma vez, sem perder nada). */
internal fun Game.movePetPhotos() = runCatching {
    appContext.filesDir.listFiles { f -> f.isFile && f.name.startsWith("pet_") && f.name.endsWith(".jpg") }?.forEach { f ->
        val dest = File(petPhotoDir(), f.name)
        if (!dest.exists()) f.copyTo(dest)
        f.delete()
    }
}

fun Game.savePet(p: Pet) = update { d ->
    if (p.name.isBlank()) return@update d
    val pet = p.copy(name = p.name.trim(), weightKg = p.weightKg.coerceIn(0.0, 150.0))
    if (p.id == 0L) {
        val n = pet.copy(id = nextId())
        notify("${n.name} entrou para a party! Agora é seu companheiro.")
        d.copy(pets = d.pets + n)
    } else d.copy(pets = d.pets.map { if (it.id == p.id) pet else it })
}

fun Game.deletePet(id: Long) = update { d ->
    runCatching { petPhotoFile(id).delete(); petPhotoOriginalFile(id).delete() }
    d.copy(pets = d.pets.filterNot { it.id == id }, quests = d.quests.filterNot { it.petId == id })
}

fun Game.petPhotoChanged(id: Long) = update { d ->
    d.copy(pets = d.pets.map { if (it.id == id) it.copy(photoVersion = System.currentTimeMillis()) else it })
}

/** Nível do vínculo: a cada 10 cuidados, +1. */
fun petBondLevel(p: Pet): Int = p.bond / 10 + 1

fun petBondTitle(p: Pet): String = when (petBondLevel(p)) {
    1 -> "Conhecido"; 2 -> "Colega"; 3 -> "Amigo"; 4 -> "Parceiro"; 5 -> "Fiel escudeiro"; else -> "Companheiro lendário"
}

fun Game.petAgeText(p: Pet): String {
    val b = runCatching { LocalDate.parse(p.birthDate) }.getOrNull() ?: return ""
    val months = ChronoUnit.MONTHS.between(b, LocalDate.now()).toInt()
    return when {
        months < 1 -> "menos de 1 mês"
        months < 12 -> "$months mes(es)"
        else -> "${months / 12} ano(s)" + if (months % 12 > 0) " e ${months % 12} mes(es)" else ""
    }
}

fun Game.addVaccine(petId: Long, name: String, date: String, nextDate: String?) = update { d ->
    if (name.isBlank()) return@update d
    d.copy(pets = d.pets.map {
        if (it.id == petId) it.copy(vaccines = (it.vaccines + PetVaccine(nextId(), name.trim(), date, nextDate)).sortedByDescending { v -> v.date }) else it
    })
}

fun Game.deleteVaccine(petId: Long, vaccineId: Long) = update { d ->
    d.copy(pets = d.pets.map { if (it.id == petId) it.copy(vaccines = it.vaccines.filterNot { v -> v.id == vaccineId }) else it })
}

/** Doses que vencem em até [days] dias (ou já venceram), só a mais recente de cada nome. */
fun Game.dueVaccines(p: Pet, days: Int = 30): List<Pair<PetVaccine, Int>> {
    val today = LocalDate.now()
    return p.vaccines.groupBy { it.name.lowercase() }.values.mapNotNull { list ->
        val last = list.maxByOrNull { it.date } ?: return@mapNotNull null
        val next = last.nextDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return@mapNotNull null
        val left = ChronoUnit.DAYS.between(today, next).toInt()
        if (left <= days) last to left else null
    }.sortedBy { it.second }
}

/** Modelos de cuidados: viram quests ligadas ao pet (diárias, semanais, mensais...). */
data class PetCareTemplate(val title: String, val daily: Boolean, val recur: String, val stat: Stat, val difficulty: Difficulty, val species: Set<PetSpecies>)

private val ALL = PetSpecies.entries.toSet()
private val GATO_CAO = setOf(PetSpecies.GATO, PetSpecies.CACHORRO)

val PET_CARE: List<PetCareTemplate> = listOf(
    PetCareTemplate("Dar comida", true, "", Stat.DISCIPLINA, Difficulty.E, ALL),
    PetCareTemplate("Trocar a água", true, "", Stat.DISCIPLINA, Difficulty.E, ALL - PetSpecies.PEIXE),
    PetCareTemplate("Limpar a caixa de areia", true, "", Stat.DISCIPLINA, Difficulty.E, setOf(PetSpecies.GATO)),
    PetCareTemplate("Passear", true, "", Stat.VITALIDADE, Difficulty.D, setOf(PetSpecies.CACHORRO)),
    PetCareTemplate("Brincar 15 minutos", true, "", Stat.AGILIDADE, Difficulty.E, GATO_CAO),
    PetCareTemplate("Escovar o pelo", false, "SEMANAL", Stat.DISCIPLINA, Difficulty.E, GATO_CAO),
    PetCareTemplate("Limpar a gaiola / aquário / terrário", false, "SEMANAL", Stat.DISCIPLINA, Difficulty.D, setOf(PetSpecies.AVE, PetSpecies.PEIXE, PetSpecies.ROEDOR, PetSpecies.REPTIL)),
    PetCareTemplate("Lavar o pote e o comedouro", false, "SEMANAL", Stat.DISCIPLINA, Difficulty.E, ALL),
    PetCareTemplate("Cortar as unhas", false, "MENSAL", Stat.DISCIPLINA, Difficulty.D, GATO_CAO),
    PetCareTemplate("Antipulgas", false, "MENSAL", Stat.DISCIPLINA, Difficulty.D, GATO_CAO),
    PetCareTemplate("Vermífugo", false, "MENSAL", Stat.DISCIPLINA, Difficulty.D, GATO_CAO),
    PetCareTemplate("Banho", false, "MENSAL", Stat.DISCIPLINA, Difficulty.C, setOf(PetSpecies.CACHORRO)),
    PetCareTemplate("Comprar ração", false, "MENSAL", Stat.DISCIPLINA, Difficulty.E, GATO_CAO),
    PetCareTemplate("Comprar areia", false, "MENSAL", Stat.DISCIPLINA, Difficulty.E, setOf(PetSpecies.GATO)),
    PetCareTemplate("Consulta no veterinário (check-up)", false, "ANUAL", Stat.DISCIPLINA, Difficulty.B, ALL),
    PetCareTemplate("Vacina anual (V4/V5, V8/V10, antirrábica)", false, "ANUAL", Stat.DISCIPLINA, Difficulty.B, GATO_CAO)
)

fun petCareFor(s: PetSpecies) = PET_CARE.filter { s in it.species }

/** Cria as quests de cuidado escolhidas para o pet. */
fun Game.addPetCare(pet: Pet, items: List<PetCareTemplate>) {
    items.forEach { t ->
        addQuest("${t.title} (${pet.name})", t.stat, t.difficulty, t.daily, recur = t.recur, petId = pet.id)
    }
    if (items.isNotEmpty()) notify("${items.size} cuidado(s) de ${pet.name} viraram quests. Cada um feito aumenta o vínculo.")
}
