package com.lorenziinfo.lifeleveling.ui

import androidx.compose.ui.graphics.Color
import com.lorenziinfo.lifeleveling.data.maskMoney
import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import com.lorenziinfo.lifeleveling.timer.canNotify
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.TimerPhase
import kotlinx.coroutines.delay

/** Tudo o que dá para abrir. STATUS e MAIS ficam sempre na barra; as outras podem ser fixadas (até 3). */
enum class Dest(val label: String, val glyph: String, val description: String) {
    STATUS("Status", "status", ""),
    QUESTS("Quests", "quests", "Missões do dia, agendadas e objetivos"),
    AGENDA("Agenda", "agenda", "Rotina do dia, compromissos, horários das quests e Modo Raid"),
    LIMPEZA("Limpeza", "limpeza", "Tarefas da casa e masmorra"),
    TREINO("Treino", "treino", "Treinos, atividades e mapa muscular"),
    FINANCAS("Finanças", "financas", "Gold, pagamentos, extrato e orçamento"),
    DIETA("Dieta", "dieta", "Peso, água, refeições e marmita da semana"),
    ESTUDOS("Estudos", "estudos", "Matérias, sessões de estudo, provas e questões"),
    INVENTARIO("Inventário", "inventario", "Seus itens, estilo inventário de RPG"),
    PETS("Pets", "pata", "Companheiros: ficha, foto, vacinas, plano de saúde e cuidados"),
    LOJA("Loja", "loja", "Troque Cristais por recompensas reais e escudos"),
    CONFIG("Configurações", "config", "Tema, sons, lembrete e backup"),
    MAIS("Mais", "mais", "")
}

/** Navegação do app: qualquer tela pode abrir outra (ex.: um objetivo de dinheiro abre Finanças). */
object Nav {
    var dest by mutableStateOf(Dest.STATUS)
    /** Tela para onde o "Voltar" leva quando a atual não está na barra. */
    var back by mutableStateOf<Dest?>(null)

    fun bar(): List<Dest> = listOf(Dest.STATUS) + Game.navBar().mapNotNull { n -> Dest.entries.find { it.name == n } } + Dest.MAIS

    fun go(name: String) {
        val target = Dest.entries.find { it.name == name } ?: return
        if (target == dest) return
        back = if (target in bar()) null else dest
        dest = target
    }

    fun tap(t: Dest) { back = null; dest = t }

    fun goBack() { dest = back ?: Dest.MAIS; back = null }
}

/** Seções que aparecem em "Mais" (todas menos Status e Mais). */
private val SECTIONS = Dest.entries.filter { it != Dest.STATUS && it != Dest.MAIS }

