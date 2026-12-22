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

enum class Tab(val label: String, val glyph: String) {
    STATUS("Status", "status"),
    QUESTS("Quests", "quests"),
    LIMPEZA("Limpeza", "limpeza"),
    TREINO("Treino", "treino"),
    MAIS("Mais", "mais")
}

/** Módulos que ficam dentro da aba "Mais". */
enum class Module(val label: String, val glyph: String, val description: String) {
    LOJA("Loja", "loja", "Troque Cristais por recompensas reais e escudos"),
    FINANCAS("Finanças", "financas", "Gold, pagamentos, extrato e orçamento"),
    DIETA("Dieta", "dieta", "Peso, água, refeições e marmita da semana"),
    ESTUDOS("Estudos", "estudos", "Matérias, sessões de estudo, provas e questões"),
    INVENTARIO("Inventário", "inventario", "Seus itens, estilo inventário de RPG"),
    PETS("Pets", "pata", "Companheiros: ficha, foto, vacinas, plano de saúde e cuidados"),
    CONFIG("Configurações", "config", "Tema, sons, lembrete e backup")
}

@Composable
fun AppRoot() {
    var tab by rememberSaveable { mutableStateOf(Tab.STATUS) }
    var showTimer by rememberSaveable { mutableStateOf(false) }
    var module by rememberSaveable { mutableStateOf<Module?>(null) }
    var splashDone by rememberSaveable { mutableStateOf(false) }

    // Relógio do Sistema: confere timer e virada de dia a cada segundo.
    LaunchedEffect(Unit) {
        while (true) {
            Game.tick()
            delay(1000)
        }
    }

    BackHandler(enabled = showTimer) { showTimer = false }
    BackHandler(enabled = !showTimer && tab == Tab.MAIS && module != null) { module = null }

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
                    NavigationBar(containerColor = Sys.PanelDark) {
                        Tab.entries.forEach { t ->
                            NavigationBarItem(
                                selected = tab == t,
                                onClick = {
                                    if (tab != t) com.lorenziinfo.lifeleveling.timer.Sfx.play(com.lorenziinfo.lifeleveling.timer.Sfx.Sound.CLICK, 0.6f)
                                    if (t == Tab.MAIS && tab == Tab.MAIS) module = null
                                    tab = t
                                },
                                icon = { SysIcon(t.glyph, color = if (tab == t) Sys.Blue else Sys.Muted, glow = if (tab == t) Sys.Blue else Color.Transparent) },
                                label = { Text(t.label) },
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
                    Box(Modifier.weight(1f)) {
                        when (tab) {
                            Tab.STATUS -> StatusScreen()
                            Tab.QUESTS -> QuestsScreen(onOpenTimer = { showTimer = true })
                            Tab.LIMPEZA -> CleaningScreen(onOpenTimer = { showTimer = true })
                            Tab.TREINO -> TrainingScreen()
                            Tab.MAIS -> MoreTab(
                                module = module,
                                onOpen = { module = it },
                                onBack = { module = null },
                                onOpenTimer = { showTimer = true }
                            )
                        }
                    }
                }
            }
        }

        UpdateDialog()
        NoticeHost(Modifier.align(Alignment.TopCenter))
        UndoBar(Modifier.align(Alignment.BottomCenter).padding(bottom = 96.dp))
        LevelUpDialog()
        if (splashDone) CrashDialog()

        if (splashDone && !Game.data.settings.onboarded) OnboardingScreen()
        if (!splashDone) SplashScreen(onDone = { splashDone = true })
    }
}

@Composable
private fun MoreTab(module: Module?, onOpen: (Module) -> Unit, onBack: () -> Unit, onOpenTimer: () -> Unit) {
    if (module == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("[ MÓDULOS ]", color = Sys.Blue, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Module.entries.forEach { m ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Sys.Panel)
                        .border(1.dp, Sys.BlueDim, RoundedCornerShape(6.dp))
                        .clickableSfx { onOpen(m) }
                        .padding(16.dp)
                ) {
                    SysIcon(m.glyph, size = 30.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.label, color = Sys.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(m.description, color = Sys.Muted, fontSize = 12.sp)
                    }
                    Text("›", color = Sys.Blue, fontSize = 22.sp)
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Text(
                "← ${module.label}",
                color = Sys.Blue,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clickableSfx(onBack)
                    .padding(start = 16.dp, top = 12.dp, end = 16.dp)
            )
            Box(Modifier.weight(1f)) {
                when (module) {
                    Module.LOJA -> ShopScreen()
                    Module.FINANCAS -> FinanceScreen()
                    Module.DIETA -> DietScreen()
                    Module.ESTUDOS -> StudyScreen(onOpenTimer = onOpenTimer)
                    Module.INVENTARIO -> InventoryScreen()
                    Module.PETS -> PetsScreen()
                    Module.CONFIG -> SettingsScreen()
                }
            }
        }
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
