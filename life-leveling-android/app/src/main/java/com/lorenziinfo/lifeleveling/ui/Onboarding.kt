package com.lorenziinfo.lifeleveling.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.ActivityLevel
import com.lorenziinfo.lifeleveling.data.DietGoal
import com.lorenziinfo.lifeleveling.data.DietProfile
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Sex
import com.lorenziinfo.lifeleveling.timer.Sfx
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * Primeira abertura depois da instalação: o Sistema escolhe o Jogador,
 * pede os dados pessoais e registra o despertar.
 */
@Composable
fun OnboardingScreen() {
    val d = Game.data
    val prof = d.dietProfile
    var step by remember { mutableIntStateOf(0) }

    // dados
    var name by remember { mutableStateOf(if (d.player.name == "Caçador") "" else d.player.name) }
    var sex by remember { mutableStateOf(prof.sex) }
    var birth by remember { mutableStateOf(isoToDateDigits(prof.birthDate)) }
    var height by remember { mutableStateOf(if (prof.heightCm > 0) prof.heightCm.toString() else "") }
    var weight by remember { mutableStateOf(d.weights.lastOrNull()?.kg?.let { "%.1f".format(it) } ?: "") }
    var goal by remember { mutableStateOf(prof.goal) }
    var activity by remember { mutableStateOf(prof.activity) }
    var career by remember { mutableStateOf(d.settings.careerTheme) }
    var theme by remember { mutableStateOf(d.settings.theme) }
    var photoMenu by remember { mutableStateOf(false) }
    var styling by remember { mutableStateOf(false) }

    val parsedBirth = birthDigitsToDate(birth)

    // "Já sou Jogador": restaurar um backup (de outro celular, do iPhone ou do computador)
    val context = androidx.compose.ui.platform.LocalContext.current
    val backup = com.lorenziinfo.lifeleveling.backup.Backup
    var pendingEncrypted by remember { mutableStateOf<String?>(null) }
    fun restored(ok: Boolean) {
        if (ok) Game.update { g -> g.copy(settings = g.settings.copy(onboarded = true)) }
        else Game.notify("Esse arquivo não é um backup do Life Leveling.")
    }
    val loadBackup = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } }.getOrNull()
            when {
                text == null -> Game.notify("Não consegui ler o arquivo.")
                backup.isEncrypted(text) -> pendingEncrypted = text
                else -> restored(Game.importJson(text))
            }
        }
    }
    pendingEncrypted?.let { text ->
        TextInputDialog(
            title = "Senha do backup", initial = "", confirm = "Restaurar", password = true,
            onDismiss = { pendingEncrypted = null },
            onConfirm = { pw ->
                val plain = backup.decrypt(text, pw)
                if (plain == null) Game.notify("Senha incorreta.") else { pendingEncrypted = null; restored(Game.importJson(plain)) }
            }
        )
    }

    fun go(next: Int) {
        Sfx.play(Sfx.Sound.CHECK)
        step = next
    }

    Box(
        Modifier
            .fillMaxSize()
            .systemBackground()
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "onboarding"
        ) { s ->
            Column(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp)
            ) {
                StepDots(s, 6)
                when (s) {
                    // ------------------------------------------------ chamado
                    0 -> {
                        SystemCall(onAccept = { go(1) })
                        // Quem já joga: link discreto que abre a opção de restaurar
                        var veteran by remember { mutableStateOf(false) }
                        if (!veteran) {
                            Text(
                                "Você já é Jogador?", color = Sys.Muted, fontSize = 14.sp,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().clickableSilent { veteran = true }.padding(8.dp)
                            )
                        } else {
                            SystemPanel(title = "JÁ É JOGADOR?", accent = Sys.Gold) {
                                Text("Continue de onde parou: restaure o arquivo de backup feito em outro celular, no iPhone ou no computador. A foto de perfil vem junto.", color = Sys.Text, fontSize = 13.sp)
                                Spacer(Modifier.height(8.dp))
                                SysButton("Restaurar backup", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) {
                                    loadBackup.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
                                }
                                Text("Fechar", color = Sys.Muted, fontSize = 13.sp, modifier = Modifier.clickableSilent { veteran = false }.padding(top = 8.dp))
                            }
                        }
                        // Logo no começo, para quem precisa de letras maiores.
                        val a = Game.data.settings.a11y
                        Text("Aa  Tamanho do texto", color = Sys.Muted, fontSize = 13.sp)
                        FlowChips {
                            listOf(1f to "Normal", 1.3f to "Grande", 1.5f to "Muito grande", 2f to "Máximo").forEach { (v, l) ->
                                Chip(l, kotlin.math.abs(a.fontScale - v) < 0.01f, color = Sys.Green) {
                                    Game.update { d -> d.copy(settings = d.settings.copy(a11y = d.settings.a11y.copy(fontScale = v))) }
                                }
                            }
                        }
                    }

                    // ------------------------------------------------- foto
                    1 -> {
                        SystemPanel(title = "APARÊNCIA DO JOGADOR") {
                            Text("Registre sua aparência.", color = Sys.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Text("Ela aparece na sua janela de Status.", color = Sys.Muted, fontSize = 13.sp)
                            Spacer(Modifier.height(14.dp))
                            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                AvatarFrame(size = 170, onClick = { photoMenu = true })
                            }
                            Spacer(Modifier.height(14.dp))
                            AvatarButtons()
                            if (Game.data.settings.avatarVersion > 0 && Game.avatarFile().exists()) {
                                Spacer(Modifier.height(8.dp))
                                SysButton("✨ Aplicar estilo anime", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) { styling = true }
                            }
                        }
                        NavButtons(
                            onBack = { go(0) },
                            nextLabel = if (Game.data.settings.avatarVersion > 0 && Game.avatarFile().exists()) "Próximo" else "Pular por agora",
                            onNext = { go(2) }
                        )
                    }

                    // ------------------------------------------- identificação
                    2 -> {
                        SystemPanel(title = "REGISTRO DO JOGADOR") {
                            Text("Identifique-se, Jogador.", color = Sys.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                name, { name = it.take(30) }, label = { Text("Nome do Jogador") },
                                singleLine = true, modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(8.dp))
                            Text("Sexo biológico (usado no cálculo de calorias)", color = Sys.Muted, fontSize = 12.sp)
                            FlowChips { Sex.entries.forEach { x -> Chip(x.label, sex == x) { sex = x } } }
                            OutlinedTextField(
                                birth, { v -> birth = v.filter { it.isDigit() }.take(8) },
                                label = { Text("Data de nascimento") },
                                placeholder = { Text("dd/mm/aaaa") },
                                supportingText = { Text(if (birth.length == 8 && parsedBirth == null) BIRTH_RANGE_MSG else "Digite só os números: as barras aparecem sozinhas") },
                                singleLine = true,
                                visualTransformation = DateMask(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                isError = birth.length == 8 && parsedBirth == null,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        NavButtons(
                            onBack = { go(1) },
                            nextLabel = "Próximo",
                            nextEnabled = name.isNotBlank() && (birth.isEmpty() || parsedBirth != null),
                            onNext = { go(3) }
                        )
                        if (name.isBlank()) SectionHint("O nome é obrigatório. O resto pode ser preenchido depois.")
                    }

                    // ----------------------------------------------- corpo
                    3 -> {
                        SystemPanel(title = "AVALIAÇÃO FÍSICA") {
                            Text("O Sistema precisa conhecer seu corpo para calcular suas missões.", color = Sys.Text)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    height, { v -> height = v.filter { it.isDigit() }.take(3) },
                                    label = { Text("Altura (cm)") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    isError = height.isNotEmpty() && parseHeight(height) == null,
                                    supportingText = { if (height.isNotEmpty() && parseHeight(height) == null) Text("54 a 280 cm") },
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    weight, { v -> weight = v.filter { it.isDigit() || it == ',' || it == '.' }.take(6) },
                                    label = { Text("Peso (kg)") }, singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text("Objetivo", color = Sys.Muted, fontSize = 12.sp)
                            FlowChips { DietGoal.entries.forEach { g -> Chip(g.label, goal == g, color = Sys.Gold) { goal = g } } }
                            Text("Nível de atividade hoje", color = Sys.Muted, fontSize = 12.sp)
                            FlowChips { ActivityLevel.entries.forEach { a -> Chip(a.label, activity == a) { activity = a } } }
                            SectionHint("Seja honesto: o Sistema usa isso para a meta de calorias. Dá para mudar depois em Mais → Dieta.")
                        }
                        NavButtons(onBack = { go(2) }, nextLabel = "Próximo", nextEnabled = height.isEmpty() || parseHeight(height) != null, onNext = { go(4) })
                    }

                    // ----------------------------------------------- estilo
                    4 -> {
                        SystemPanel(title = "INTERFACE DO SISTEMA") {
                            Text("Como o Sistema deve aparecer para você?", color = Sys.Text, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(10.dp))
                            ChoiceCard(
                                title = "Tema por carreira (recomendado)",
                                text = "Começa no Rank E e o visual evolui conforme você sobe de nível, até o dourado do Rank S.",
                                selected = career
                            ) { career = true }
                            Spacer(Modifier.height(8.dp))
                            ChoiceCard(
                                title = "Escolher um tema fixo",
                                text = "Você escolhe agora e muda quando quiser nas Configurações.",
                                selected = !career
                            ) { career = false }
                            if (!career) {
                                Spacer(Modifier.height(8.dp))
                                FlowChips {
                                    AppTheme.entries.forEach { t -> Chip(t.label, theme == t.name, color = t.accent) { theme = t.name } }
                                }
                            }
                        }
                        NavButtons(onBack = { go(3) }, nextLabel = "Próximo", onNext = { go(5) })
                    }

                    // ----------------------------------------------- fim
                    else -> {
                        LaunchedEffect(Unit) { Sfx.play(Sfx.Sound.LEVELUP, 1f) }
                        Spacer(Modifier.height(30.dp))
                        Text(
                            "[ SISTEMA ]", color = Sys.Blue, fontFamily = FontFamily.Monospace,
                            letterSpacing = 3.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                        )
                        Text(
                            "Registro concluído.", color = Sys.Text, fontSize = 18.sp,
                            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                        )
                        Text(
                            "Bem-vindo, Jogador ${name.trim()}.",
                            color = Sys.Gold, fontSize = 24.sp, fontWeight = FontWeight.Black,
                            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        SystemPanel(title = "PRIMEIRAS MISSÕES") {
                            Text("1. Conclua a Missão Diária de hoje (aba Quests).", color = Sys.Text, fontSize = 14.sp)
                            Text("2. Entre na Dungeon Resgate (aba Limpeza).", color = Sys.Text, fontSize = 14.sp)
                            Text("3. Cadastre suas contas e o seu Gold (Mais → Finanças).", color = Sys.Text, fontSize = 14.sp)
                            Spacer(Modifier.height(6.dp))
                            Text("Você começa no nível 1. Cada ponto de XP daqui pra frente vem do que você fizer.", color = Sys.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        SysButton("Entrar no Sistema", Modifier.fillMaxWidth(), filled = true) {
                            val profile = d.dietProfile.copy(
                                sex = sex,
                                birthDate = parsedBirth?.toString() ?: d.dietProfile.birthDate,
                                heightCm = parseHeight(height) ?: d.dietProfile.heightCm,
                                goal = goal,
                                activity = activity
                            )
                            Game.completeOnboarding(
                                name, profile, weight.replace(',', '.').toDoubleOrNull(), career, theme
                            )
                        }
                        SysButton("Voltar", Modifier.fillMaxWidth(), color = Sys.Muted) { go(4) }
                    }
                }
            }
        }
    }
    if (photoMenu) AvatarMenu(onDismiss = { photoMenu = false })
    if (styling) AvatarStyleDialog(onDismiss = { styling = false })
}

/** A mensagem do Sistema chamando o Jogador, com efeito de digitação. */
@Composable
private fun SystemCall(onAccept: () -> Unit) {
    val message = "Você cumpriu as condições para se tornar um Jogador.\n\n" +
        "A partir de agora, o Sistema vai registrar suas missões, seus hábitos e sua evolução. " +
        "Cada tarefa cumprida te deixa mais forte. Cada missão ignorada tem consequências.\n\n" +
        "Deseja aceitar?"
    var shown by remember { mutableIntStateOf(0) }
    var refused by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(400)
        Sfx.play(Sfx.Sound.NOTICE, 1f)
        while (shown < message.length) {
            shown++
            delay(if (message[shown - 1] == '\n') 180 else 22)
        }
    }
    Spacer(Modifier.height(40.dp))
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(Sys.Panel)
            .border(1.5.dp, Sys.Blue, RoundedCornerShape(6.dp))
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(26.dp)
                    .border(1.5.dp, Sys.Blue, CircleShape)
            ) { Text("!", color = Sys.Blue, fontWeight = FontWeight.Black) }
            Spacer(Modifier.width(10.dp))
            Text("NOTIFICAÇÃO", color = Sys.Blue, fontFamily = FontFamily.Monospace, letterSpacing = 3.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(14.dp))
        Text(message.take(shown), color = Sys.Text, fontSize = 16.sp, lineHeight = 23.sp)
    }
    Spacer(Modifier.height(18.dp))
    if (shown >= message.length) {
        if (refused) {
            Text(
                "Recusar não é uma opção. O Sistema já escolheu você.",
                color = Sys.Red, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SysButton("Aceitar", Modifier.weight(1f), filled = true) { onAccept() }
            SysButton("Recusar", Modifier.weight(1f), color = Sys.Red, enabled = !refused) {
                refused = true
                Sfx.play(Sfx.Sound.PENALTY, 0.7f)
            }
        }
    } else {
        Text(
            "Toque para pular",
            color = Sys.Muted, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clickableSilent { shown = message.length }
                .padding(8.dp)
        )
    }
}

@Composable
private fun StepDots(current: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.Center, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        repeat(total) { i ->
            Box(
                Modifier
                    .padding(horizontal = 4.dp)
                    .size(if (i == current) 10.dp else 7.dp)
                    .clip(CircleShape)
                    .background(if (i <= current) Sys.Blue else Sys.BlueDim)
            )
        }
    }
}

@Composable
private fun NavButtons(onBack: () -> Unit, nextLabel: String, nextEnabled: Boolean = true, onNext: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SysButton("Voltar", Modifier.weight(1f), color = Sys.Muted) { onBack() }
        SysButton(nextLabel, Modifier.weight(1f), filled = true, enabled = nextEnabled) { onNext() }
    }
}

@Composable
private fun ChoiceCard(title: String, text: String, selected: Boolean, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .background(if (selected) Sys.Blue.copy(alpha = 0.12f) else Sys.PanelDark)
            .border(if (selected) 2.dp else 1.dp, if (selected) Sys.Blue else Sys.BlueDim, RoundedCornerShape(6.dp))
            .clickableSfx(onClick)
            .padding(14.dp)
    ) {
        Text((if (selected) "◉ " else "○ ") + title, color = if (selected) Sys.Blue else Sys.Text, fontWeight = FontWeight.Bold)
        Text(text, color = Sys.Muted, fontSize = 12.sp)
    }
}
