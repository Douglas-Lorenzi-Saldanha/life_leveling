package com.lorenziinfo.lifeleveling.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.material3.Switch
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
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
    var restoring by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    // Backup em arquivo (.json), salvo onde você escolher (ex.: Downloads).
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(Game.exportJson().toByteArray()) }
            }.isSuccess
            Game.notify(if (ok) "Backup salvo." else "Não consegui salvar o backup.")
        }
    }
    val loadBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            if (text == null || !Game.importJson(text)) Game.notify("Arquivo de backup inválido.")
        }
    }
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
                Column(Modifier.weight(1f)) {
                    Text(
                        p.name,
                        color = Sys.Text,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { renaming = true }
                    )
                    Text("Título: ${Game.title(p.level)}", color = Sys.Purple, fontSize = 13.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("NÍVEL", color = Sys.Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                    Text("${p.level}", color = Sys.Blue, fontSize = 40.sp, fontWeight = FontWeight.Black)
                }
            }
            Spacer(Modifier.height(6.dp))
            Row {
                Text("Rank ${Game.rank(p.level)}", color = Sys.Gold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(16.dp))
                Text("Poder total: ${Game.totalPower(p)}", color = Sys.Muted)
            }
            Spacer(Modifier.height(10.dp))
            val need = Game.xpToNext(p.level)
            ProgressBar(p.xp.toFloat() / need)
            Text(
                "XP ${p.xp} / $need  ·  total ${p.totalXp}",
                color = Sys.Muted, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(top = 4.dp)
            )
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

        // ------------------------------------------------------ ajustes
        SystemPanel(title = "LEMBRETE DIÁRIO") {
            val st = d.settings
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Avisar se a Missão Diária estiver pendente", color = Sys.Text)
                    Text(
                        "Todo dia às %02d:%02d".format(st.reminderHour, st.reminderMinute),
                        color = Sys.Muted, fontSize = 12.sp
                    )
                }
                Switch(
                    checked = st.reminderEnabled,
                    onCheckedChange = { Game.setReminder(it, st.reminderHour, st.reminderMinute) }
                )
            }
            if (st.reminderEnabled) {
                Spacer(Modifier.height(8.dp))
                Stepper("Hora", st.reminderHour, "h", min = 0, max = 23) {
                    Game.setReminder(true, it, st.reminderMinute)
                }
                Spacer(Modifier.height(6.dp))
                Stepper("Minuto", st.reminderMinute, "min", min = 0, max = 45, step = 15) {
                    Game.setReminder(true, st.reminderHour, it)
                }
            }
        }

        SystemPanel(title = "AJUSTES", accent = Sys.Muted) {
            SectionHint("O progresso fica salvo só neste celular. Faça backup de vez em quando.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SysButton("Salvar backup", Modifier.weight(1f), filled = true) {
                    saveBackup.launch("life-leveling-backup-${Game.today()}.json")
                }
                SysButton("Abrir backup", Modifier.weight(1f)) {
                    loadBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SysButton("Copiar como texto", Modifier.weight(1f), color = Sys.Muted) {
                    clipboard.setText(AnnotatedString(Game.exportJson()))
                    Game.notify("Backup copiado como texto.")
                }
                SysButton("Colar texto", Modifier.weight(1f), color = Sys.Muted) { restoring = true }
            }
            Spacer(Modifier.height(8.dp))
            SysButton("Mudar nome", Modifier.fillMaxWidth()) { renaming = true }
            Spacer(Modifier.height(8.dp))
            SysButton("Zerar progresso", Modifier.fillMaxWidth(), color = Sys.Red) { confirmReset = true }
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
    if (restoring) {
        TextInputDialog(
            title = "Cole o backup aqui",
            initial = "",
            confirm = "Restaurar",
            singleLine = false,
            onDismiss = { restoring = false },
            onConfirm = {
                if (Game.importJson(it)) restoring = false
                else Game.notify("Backup inválido. Confira se colou o texto inteiro.")
            }
        )
    }
    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            containerColor = Sys.PanelDark,
            title = { Text("Zerar todo o progresso?", color = Sys.Red) },
            text = { Text("Nível, XP, atributos, quests, treinos e limpeza voltam ao início. Isso não pode ser desfeito.", color = Sys.Text) },
            confirmButton = {
                TextButton(onClick = { Game.resetAll(); confirmReset = false }) { Text("Zerar", color = Sys.Red) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancelar", color = Sys.Muted) }
            }
        )
    }
}

@Composable
fun TextInputDialog(
    title: String,
    initial: String,
    confirm: String,
    singleLine: Boolean = true,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(title, color = Sys.Blue) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = singleLine,
                maxLines = if (singleLine) 1 else 6,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(confirm, color = Sys.Blue) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}
