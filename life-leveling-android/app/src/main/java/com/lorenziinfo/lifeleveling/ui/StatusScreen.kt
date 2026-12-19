package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Stat

@Composable
fun StatusScreen() {
    val d = Game.data
    val p = d.player
    var renaming by remember { mutableStateOf(false) }
    var photoMenu by remember { mutableStateOf(false) }
    var confirmPrestige by remember { mutableStateOf(false) }
    val penalties = d.quests.count { it.penalty && it.lastDone == null }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        if (penalties > 0) {
            SystemPanel(title = "PENALIDADE ATIVA", accent = Sys.Red) {
                Text(
                    "Você tem $penalties quest(s) de penalidade. Veja na aba Quests.",
                    color = Sys.Red, fontWeight = FontWeight.Bold
                )
            }
        }

        // ------------------------------------------------------ status
        SystemPanel(title = "STATUS") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarFrame(size = 104, onClick = { photoMenu = true })
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        p.name,
                        color = Sys.Text,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickableSfx { renaming = true }
                    )
                    Text("Título: ${Game.title(p.level)}", color = Sys.Purple, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("NÍVEL ", color = Sys.Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                        Text("${p.level}", color = Sys.Blue, fontSize = 34.sp, fontWeight = FontWeight.Black)
                    }
                    Text("Rank ${Game.rank(p.level)} · Poder ${Game.totalPower(p)}", color = Sys.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (d.wallets.isNotEmpty()) {
                        Text("🪙 Gold ${Game.money(Game.gold())}", color = Sys.Gold, fontSize = 12.sp)
                    }
                    if (p.prestige > 0) {
                        Text(
                            "${Game.prestigeStars(p)}  Prestígio ${p.prestige} (+${p.prestige * 10}% XP)",
                            color = Sys.Gold, fontSize = 12.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            val need = Game.xpToNext(p.level)
            ProgressBar(p.xp.toFloat() / need)
            Text(
                "XP ${p.xp} / $need  ·  total ${p.totalXp}",
                color = Sys.Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 4.dp)
            )
            SectionHint("Toque na foto para trocar e no nome para editar.")
        }

        if (Game.canPrestige()) {
            SystemPanel(title = "PRESTÍGIO DISPONÍVEL", accent = Sys.Gold) {
                Text("Você chegou ao nível máximo!", color = Sys.Gold, fontWeight = FontWeight.Bold)
                SectionHint(
                    "Ao fazer o Prestígio você volta ao nível 1, mantém todos os atributos, ganha uma estrela, " +
                        "+10 pontos de atributo e +10% de XP permanente."
                )
                SysButton("★ Fazer Prestígio", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) { confirmPrestige = true }
            }
        }

        // ---------------------------------------------- missão diária
        val daily = d.quests.filter { it.daily }
        val doneDaily = daily.count { Game.isDone(it) }
        SystemPanel(title = "MISSÃO DIÁRIA", accent = if (doneDaily == daily.size && daily.isNotEmpty()) Sys.Green else Sys.Blue) {
            Text("$doneDaily de ${daily.size} concluídas hoje", color = Sys.Text)
            Spacer(Modifier.height(6.dp))
            ProgressBar(if (daily.isEmpty()) 0f else doneDaily.toFloat() / daily.size, color = Sys.Green)
            Spacer(Modifier.height(8.dp))
            Text("🔥 Sequência: ${p.streak} dia(s)  ·  recorde ${p.bestStreak}", color = Sys.Orange)
        }

        // --------------------------------------------------- atributos
        SystemPanel(title = "ATRIBUTOS") {
            if (p.freePoints > 0) {
                Text(
                    "Pontos disponíveis: ${p.freePoints}. Toque em + para distribuir.",
                    color = Sys.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp
                )
                Spacer(Modifier.height(8.dp))
            } else {
                SectionHint("Atributos sobem sozinhos conforme você faz atividades (a cada 100 XP no atributo, +1).")
            }
            Stat.entries.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                    Text(s.short, color = Sys.Blue, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.width(44.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(s.label, color = Sys.Text, modifier = Modifier.weight(1f))
                            Text("${p.stats[s] ?: 1}", color = Sys.Text, fontWeight = FontWeight.Bold)
                        }
                        ProgressBar((p.statXp[s] ?: 0) / 100f, height = 5, color = Sys.Purple)
                        Text(s.description, color = Sys.Muted, fontSize = 11.sp)
                    }
                    if (p.freePoints > 0) {
                        Spacer(Modifier.width(10.dp))
                        SmallSquareButton("+", color = Sys.Gold) { Game.allocatePoint(s) }
                    }
                }
            }
        }

        // ---------------------------------------------------- registro
        SystemPanel(title = "REGISTRO DO SISTEMA") {
            if (d.log.isEmpty()) {
                SectionHint("Nada por aqui ainda. Conclua sua primeira quest.")
            }
            d.log.take(12).forEach { e ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text(e.date, color = Sys.Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(82.dp))
                    Text(e.text, color = Sys.Text, fontSize = 13.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (renaming) {
        TextInputDialog(
            title = "Nome do caçador",
            initial = p.name,
            confirm = "Salvar",
            onDismiss = { renaming = false },
            onConfirm = { Game.rename(it); renaming = false }
        )
    }
    if (photoMenu) AvatarMenu(onDismiss = { photoMenu = false })
    if (confirmPrestige) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { confirmPrestige = false },
            containerColor = Sys.PanelDark,
            title = { Text("Fazer Prestígio ${p.prestige + 1}?", color = Sys.Gold) },
            text = { Text("Seu nível volta para 1. Atributos, quests, histórico e todo o resto continuam.", color = Sys.Text) },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { Game.doPrestige(); confirmPrestige = false }) {
                    Text("Confirmar", color = Sys.Gold)
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { confirmPrestige = false }) { Text("Cancelar", color = Sys.Muted) }
            }
        )
    }
}