@Composable
fun AppRoot() {
    var showTimer by rememberSaveable { mutableStateOf(false) }
    var splashDone by rememberSaveable { mutableStateOf(false) }
    val bar = Nav.bar()
    val dest = Nav.dest
    val inBar = dest in bar

    // Relógio do Sistema: confere timer e virada de dia a cada segundo.
    LaunchedEffect(Unit) {
        while (true) {
            Game.tick()
            delay(1000)
        }
    }

    BackHandler(enabled = showTimer) { showTimer = false }
    BackHandler(enabled = !showTimer && !inBar) { Nav.goBack() }

    // Pede permissão de notificação (Android 13+) para o lembrete e o timer.
    val context = LocalContext.current
    val askNotif = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    // Procura atualização uma vez, logo depois da abertura.
    LaunchedEffect(Unit) {
        delay(4000)
        com.lorenziinfo.lifeleveling.update.Updater.check(context, manual = false)
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !canNotify(context)) {
            askNotif.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    Box(Modifier.fillMaxSize().systemBackground()) {
        Scaffold(
            containerColor = Sys.Bg,
            bottomBar = {
                if (!showTimer) {
                    val active = if (inBar) dest else Dest.MAIS
                    NavigationBar(containerColor = Sys.PanelDark) {
                        bar.forEach { t ->
                            NavigationBarItem(
                                selected = active == t,
                                onClick = {
                                    if (dest != t) com.lorenziinfo.lifeleveling.timer.Sfx.play(com.lorenziinfo.lifeleveling.timer.Sfx.Sound.CLICK, 0.6f)
                                    Nav.tap(t)
                                },
                                icon = { SysIcon(t.glyph, color = if (active == t) Sys.Blue else Sys.Muted, glow = if (active == t) Sys.Blue else Color.Transparent) },
                                label = { Text(t.label, maxLines = 1, softWrap = false) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Sys.Blue,
                                    selectedTextColor = Sys.Blue,
                                    unselectedIconColor = Sys.Muted,
                                    unselectedTextColor = Sys.Muted,
                                    indicatorColor = Sys.BlueDim.copy(alpha = 0.4f)
                                )
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                if (showTimer) {
                    TimerScreen(onBack = { showTimer = false })
                } else {
                    TimerBanner(onOpen = { showTimer = true })
                    if (!inBar) SectionHeader(dest, Nav.back ?: Dest.MAIS)
                    Box(Modifier.weight(1f)) {
                        when (dest) {
                            Dest.STATUS -> StatusScreen()
                            Dest.QUESTS -> QuestsScreen(onOpenTimer = { showTimer = true })
                            Dest.LIMPEZA -> CleaningScreen(onOpenTimer = { showTimer = true })
                            Dest.TREINO -> TrainingScreen()
                            Dest.FINANCAS -> FinanceScreen()
                            Dest.DIETA -> DietScreen()
                            Dest.ESTUDOS -> StudyScreen(onOpenTimer = { showTimer = true })
                            Dest.INVENTARIO -> InventoryScreen()
                            Dest.PETS -> PetsScreen()
                            Dest.AGENDA -> AgendaScreen()
                            Dest.LOJA -> ShopScreen()
                            Dest.CONFIG -> SettingsScreen()
                            Dest.MAIS -> MoreScreen()
                        }
                    }
                }
            }
        }

        UpdateDialog()
        // Faixa do atributo e avisos empilhados no topo (um não cobre o outro)
        Column(Modifier.align(Alignment.TopCenter), horizontalAlignment = Alignment.CenterHorizontally) {
            StatUpBanner()
            NoticeHost(Modifier)
        }
        UndoBar(Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
        LevelUpDialog()
        if (splashDone) CrashDialog()

        if (splashDone && !Game.data.settings.onboarded) OnboardingScreen()
        if (!splashDone) SplashScreen(onDone = { splashDone = true })
    }
}

/** Topo de uma seção aberta fora da barra: voltar + botão de fixar na barra. */
@Composable
private fun SectionHeader(dest: Dest, back: Dest) {
    val pinned = dest.name in Game.navBar()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 10.dp, end = 12.dp)
    ) {
        Text(
            "← ${back.label}", color = Sys.Blue, fontWeight = FontWeight.Bold,
            modifier = Modifier.clickableSfx { Nav.goBack() }.padding(vertical = 4.dp)
        )
        Spacer(Modifier.weight(1f))
        Text(dest.label, color = Sys.Text, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(10.dp))
        PinChip(dest, pinned)
    }
}

@Composable
private fun PinChip(dest: Dest, pinned: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .border(1.dp, if (pinned) Sys.Gold else Sys.BlueDim, RoundedCornerShape(14.dp))
            .clickableSfx { Game.togglePin(dest.name) }
            .semantics { contentDescription = if (pinned) "Tirar ${dest.label} da barra de baixo" else "Fixar ${dest.label} na barra de baixo" }
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        SysIcon("fixar", size = 16.dp, color = if (pinned) Sys.Gold else Sys.Muted, glow = if (pinned) Sys.Gold else Color.Transparent)
        Spacer(Modifier.width(4.dp))
        Text(if (pinned) "Na barra" else "Fixar", color = if (pinned) Sys.Gold else Sys.Muted, fontSize = 12.sp)
    }
}

/** Mais: todas as seções, com o alfinete para fixar na barra de baixo. */
@Composable
private fun MoreScreen() {
    val bar = Game.navBar()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        SystemPanel(title = "BARRA DE ATALHOS", accent = Sys.Gold) {
            SectionHint("Toque no alfinete para fixar até 3 seções na barra de baixo (entre Status e Mais). Use o que importa para você: quem não treina pode trocar Treino por Finanças, por exemplo.")
            Text(
                if (bar.isEmpty()) "Nenhuma seção fixada." else "Na barra: " + bar.joinToString(" · ") { Game.NAV_LABEL[it] ?: it },
                color = Sys.Gold, fontSize = 13.sp
            )
        }
        SECTIONS.forEach { m ->
            val pinned = m.name in bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Sys.Panel)
                    .border(1.dp, Sys.BlueDim, RoundedCornerShape(6.dp))
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f).clickableSfx { Nav.go(m.name) }.padding(16.dp)
                ) {
                    SysIcon(m.glyph, size = 30.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.label, color = Sys.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(m.description, color = Sys.Muted, fontSize = 12.sp)
                    }
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(44.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Sys.PanelDark)
                        .border(1.dp, if (pinned) Sys.Gold else Sys.BlueDim, RoundedCornerShape(22.dp))
                        .clickableSfx { Game.togglePin(m.name) }
                        .semantics { contentDescription = if (pinned) "Tirar ${m.label} da barra" else "Fixar ${m.label} na barra" }
                ) {
                    SysIcon("fixar", size = 20.dp, color = if (pinned) Sys.Gold else Sys.Muted, glow = if (pinned) Sys.Gold else Color.Transparent)
                }
            }
        }
        Spacer(Modifier.height(80.dp))
    }
}

