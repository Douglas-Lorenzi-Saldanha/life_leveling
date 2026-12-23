package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Difficulty
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Item
import com.lorenziinfo.lifeleveling.data.ItemCategory
import com.lorenziinfo.lifeleveling.data.Stat
import com.lorenziinfo.lifeleveling.data.Templates
import com.lorenziinfo.lifeleveling.data.Wallet
import com.lorenziinfo.lifeleveling.data.WalletKind
import com.lorenziinfo.lifeleveling.data.WorkoutPlan
import com.lorenziinfo.lifeleveling.data.addSubject
import com.lorenziinfo.lifeleveling.data.saveItem
import com.lorenziinfo.lifeleveling.data.saveWallet

/**
 * Configuração rápida: em vez de preencher tudo à mão, a pessoa marca o que faz parte da vida dela
 * e o app cria tudo de uma vez (quests, tarefas, treinos, contas, matérias, itens).
 */
enum class QuickSection(val title: String) {
    QUESTS("Quests"), LIMPEZA("Limpeza"), TREINO("Treino"), FINANCAS("Finanças"),
    DIETA("Dieta"), ESTUDOS("Estudos"), INVENTARIO("Inventário")
}

/** Uma opção marcável da configuração rápida. */
class QuickItem(val group: String, val label: String, val detail: String, val checked: Boolean, val apply: () -> Unit)

private fun quest(group: String, title: String, stat: Stat, diff: Difficulty, daily: Boolean, recur: String = "", times: Int = 1, checked: Boolean = false) =
    QuickItem(group, title, if (daily) "todo dia" else Game.recurLabel(recur).ifEmpty { "uma vez" }, checked) {
        Game.addQuest(title, stat, diff, daily, times, recur = recur)
    }

private fun quickItems(s: QuickSection): List<QuickItem> {
    val d = Game.data
    val questTitles = d.quests.map { it.title.lowercase() }.toSet()
    fun newQuest(q: QuickItem) = q.label.lowercase() !in questTitles
    return when (s) {
        QuickSection.QUESTS -> Templates.quests.flatMap { c ->
            c.items.map { t ->
                QuickItem(c.name, t.title, (if (t.daily) "diária" else "única") + if (t.times > 1) " · ${t.times}x" else "", false) {
                    Game.addQuest(t.title, t.stat, t.difficulty, t.daily, t.times)
                }
            }
        }.filter(::newQuest)

        QuickSection.LIMPEZA -> {
            val have = d.cleanTasks.map { it.room.lowercase() to it.title.lowercase() }.toSet()
            Templates.cleaning.flatMap { c ->
                c.items.filter { (it.room.lowercase() to it.title.lowercase()) !in have }.map { t ->
                    QuickItem(c.name, t.title, if (t.everyDays == 1) "todo dia" else "a cada ${t.everyDays} dias", false) {
                        Game.addCleanTask(t.room, t.title, t.everyDays)
                    }
                }
            }
        }

        QuickSection.TREINO -> {
            val have = d.plans.map { it.name.lowercase() }.toSet()
            Templates.activities.flatMap { c ->
                c.items.filter { it.name.lowercase() !in have }.map { t ->
                    QuickItem(c.name, t.name, t.place.label, false) { Game.savePlan(WorkoutPlan(0, t.name, t.place, t.exercises, t.split)) }
                }
            }
        }

        QuickSection.FINANCAS -> {
            val have = d.wallets.map { it.name.lowercase() }.toSet()
            listOf(
                Triple("Conta do banco", WalletKind.BANCO, true), Triple("Caixinha / poupança", WalletKind.CAIXINHA, false),
                Triple("Vale-alimentação", WalletKind.VOUCHER, false), Triple("Vale-refeição", WalletKind.VOUCHER, false),
                Triple("Dinheiro na carteira", WalletKind.DINHEIRO, true), Triple("Cartão de crédito", WalletKind.CREDITO, false)
            ).filter { it.first.lowercase() !in have }.map { (n, k, c) ->
                QuickItem("Contas (saldo e limite começam em zero; ajuste depois)", n, k.label, c) { Game.saveWallet(Wallet(0, n, k)) }
            } + listOf(
                quest("Hábitos de dinheiro", "Anotar os gastos do dia", Stat.DISCIPLINA, Difficulty.E, true, checked = true),
                quest("Hábitos de dinheiro", "Revisar o orçamento da semana", Stat.INTELIGENCIA, Difficulty.D, false, "SEMANAL"),
                quest("Hábitos de dinheiro", "Pagar as contas do mês", Stat.DISCIPLINA, Difficulty.C, false, "MENSAL"),
                quest("Hábitos de dinheiro", "Guardar uma parte do salário", Stat.DISCIPLINA, Difficulty.C, false, "MENSAL")
            ).filter(::newQuest)
        }

        QuickSection.DIETA -> listOf(
            quest("Alimentação", "Comer uma fruta", Stat.VITALIDADE, Difficulty.E, true, checked = true),
            quest("Alimentação", "Comer salada ou legumes no almoço", Stat.VITALIDADE, Difficulty.E, true),
            quest("Alimentação", "Registrar as refeições do dia", Stat.DISCIPLINA, Difficulty.E, true),
            quest("Alimentação", "Preparar as marmitas da semana", Stat.DISCIPLINA, Difficulty.C, false, "SEMANAL"),
            quest("Alimentação", "Fazer a compra do mercado", Stat.DISCIPLINA, Difficulty.D, false, "SEMANAL"),
            quest("Acompanhamento", "Pesar-se", Stat.DISCIPLINA, Difficulty.E, false, "SEMANAL", checked = true),
            quest("Acompanhamento", "Consulta com nutricionista ou médico", Stat.VITALIDADE, Difficulty.B, false, "ANUAL")
        ).filter(::newQuest)

        QuickSection.ESTUDOS -> listOf(
            "Matemática", "Português", "Inglês", "Programação", "Lógica", "Redes", "Banco de dados", "Computação em nuvem", "Segurança da informação"
        ).filter { n -> d.subjects.none { it.equals(n, ignoreCase = true) } }.map { n ->
            QuickItem("Matérias", n, "", false) { Game.addSubject(n) }
        } + listOf(
            quest("Rotina de estudo", "Estudar 30 minutos", Stat.INTELIGENCIA, Difficulty.D, true, checked = true),
            quest("Rotina de estudo", "Revisar a matéria da semana", Stat.INTELIGENCIA, Difficulty.C, false, "SEMANAL"),
            quest("Rotina de estudo", "Ler 10 páginas de um livro", Stat.INTELIGENCIA, Difficulty.E, true)
        ).filter(::newQuest)

        QuickSection.INVENTARIO -> {
            val have = d.items.map { it.name.lowercase() }.toSet()
            listOf(
                "Celular" to ItemCategory.ELETRONICOS, "Carregador do celular" to ItemCategory.ELETRONICOS, "Fone de ouvido" to ItemCategory.ELETRONICOS,
                "Notebook / computador" to ItemCategory.ELETRONICOS, "Relógio smart" to ItemCategory.ELETRONICOS,
                "Documentos pessoais" to ItemCategory.DOCUMENTOS, "Carteira de motorista (CNH)" to ItemCategory.DOCUMENTOS,
                "Capacete" to ItemCategory.MOTO, "Capa de chuva" to ItemCategory.MOTO,
                "Luvas de treino" to ItemCategory.TREINO, "Mochila" to ItemCategory.OUTROS,
                "Kit de ferramentas" to ItemCategory.FERRAMENTAS, "Videogame" to ItemCategory.COLECAO
            ).filter { it.first.lowercase() !in have }.map { (n, c) ->
                QuickItem(c.label, n, "", false) { Game.saveItem(Item(0, n, c)) }
            }
        }
    }
}

