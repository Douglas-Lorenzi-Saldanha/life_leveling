package com.lorenziinfo.lifeleveling.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.lorenziinfo.lifeleveling.timer.Feedback
import com.lorenziinfo.lifeleveling.timer.Reminder
import com.lorenziinfo.lifeleveling.timer.Sfx
import com.lorenziinfo.lifeleveling.timer.TimerAlarm
import com.lorenziinfo.lifeleveling.timer.TimerService
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * O "Sistema": guarda todo o estado do jogo, aplica as regras e salva no celular.
 * As telas só leem [data] e chamam as funções daqui.
 */

// Parte do Game separada por módulo (extensões: chamadas como Game.funcao()).

// ---------------------------------------------------------------- estudos

fun Game.studyXp(minutes: Int, questions: Int): Int = minutes.coerceIn(5, 120) + questions.coerceIn(0, 100) * 2

fun Game.addSubject(name: String) = update { d ->
    val n = name.trim()
    if (n.isEmpty() || d.subjects.any { it.equals(n, ignoreCase = true) }) d else d.copy(subjects = d.subjects + n)
}

fun Game.deleteSubject(name: String) = update { d -> d.copy(subjects = d.subjects - name) }

fun Game.logStudy(subject: String, minutes: Int, questions: Int) = act("estudo") { d0 ->
    val s = StudySession(nextId(), today(), subject, minutes, questions)
    val d = d0.copy(studySessions = listOf(s) + d0.studySessions)
    val extra = if (questions > 0) ", $questions questões" else ""
    gainXp(d, studyXp(minutes, questions), Stat.INTELIGENCIA, "Estudo: $subject ($minutes min$extra)")
}

fun Game.deleteStudy(id: Long) = update { d -> d.copy(studySessions = d.studySessions.filterNot { it.id == id }) }

fun Game.addExam(subject: String, title: String, date: String) = update { d ->
    if (title.isBlank()) d else d.copy(exams = (d.exams + Exam(nextId(), subject, title.trim(), date)).sortedBy { it.date })
}

fun Game.completeExam(id: Long) = act("prova") { d0 ->
    val e = d0.exams.find { it.id == id } ?: return@act d0
    if (e.done) return@act d0
    val d = d0.copy(exams = d0.exams.map { if (it.id == id) it.copy(done = true) else it })
    gainXp(d, 50, Stat.INTELIGENCIA, "Prova/entrega concluída: ${e.title}")
}

fun Game.deleteExam(id: Long) = update { d -> d.copy(exams = d.exams.filterNot { it.id == id }) }

fun Game.daysUntil(iso: String): Long =
    runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(iso)) }.getOrDefault(0)

// ------------------------------------------------------------- inventário

fun Game.saveItem(item: Item) = act("item") { d0 ->
    if (item.name.isBlank()) return@act d0
    val exists = d0.items.any { it.id == item.id }
    if (exists) {
        d0.copy(items = d0.items.map { if (it.id == item.id) item else it })
    } else {
        val newItem = item.copy(id = nextId(), addedAt = today())
        val d = d0.copy(items = listOf(newItem) + d0.items)
        val addedToday = d0.items.count { it.addedAt == today() }
        if (addedToday < 10) gainXp(d, 3, Stat.DISCIPLINA, "Item catalogado: ${item.name.trim()}")
        else addLog(d, "Item catalogado: ${item.name.trim()}")
    }
}

fun Game.deleteItem(id: Long) = update { d -> d.copy(items = d.items.filterNot { it.id == id }) }

// ---- validade dos alimentos

/** Dias até vencer (negativo = vencido há X dias). null = sem validade. */
fun Game.daysToExpiry(item: Item): Long? =
    item.expiry?.let { runCatching { ChronoUnit.DAYS.between(LocalDate.now(), LocalDate.parse(it)) }.getOrNull() }

fun Game.isExpired(item: Item): Boolean = (daysToExpiry(item) ?: 1) < 0

/** Itens vencidos ou que vencem nos próximos [days] dias. */
fun Game.expiringItems(days: Int = 3): List<Item> =
    data.items.filter { (daysToExpiry(it) ?: Long.MAX_VALUE) <= days }.sortedBy { daysToExpiry(it) }