/** Faixa no topo mostrando o timer quando ele está rodando em outra aba. */
@Composable
private fun TimerBanner(onOpen: () -> Unit) {
    val t = Game.data.timer
    if (t.phase == TimerPhase.PARADO) return
    val phase = if (t.phase == TimerPhase.FOCO) "FOCO" else "PAUSA"
    val state = if (t.paused) " (pausado)" else ""
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(Sys.BlueDim.copy(alpha = 0.5f))
            .clickable(onClick = onOpen)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text("⏱ $phase$state · ${t.label}", color = Sys.Text, modifier = Modifier.weight(1f))
        Text(formatMs(Game.remainingMs()), color = Sys.Blue, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

/** Mostra as mensagens do Sistema, uma de cada vez. */
@Composable
private fun NoticeHost(modifier: Modifier) {
    val current = Game.notices.firstOrNull()
    LaunchedEffect(current?.first) {
        if (current != null) {
            delay(if (Game.data.settings.a11y.longNotices) 6000 else 2300)
            if (Game.notices.isNotEmpty()) Game.notices.removeAt(0)
        }
    }
    AnimatedVisibility(
        visible = current != null,
        enter = fadeIn() + slideInVertically(),
        exit = fadeOut() + slideOutVertically(),
        modifier = modifier.padding(top = 16.dp, start = 16.dp, end = 16.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(6.dp))
                .background(Sys.PanelDark.copy(alpha = 0.97f))
                .border(1.dp, Sys.Blue, RoundedCornerShape(6.dp))
                .clickable { if (Game.notices.isNotEmpty()) Game.notices.removeAt(0) }
                .padding(14.dp)
        ) {
            Column {
                Text("[ SISTEMA ]", color = Sys.Blue, fontFamily = FontFamily.Monospace, fontSize = 11.sp, letterSpacing = 2.sp)
                Text(Game.maskMoney(current?.second ?: ""), color = Sys.Text, fontSize = 15.sp)
            }
        }
    }
}

/** Janela do Sistema avisando que há versão nova. */
@Composable
private fun UpdateDialog() {
    val release = com.lorenziinfo.lifeleveling.update.Updater.available ?: return
    val context = LocalContext.current
    val updater = com.lorenziinfo.lifeleveling.update.Updater
    Dialog(onDismissRequest = { updater.available = null }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Sys.PanelDark)
                .border(2.dp, Sys.Blue, RoundedCornerShape(8.dp))
                .padding(22.dp)
        ) {
            Text("[ SISTEMA ]", color = Sys.Blue, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            Text("Atualização disponível", color = Sys.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "${release.name} (você está na ${updater.currentVersionName(context)})",
                color = Sys.Gold, fontSize = 13.sp
            )
            if (release.notes.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text("Novidades:", color = Sys.Muted, fontSize = 12.sp)
                Text(release.notes.take(600), color = Sys.Text, fontSize = 13.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text("Seu progresso é mantido: a nova versão instala por cima.", color = Sys.Muted, fontSize = 12.sp)
            Spacer(Modifier.height(16.dp))
            SysButton("Atualizar agora", Modifier.fillMaxWidth(), filled = true) {
                if (!updater.canInstall(context)) {
                    Game.notify("Permita \"instalar apps desconhecidos\" para o Life Leveling e toque em Atualizar de novo.")
                    updater.openInstallPermission(context)
                } else {
                    updater.download(context, release) { msg -> Game.notify(msg) }
                    Game.notify("Baixando a atualização... O instalador abre sozinho quando terminar.")
                    updater.available = null
                }
            }
            Spacer(Modifier.height(8.dp))
            SysButton("Depois", Modifier.fillMaxWidth(), color = Sys.Muted) { updater.available = null }
        }
    }
}

/** Barra "Desfazer" que aparece por alguns segundos depois de cada ação. */
@Composable
private fun UndoBar(modifier: Modifier) {
    val visible = Game.undoLabel != null && Game.now < Game.undoUntil
    AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut(), modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Sys.PanelDark)
                .border(1.dp, Sys.Gold, RoundedCornerShape(24.dp))
                .clickable { Game.undo() }
                .padding(horizontal = 20.dp, vertical = 10.dp)
        ) {
            Text("↶  Desfazer ${Game.undoLabel ?: ""}", color = Sys.Gold, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun LevelUpDialog() {
    val level = Game.levelUp ?: return
    Dialog(onDismissRequest = { Game.levelUp = null }) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Sys.PanelDark)
                .border(2.dp, Sys.Gold, RoundedCornerShape(8.dp))
                .padding(24.dp)
        ) {
            Text("[ SISTEMA ]", color = Sys.Blue, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp)
            Spacer(Modifier.height(8.dp))
            Text("LEVEL UP!", color = Sys.Gold, fontSize = 34.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
            Spacer(Modifier.height(8.dp))
            Text("Você alcançou o nível $level", color = Sys.Text, fontSize = 18.sp)
            Text(
                "Rank ${Game.rank(level)} · ${Game.title(level)}",
                color = Sys.Purple, fontSize = 14.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Text("Seus atributos crescem com o que você faz: treinos, estudo, limpeza e disciplina.", color = Sys.Muted, fontSize = 13.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(18.dp))
            SysButton("Continuar", color = Sys.Gold, filled = true) { Game.levelUp = null }
        }
    }
}

fun formatMs(ms: Long): String {
    val totalSec = (ms + 999) / 1000
    return "%02d:%02d".format(totalSec / 60, totalSec % 60)
}