/** Botão "Configuração rápida" que fica no topo de cada seção. */
@Composable
fun QuickSetupButton(section: QuickSection, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    SysButton("⚡ Configuração rápida", modifier.fillMaxWidth(), color = Sys.Gold) { open = true }
    if (open) QuickSetupDialog(section, onDismiss = { open = false })
}

@Composable
fun QuickSetupDialog(section: QuickSection, onDismiss: () -> Unit) {
    val items = remember { quickItems(section) }
    var chosen by remember { mutableStateOf(items.filter { it.checked }.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SysIcon("rapido", size = 24.dp, glow = Sys.Gold)
                Spacer(Modifier.width(8.dp))
                Text("Configuração rápida · ${section.title}", color = Sys.Gold)
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (items.isEmpty()) SectionHint("Tudo o que tem aqui já foi adicionado.")
                else SectionHint("Marque o que faz parte da sua rotina e toque em Adicionar. Dá para editar ou apagar depois.")
                items.groupBy { it.group }.forEach { (group, list) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        Text(group.uppercase(), color = Sys.Blue, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        val all = list.all { it in chosen }
                        Text(
                            if (all) "Nenhum" else "Todos", color = Sys.Muted, fontSize = 12.sp,
                            modifier = Modifier.clickable { chosen = if (all) chosen - list.toSet() else chosen + list }.padding(6.dp)
                        )
                    }
                    list.forEach { it ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { chosen = if (it in chosen) chosen - it else chosen + it }
                        ) {
                            Checkbox(it in chosen, { _ -> chosen = if (it in chosen) chosen - it else chosen + it },
                                colors = CheckboxDefaults.colors(checkedColor = Sys.Gold, uncheckedColor = Sys.BlueDim))
                            Column(Modifier.weight(1f)) {
                                Text(it.label, color = Sys.Text, fontSize = 14.sp)
                                if (it.detail.isNotEmpty()) Text(it.detail, color = Sys.Muted, fontSize = 11.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        },
        confirmButton = {
            TextButton(enabled = chosen.isNotEmpty(), onClick = {
                items.filter { it in chosen }.forEach { it.apply() }
                Game.notify("Configuração rápida: ${chosen.size} item(ns) adicionado(s).")
                onDismiss()
            }) { Text("Adicionar ${chosen.size}", color = Sys.Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}