/** Jogar fora: tira o item do inventário e registra no histórico. */
fun Game.discardItem(id: Long) = act("jogar fora") { d ->
    val item = d.items.find { it.id == id } ?: return@act d
    val why = if (isExpired(item)) " (vencido)" else ""
    notify("${item.name} foi para o lixo.$why")
    addLog(d.copy(items = d.items.filterNot { it.id == id }), "Jogado fora: ${item.name}$why")
}

/** Consumiu uma unidade: diminui a quantidade (some do inventário ao chegar a zero). */
fun Game.consumeItem(id: Long) = act("consumir") { d -> useItem(d, id) }

/**
 * Usa 1 unidade do item. Alimento que acaba vai sozinho para a lista de compras.
 * Usado também pela refeição da Dieta que pega itens da despensa.
 */
internal fun Game.useItem(d: GameData, id: Long): GameData {
    val item = d.items.find { it.id == id } ?: return d
    val items = if (item.quantity > 1) d.items.map { if (it.id == id) it.copy(quantity = it.quantity - 1) else it }
    else d.items.filterNot { it.id == id }
    var out = addLog(d.copy(items = items), "Consumido: ${item.name}")
    if (item.quantity <= 1 && item.category == ItemCategory.ALIMENTOS && out.shopping.none { it.name.equals(item.name, ignoreCase = true) }) {
        out = out.copy(shopping = out.shopping + ShoppingItem(nextId(), item.name, item.category, 1, addedAt = today()))
        notify("Acabou ${item.name}: foi para a lista de compras.")
    }
    return out
}

// ------------------------------------------------------------- lista de compras

fun Game.saveShopping(s: ShoppingItem) = update { d ->
    if (s.name.isBlank()) return@update d
    val c = s.copy(name = s.name.trim(), quantity = s.quantity.coerceIn(1, 999), notes = s.notes.trim())
    if (d.shopping.any { it.id == s.id }) d.copy(shopping = d.shopping.map { if (it.id == s.id) c else it })
    else d.copy(shopping = d.shopping + c.copy(id = nextId(), addedAt = today()))
}

fun Game.deleteShopping(id: Long) = update { d -> d.copy(shopping = d.shopping.filterNot { it.id == id }) }

/** Põe um item do inventário na lista de compras (se ainda não estiver). */
fun Game.addToShopping(item: Item) = update { d ->
    if (d.shopping.any { it.name.equals(item.name, ignoreCase = true) }) {
        notify("${item.name} já está na lista de compras.")
        d
    } else {
        notify("🛒 ${item.name} foi para a lista de compras.")
        d.copy(shopping = d.shopping + ShoppingItem(nextId(), item.name, item.category, 1, addedAt = today()))
    }
}

/**
 * Comprou: sai da lista e entra no inventário. Se já existe um item com o mesmo nome e categoria,
 * soma a quantidade (e atualiza a validade, se informada).
 */
fun Game.buyShopping(id: Long, expiry: String? = null) = act("compra") { d0 ->
    val s = d0.shopping.find { it.id == id } ?: return@act d0
    val same = d0.items.find { it.name.equals(s.name, ignoreCase = true) && it.category == s.category }
    val items = if (same != null) d0.items.map { if (it.id == same.id) it.copy(quantity = it.quantity + s.quantity, expiry = expiry ?: it.expiry) else it }
    else listOf(Item(nextId(), s.name, s.category, s.quantity, notes = s.notes, addedAt = today(), expiry = expiry)) + d0.items
    notify("🛒 ${s.name} foi para o inventário.")
    addLog(d0.copy(items = items, shopping = d0.shopping.filterNot { it.id == id }), "Comprado: ${s.name} (${s.quantity})")
}

/** Alimentos do inventário que dá para usar numa refeição. */
fun Game.pantry(d: GameData = data): List<Item> =
    d.items.filter { it.category == ItemCategory.ALIMENTOS && it.quantity > 0 && !isExpired(it) }.sortedBy { it.name.lowercase() }
