package com.lorenziinfo.lifeleveling.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.timer.Sfx
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen() {
    val d = Game.data
    val st = d.settings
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

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // ------------------------------------------------- atualizações
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        val updater = com.lorenziinfo.lifeleveling.update.Updater
        SystemPanel(title = "ATUALIZAÇÕES") {
            Text("Versão instalada: ${updater.currentVersionName(context)}", color = Sys.Text)
            SectionHint("O app procura versão nova sozinho ao abrir. As atualizações instalam por cima e mantêm seu progresso.")
            SysButton(
                if (updater.checking) "Procurando..." else "Procurar atualização",
                Modifier.fillMaxWidth(),
                enabled = !updater.checking
            ) {
                scope.launch {
                    updater.check(context, manual = true)?.let { Game.notify(it) }
                }
            }
        }

        // ------------------------------------------------------- temas
        SystemPanel(title = "TEMA") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Tema por carreira", color = Sys.Text, fontWeight = FontWeight.Bold)
                    Text("O visual evolui sozinho conforme você sobe de nível", color = Sys.Muted, fontSize = 12.sp)
                }
                SysSwitch(checked = st.careerTheme, onCheckedChange = { Game.setCareerTheme(it) })
            }
            if (st.careerTheme) {
                Spacer(Modifier.height(8.dp))
                val current = Game.careerTheme()
                Game.careerSteps.forEachIndexed { i, (lvl, name) ->
                    val t = AppTheme.from(name)
                    val next = Game.careerSteps.getOrNull(i + 1)?.first
                    val range = if (next != null) "Nível $lvl–${next - 1}" else "Nível $lvl+ e Prestígio"
                    val isCurrent = name == current
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
                        Box(Modifier.size(12.dp).clip(CircleShape).background(t.accent))
                        Spacer(Modifier.width(10.dp))
                        Text(range, color = if (isCurrent) t.accent else Sys.Muted, fontSize = 13.sp, modifier = Modifier.width(150.dp))
                        Text(
                            t.label + if (isCurrent) "  ◀ você" else "",
                            color = if (isCurrent) t.accent else Sys.Muted,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp
                        )
                    }
                }
                SectionHint("Escolher um tema abaixo desliga o tema por carreira.")
            }
            Spacer(Modifier.height(8.dp))
            AppTheme.entries.forEach { t ->
                val selected = !st.careerTheme && st.theme == t.name
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(t.panel)
                        .border(if (selected) 2.dp else 1.dp, if (selected) t.accent else t.accentDim, RoundedCornerShape(6.dp))
                        .clickableSfx {
                            Game.setTheme(t.name)
                            if (st.careerTheme) Game.setCareerTheme(false)
                        }
                        .padding(12.dp)
                ) {
                    Row {
                        listOf(t.accent, t.highlight, t.secondary).forEach { c ->
                            Box(
                                Modifier
                                    .padding(end = 4.dp)
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(c)
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t.label, color = t.accent, fontWeight = FontWeight.Bold)
                        Text(t.description, color = t.muted, fontSize = 12.sp)
                    }
                    if (selected) Text("✓", color = t.accent, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }

        // -------------------------------------------------------- sons
        SystemPanel(title = "SONS") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Efeitos sonoros do Sistema", color = Sys.Text)
                    Text("Marcar, desmarcar, concluir, level up, timer", color = Sys.Muted, fontSize = 12.sp)
                }
                SysSwitch(checked = st.soundEnabled, onCheckedChange = { Game.setSound(it) })
            }
            if (st.soundEnabled) {
                Spacer(Modifier.height(8.dp))
                var vol by remember { mutableStateOf(st.sfxVolume) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Volume", color = Sys.Text, modifier = Modifier.width(70.dp))
                    androidx.compose.material3.Slider(
                        value = vol,
                        onValueChange = { vol = it; Sfx.volume = it },
                        onValueChangeFinished = {
                            Game.setVolume(vol)
                            Sfx.play(Sfx.Sound.CHECK, 1f)
                        },
                        colors = androidx.compose.material3.SliderDefaults.colors(
                            thumbColor = Sys.Blue, activeTrackColor = Sys.Blue, inactiveTrackColor = Sys.BlueDim
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text("${(vol * 100).toInt()}%", color = Sys.Blue, fontWeight = FontWeight.Bold, modifier = Modifier.width(48.dp).padding(start = 6.dp))
                }
                SectionHint("O volume é relativo ao volume de mídia do celular (o mesmo de músicas e vídeos).")
                Spacer(Modifier.height(4.dp))
                Text("Testar:", color = Sys.Muted, fontSize = 12.sp)
                FlowChips {
                    listOf(
                        "Concluir" to Sfx.Sound.COMPLETE,
                        "Level up" to Sfx.Sound.LEVELUP,
                        "Timer" to Sfx.Sound.TIMER,
                        "Marcar" to Sfx.Sound.CHECK,
                        "Aviso" to Sfx.Sound.NOTICE,
                        "Penalidade" to Sfx.Sound.PENALTY,
                        "Abertura" to Sfx.Sound.BOOT
                    ).forEach { (label, sound) ->
                        TestSoundChip(label) { Sfx.play(sound, 1f) }
                    }
                }
            }
        }

        // ---------------------------------------------------- lembrete
        SystemPanel(title = "LEMBRETE DIÁRIO") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Avisar se a Missão Diária estiver pendente", color = Sys.Text)
                    Text(
                        "Todo dia às %02d:%02d".format(st.reminderHour, st.reminderMinute),
                        color = Sys.Muted, fontSize = 12.sp
                    )
                }
                SysSwitch(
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

        // ------------------------------------------------------ backup
        SystemPanel(title = "BACKUP", accent = Sys.Muted) {
            SectionHint("O progresso fica salvo só neste celular. Faça backup de vez em quando. A foto de perfil não entra no backup.")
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
            SysButton("Zerar progresso", Modifier.fillMaxWidth(), color = Sys.Red) { confirmReset = true }
        }
        Spacer(Modifier.height(8.dp))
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
            text = { Text("Nível, XP, atributos, quests, treinos, finanças e todos os módulos voltam ao início. Isso não pode ser desfeito.", color = Sys.Text) },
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
private fun TestSoundChip(label: String, onClick: () -> Unit) {
    Text(
        "▶ $label",
        color = Sys.Blue,
        fontSize = 13.sp,
        modifier = Modifier
            .padding(end = 6.dp, bottom = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, Sys.BlueDim, RoundedCornerShape(14.dp))
            .clickableSilent(onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    )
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
