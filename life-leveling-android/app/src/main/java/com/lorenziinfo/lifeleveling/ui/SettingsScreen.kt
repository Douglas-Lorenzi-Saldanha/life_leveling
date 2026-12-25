package com.lorenziinfo.lifeleveling.ui

import com.lorenziinfo.lifeleveling.data.FONT_SCALES
import com.lorenziinfo.lifeleveling.data.setA11y
import com.lorenziinfo.lifeleveling.data.a11y
import com.lorenziinfo.lifeleveling.data.Accessibility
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
import androidx.compose.ui.platform.LocalContext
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
    var confirmReset by remember { mutableStateOf(false) }
    var passwordDialog by remember { mutableStateOf(false) }
    var transfer by remember { mutableStateOf(false) }
    var pendingEncrypted by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val backup = com.lorenziinfo.lifeleveling.backup.Backup

    // Backup em arquivo (.json), salvo onde você escolher. Com senha, sai criptografado.
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(backup.content().toByteArray()) }
            }.isSuccess
            Game.notify(if (ok) "Backup salvo." else "Não consegui salvar o backup.")
        }
    }
    val loadBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            }.getOrNull()
            when {
                text == null -> Game.notify("Não consegui ler o arquivo.")
                backup.isEncrypted(text) -> pendingEncrypted = text
                !Game.importJson(text) -> Game.notify("Arquivo de backup inválido.")
            }
        }
    }
    val linked = com.lorenziinfo.lifeleveling.backup.LinkedSave
    val createLinked = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) linked.link(context, uri, isNew = true)
    }
    val openLinked = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) linked.link(context, uri, isNew = false)
    }
    var confirmUnlink by remember { mutableStateOf(false) }
    var confirmPrevious by remember { mutableStateOf(false) }
    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            backup.setFolder(context, uri)
            Thread {
                val ok = backup.autoNow(context)
                Game.notifyAsync(if (ok) "Backup automático ligado. Primeiro backup feito." else "Não consegui gravar nessa pasta. Escolha outra.")
            }.start()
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

        // ----------------------------------------------- acessibilidade
        AccessibilityPanel()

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
        SystemPanel(title = "REGRAS DO JOGO") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Atributos enfraquecem sem uso", color = Sys.Text)
                    Text("Depois de ${Game.DECAY_GRACE_DAYS} dias sem ganhar XP num atributo, ele perde ${Game.DECAY_PER_DAY} XP por dia (nunca abaixo de 1). Como na vida: parou de treinar, enfraquece.", color = Sys.Muted, fontSize = 12.sp)
                }
                SysSwitch(checked = st.statDecay, onCheckedChange = { Game.setStatDecay(it) })
            }
        }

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
        SystemPanel(title = "SAVE NO DRIVE (CELULAR + PC)", accent = Sys.Green) {
            if (linked.fileName == null) {
                SectionHint("Liga o seu save a um arquivo do Google Drive. O app lê esse arquivo ao abrir e grava nele quando algo muda. No computador, abra o mesmo arquivo pela versão web (Chrome ou Edge, com o Google Drive para computador instalado).")
                SysButton("☁ Criar save no Drive", Modifier.fillMaxWidth(), color = Sys.Green, filled = true) {
                    Game.notify("No seletor, toque em ☰ (canto de cima), escolha Drive e depois Salvar.")
                    createLinked.launch("life-leveling-save.json")
                }
                Spacer(Modifier.height(6.dp))
                SysButton("Usar um save que já está no Drive", Modifier.fillMaxWidth(), color = Sys.Green) {
                    openLinked.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
                }
            } else {
                IconText("ligado", "Ligado a: ${linked.fileName}", Sys.Green, size = 16.dp, glow = Sys.Green)
                Text("Última sincronização: ${linked.fmt(linked.lastSync)}", color = Sys.Muted, fontSize = 12.sp)
                SectionHint("Grava sozinho uns 20 segundos depois de cada mudança e ao sair do app. Ao abrir, puxa a versão mais nova do arquivo. Quem leva para a nuvem é o app do Google Drive, que pode levar alguns minutos.")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SysButton("Sincronizar agora", Modifier.weight(1f), color = Sys.Green) { linked.flush(); linked.syncOnOpen() }
                    SysButton("Desligar", Modifier.weight(1f), color = Sys.Muted) { confirmUnlink = true }
                }
                if (linked.hasPrevious) {
                    Spacer(Modifier.height(6.dp))
                    SysButton("↺ Voltar para a cópia anterior", Modifier.fillMaxWidth(), color = Sys.Orange) { confirmPrevious = true }
                }
            }
            SectionHint("O arquivo vai sem senha (para o computador conseguir abrir). Ele fica no seu Drive, que só você acessa.")
        }
        linked.choice?.let { info ->
            AlertDialog(
                onDismissRequest = {},
                containerColor = Sys.PanelDark,
                title = { Text("Qual save usar?", color = Sys.Green) },
                text = {
                    Text(
                        "No arquivo: ${info.name.ifBlank { "Jogador" }}, nível ${info.level}" +
                            (if (info.savedAt > 0) ", salvo em ${linked.fmt(info.savedAt)} (${info.by})." else ".") +
                            "\nNeste celular: ${Game.data.player.name.ifBlank { "Jogador" }}, nível ${Game.data.player.level}.",
                        color = Sys.Text
                    )
                },
                confirmButton = { TextButton(onClick = { linked.resolveChoice(useFile = true) }) { Text("Usar o do arquivo", color = Sys.Green) } },
                dismissButton = { TextButton(onClick = { linked.resolveChoice(useFile = false) }) { Text("Usar o deste celular", color = Sys.Gold) } }
            )
        }
        if (confirmUnlink) AlertDialog(
            onDismissRequest = { confirmUnlink = false },
            containerColor = Sys.PanelDark,
            title = { Text("Desligar o save do Drive?", color = Sys.Text) },
            text = { Text("O arquivo continua no Drive e o save continua neste celular; eles só param de se atualizar.", color = Sys.Muted) },
            confirmButton = { TextButton(onClick = { linked.unlink(); confirmUnlink = false }) { Text("Desligar", color = Sys.Red) } },
            dismissButton = { TextButton(onClick = { confirmUnlink = false }) { Text("Cancelar", color = Sys.Muted) } }
        )
        if (confirmPrevious) AlertDialog(
            onDismissRequest = { confirmPrevious = false },
            containerColor = Sys.PanelDark,
            title = { Text("Voltar para a cópia anterior?", color = Sys.Text) },
            text = { Text("Troca o save atual pelo que estava antes da última sincronização. O atual vira a nova cópia anterior.", color = Sys.Muted) },
            confirmButton = { TextButton(onClick = { linked.restorePrevious(); confirmPrevious = false }) { Text("Voltar", color = Sys.Orange) } },
            dismissButton = { TextButton(onClick = { confirmPrevious = false }) { Text("Cancelar", color = Sys.Muted) } }
        )

        SystemPanel(title = "BACKUP", accent = Sys.Gold) {
            SectionHint("Seu progresso fica neste celular. O backup protege contra perda, roubo ou troca de aparelho.")
            SysButton("📲 Levar para o computador ou iPhone (QR code)", Modifier.fillMaxWidth(), color = Sys.Blue, filled = true) { transfer = true }
            if (transfer) TransferDialog(onDismiss = { transfer = false })
            SectionHint("Também dá para levar pelo arquivo de backup: salve aqui e abra no outro aparelho (Configurações → Restaurar backup).")

            // Senha
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Senha do backup", color = Sys.Text, fontWeight = FontWeight.Bold)
                    Text(
                        if (backup.hasPassword) "🔒 Ativa: os arquivos saem criptografados" else "Sem senha: qualquer um que abrir o arquivo lê seus dados",
                        color = if (backup.hasPassword) Sys.Green else Sys.Orange, fontSize = 12.sp
                    )
                }
                SysButton(if (backup.hasPassword) "Trocar" else "Definir", color = Sys.Gold) { passwordDialog = true }
            }
            Spacer(Modifier.height(12.dp))

            // Automático
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Backup automático diário", color = Sys.Text, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            backup.folderName == null -> "Escolha uma pasta para ligar"
                            backup.lastAuto > 0 -> "Pasta: ${backup.folderName} · último: " +
                                java.time.Instant.ofEpochMilli(backup.lastAuto).atZone(java.time.ZoneId.systemDefault())
                                    .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm"))
                            else -> "Pasta: ${backup.folderName}"
                        },
                        color = Sys.Muted, fontSize = 12.sp
                    )
                }
                if (backup.folderName != null) SysSwitch(checked = backup.autoEnabled, onCheckedChange = { backup.setAuto(it) })
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SysButton(if (backup.folderName == null) "Escolher pasta" else "Trocar pasta", Modifier.weight(1f)) { pickFolder.launch(null) }
                if (backup.folderName != null) {
                    SysButton("Fazer agora", Modifier.weight(1f)) {
                        Thread { Game.notifyAsync(if (backup.autoNow(context)) "Backup feito." else "Falhou. Escolha a pasta de novo.") }.start()
                    }
                }
            }
            SectionHint("Guarda os 7 últimos dias. Dica: escolha uma pasta como Documents/LifeLeveling.")
            Spacer(Modifier.height(12.dp))

            // Manual
            Text("Backup manual", color = Sys.Text, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            SysButton("☁ Salvar no Google Drive", Modifier.fillMaxWidth(), color = Sys.Green, filled = true) {
                Game.notify("No seletor, toque em ☰ (canto de cima), escolha Drive e depois Salvar.")
                saveBackup.launch(backup.fileName())
            }
            SectionHint("O app grava o arquivo direto no Drive uma vez só, sem deixar envio pendente. Leva tudo, até as fotos do perfil e dos pets.")
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SysButton("Salvar arquivo", Modifier.weight(1f), filled = true) { saveBackup.launch(backup.fileName()) }
                SysButton("Enviar para...", Modifier.weight(1f), filled = true) { backup.share(context) }
            }
            Spacer(Modifier.height(8.dp))
            SysButton("Restaurar de um arquivo", Modifier.fillMaxWidth()) {
                loadBackup.launch(arrayOf("application/json", "application/octet-stream", "text/plain", "*/*"))
            }
            SectionHint("\"Enviar para...\" abre o compartilhar (WhatsApp, e-mail, Drive...). \"Salvar arquivo\" também mostra o Google Drive no menu ☰ do seletor.")
            SectionHint("Automático e sem fazer nada: o app entra no Backup do Google do celular (Configurações do Android → Google → Backup), com progresso, foto do perfil e fotos dos pets. Ele volta sozinho ao reinstalar o app ou trocar de celular com a mesma conta Google.")
            Spacer(Modifier.height(10.dp))
            SysButton("Zerar progresso", Modifier.fillMaxWidth(), color = Sys.Red) { confirmReset = true }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (passwordDialog) PasswordDialog(onDismiss = { passwordDialog = false })
    pendingEncrypted?.let { text ->
        TextInputDialog(
            title = "Senha do backup",
            initial = "",
            confirm = "Restaurar",
            password = true,
            onDismiss = { pendingEncrypted = null },
            onConfirm = { pw ->
                val plain = backup.decrypt(text, pw)
                when {
                    plain == null -> Game.notify("Senha incorreta.")
                    Game.importJson(plain) -> pendingEncrypted = null
                    else -> Game.notify("Backup inválido.")
                }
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
    password: Boolean = false,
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
                visualTransformation = if (password) androidx.compose.ui.text.input.PasswordVisualTransformation()
                else androidx.compose.ui.text.input.VisualTransformation.None,
                keyboardOptions = if (password) androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password)
                else androidx.compose.foundation.text.KeyboardOptions.Default,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = { TextButton(onClick = { onConfirm(text) }) { Text(confirm, color = Sys.Blue) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}

@Composable
private fun PasswordDialog(onDismiss: () -> Unit) {
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    val backup = com.lorenziinfo.lifeleveling.backup.Backup
    val ok = p1.length >= 4 && p1 == p2
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Senha do backup", color = Sys.Gold) },
        text = {
            Column {
                Text(
                    "Anote essa senha num lugar seguro. Sem ela não dá para restaurar os backups protegidos.",
                    color = Sys.Orange, fontSize = 12.sp
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    p1, { p1 = it }, label = { Text("Nova senha (mín. 4)") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    p2, { p2 = it }, label = { Text("Repita a senha") }, singleLine = true,
                    isError = p2.isNotEmpty() && p1 != p2,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Password),
                    modifier = Modifier.fillMaxWidth()
                )
                if (backup.hasPassword) {
                    Spacer(Modifier.height(8.dp))
                    SysButton("Remover senha", Modifier.fillMaxWidth(), color = Sys.Red) {
                        backup.setPassword(null)
                        Game.notify("Senha removida. Os próximos backups saem sem criptografia.")
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = {
                backup.setPassword(p1)
                Game.notify("Senha definida. Os próximos backups saem criptografados.")
                onDismiss()
            }) { Text("Salvar", color = Sys.Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}


/** Acessibilidade: texto maior, contraste, menos animação, toque maior, daltonismo, espaçamento e avisos. */
@Composable
private fun AccessibilityPanel() {
    val a = Game.a11y
    SystemPanel(title = "ACESSIBILIDADE", accent = Sys.Green) {
        Text("Tamanho do texto", color = Sys.Text, fontWeight = FontWeight.Bold)
        FlowChips {
            FONT_SCALES.forEach { (v, label) ->
                Chip("$label (${(v * 100).toInt()}%)", kotlin.math.abs(a.fontScale - v) < 0.01f, color = Sys.Green) { Game.setA11y(a.copy(fontScale = v)) }
            }
        }
        Text("Aa  Exemplo de texto do Sistema", color = Sys.Text, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        A11yRow("Texto em negrito", "Letras mais grossas, mais fáceis de ler.", a.bold) { Game.setA11y(a.copy(bold = it)) }
        A11yRow("Alto contraste", "Texto branco, contornos fortes e sem brilho atrás das letras.", a.highContrast) { Game.setA11y(a.copy(highContrast = it)) }
        A11yRow("Cores para daltonismo", "Bom = azul, atenção = amarelo, ruim = laranja-avermelhado. Opções marcadas ganham ✓.", a.colorBlind) { Game.setA11y(a.copy(colorBlind = it)) }
        A11yRow("Botões maiores", "Botões e opções mais altos, para tocar sem errar (tremor, dedos grandes, pressa).", a.largeTouch) { Game.setA11y(a.copy(largeTouch = it)) }
        A11yRow("Mais espaço entre letras e linhas", "Ajuda quem tem dislexia ou baixa visão.", a.wideSpacing) { Game.setA11y(a.copy(wideSpacing = it)) }
        A11yRow("Reduzir animações", "Abertura quase instantânea, sem piscar nem pulsar (enjoo, epilepsia fotossensível, foco).", a.reduceMotion) { Game.setA11y(a.copy(reduceMotion = it)) }
        A11yRow("Avisos ficam mais tempo", "As mensagens do Sistema ficam 6 segundos na tela em vez de 2.", a.longNotices) { Game.setA11y(a.copy(longNotices = it)) }
        SectionHint("O app também respeita o tamanho de fonte do celular e funciona com o TalkBack (leitor de tela do Android).")
        if (a != Accessibility()) SysButton("Voltar ao padrão", Modifier.fillMaxWidth(), color = Sys.Muted) { Game.setA11y(Accessibility()) }
    }
}

@Composable
private fun A11yRow(title: String, hint: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Sys.Text)
            Text(hint, color = Sys.Muted, fontSize = 12.sp)
        }
        SysSwitch(checked = on, onCheckedChange = onChange)
    }
}
