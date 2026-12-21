package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import com.lorenziinfo.lifeleveling.data.maskMoney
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import com.lorenziinfo.lifeleveling.data.age
import com.lorenziinfo.lifeleveling.data.calorieTarget
import com.lorenziinfo.lifeleveling.data.gold
import com.lorenziinfo.lifeleveling.data.isExpired
import com.lorenziinfo.lifeleveling.data.money
import com.lorenziinfo.lifeleveling.data.showMoney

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

        val expiredFood = d.items.count { Game.isExpired(it) }
        if (expiredFood > 0) {
            SystemPanel(title = "ALIMENTO VENCIDO", accent = Sys.Red) {
                Text(
                    "☠ $expiredFood alimento(s) vencido(s) no inventário. Não consuma: jogue fora em Mais → Inventário.",
                    color = Sys.Red, fontWeight = FontWeight.Bold, fontSize = 13.sp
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
                    Text("Título: ${Game.displayTitle()}", color = Sys.Purple, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("NÍVEL ", color = Sys.Muted, fontSize = 11.sp, letterSpacing = 2.sp)
                        Text("${p.level}", color = Sys.Blue, fontSize = 34.sp, fontWeight = FontWeight.Black)
                    }
                    Text("Rank ${Game.rank(p.level)} · Poder ${Game.totalPower(p)}", color = Sys.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    if (p.prestige > 0) {
                        Text(
                            "${Game.prestigeStars(p)}  Prestígio ${p.prestige} (+${p.prestige * 10}% XP)",
                            color = Sys.Gold, fontSize = 12.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            // Barras de HP e XP no estilo da janela de status do anime
            val need = Game.xpToNext(p.level)
            val xpToday = d.xpByDate[Game.today()] ?: 0
            Column(
                Modifier
                    .fillMaxWidth()
                    .border(1.dp, Sys.Text.copy(alpha = 0.35f), RoundedCornerShape(2.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                StatusBarRow("hp", "HP", d.hp / Game.MAX_HP.toFloat(), "${d.hp}/${Game.MAX_HP}", if (d.hp > 30) Sys.Red else Sys.Orange)
                Spacer(Modifier.height(8.dp))
                StatusBarRow("xp", "XP", p.xp.toFloat() / need, "${p.xp}/$need", Sys.Blue)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text("total ${p.totalXp}", color = Sys.Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                    SysIcon("cansaco", size = 18.dp)
                    Spacer(Modifier.width(4.dp))
                    Text("CANSAÇO: ", color = Sys.Text, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "${(xpToday * 100 / Game.FATIGUE_HALF).coerceAtMost(100)}%",
                        color = if (xpToday >= Game.FATIGUE_FULL) Sys.Orange else Sys.Text, fontSize = 13.sp, fontWeight = FontWeight.Black,
                        style = glow(Sys.Blue)
                    )
                }
            }
            Row(Modifier.padding(top = 6.dp)) {
                IconText("cristal", "${d.crystals} cristais", Sys.Purple, Modifier.weight(1f))
                IconText("escudo", "${d.streakShields} escudo(s)", Sys.Blue)
            }
            val xpToday = d.xpByDate[Game.today()] ?: 0
            Text(
                "XP de hoje: $xpToday · " + if (xpToday < Game.FATIGUE_FULL) "XP cheio até ${Game.FATIGUE_FULL}" else "cansaço: o XP rende menos até amanhã",
                color = if (xpToday >= Game.FATIGUE_FULL) Sys.Orange else Sys.Muted, fontSize = 11.sp
            )
            Spacer(Modifier.height(12.dp))

            // Ficha do Jogador: os dados principais, como na janela de status do anime
            val prof = d.dietProfile
            val age = Game.age()
            val weight = d.weights.lastOrNull()?.kg
            val heightM = prof.heightCm / 100.0
            val imc = if (weight != null && prof.heightCm > 0) weight / (heightM * heightM) else null
            Row {
                SheetCell("IDADE", age?.let { "$it anos" } ?: "—", Modifier.weight(1f))
                SheetCell("ALTURA", if (prof.heightCm > 0) "%.2f m".format(heightM) else "—", Modifier.weight(1f))
                SheetCell("PESO", weight?.let { Game.fmtKg(it) } ?: "—", Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row {
                SheetCell("OBJETIVO", prof.goal.label, Modifier.weight(1f))
                SheetCell("META", Game.calorieTarget()?.let { "$it kcal" } ?: "—", Modifier.weight(1f))
                SheetCell("IMC", imc?.let { "%.1f".format(it) } ?: "—", Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            // Gold sempre visível
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                    .background(Sys.Gold.copy(alpha = 0.1f))
                    .border(1.dp, Sys.Gold.copy(alpha = 0.6f), androidx.compose.foundation.shape.RoundedCornerShape(6.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                SysIcon("gold", size = 26.dp, glow = Sys.Gold)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("GOLD", color = Sys.Gold, fontSize = 11.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (d.wallets.isEmpty()) "Cadastre suas contas em Mais → Finanças" else "${d.wallets.size} conta(s) e caixinha(s)",
                        color = Sys.Muted, fontSize = 11.sp
                    )
                }
                MoneyEye()
                Text(Game.showMoney(Game.gold()), color = Sys.Gold, fontSize = 20.sp, fontWeight = FontWeight.Black)
            }
            if (age == null || prof.heightCm == 0 || weight == null) {
                SectionHint("Dados incompletos: preencha em Mais → Dieta (perfil e peso).")
            }
            SectionHint("Toque na foto para trocar e no nome para editar.")
        }

        if (Game.canPrestige()) {
            SystemPanel(title = "PRESTÍGIO DISPONÍVEL", accent = Sys.Gold) {
                Text("Você chegou ao nível máximo!", color = Sys.Gold, fontWeight = FontWeight.Bold)
                SectionHint(
                    "Ao fazer o Prestígio você volta ao nível 1, mantém todos os atributos, ganha uma estrela, " +
                        "e +10% de XP permanente."
                )
                SysButton("★ Fazer Prestígio", Modifier.fillMaxWidth(), color = Sys.Gold, filled = true) { confirmPrestige = true }
            }
        }

        // ---------------------------------------------- missão diária
        val daily = Game.dailyToday(d)
        val doneDaily = daily.count { Game.isDone(it) }
        SystemPanel(title = "MISSÃO DIÁRIA", accent = if (doneDaily == daily.size && daily.isNotEmpty()) Sys.Green else Sys.Blue) {
            Text("$doneDaily de ${daily.size} concluídas hoje", color = Sys.Text)
            Spacer(Modifier.height(6.dp))
            ProgressBar(if (daily.isEmpty()) 0f else doneDaily.toFloat() / daily.size, color = Sys.Green)
            Spacer(Modifier.height(8.dp))
            IconText("fogo", "Sequência: ${p.streak} dia(s)  ·  recorde ${p.bestStreak}", Sys.Orange, size = 18.dp, fontSize = 14.sp, bold = false)
        }

        // --------------------------------------------------- atributos
        SystemPanel(title = "ATRIBUTOS") {
            SectionHint("Atributos só sobem com atividades reais: cada 100 XP ganho num atributo = +1 ponto." +
                if (d.settings.statDecay) " Sem uso por ${Game.DECAY_GRACE_DAYS} dias, o atributo começa a enfraquecer." else "")
            Stat.entries.forEach { s ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 5.dp)) {
                    SysIcon(s.icon, size = 20.dp)
                    Spacer(Modifier.width(6.dp))
                    Text(s.short, color = Sys.Blue, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.width(40.dp))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(s.label, color = Sys.Text, modifier = Modifier.weight(1f))
                            Text("${p.stats[s] ?: 1}", color = Sys.Text, fontWeight = FontWeight.Bold)
                        }
                        ProgressBar((p.statXp[s] ?: 0) / 100f, height = 5, color = Sys.Purple)
                        val idle = Game.daysWithoutXp(s)
                        when {
                            !d.settings.statDecay || idle == null || idle < 4 -> Text(s.description, color = Sys.Muted, fontSize = 11.sp)
                            idle < Game.DECAY_GRACE_DAYS -> Text("⚠ $idle dias sem uso: começa a enfraquecer em ${Game.DECAY_GRACE_DAYS - idle} dia(s)", color = Sys.Orange, fontSize = 11.sp)
                            else -> Text("▼ Enfraquecendo: $idle dias sem uso (-${Game.DECAY_PER_DAY} XP por dia)", color = Sys.Red, fontSize = 11.sp)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("${p.statXp[s] ?: 0}/100", color = Sys.Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }
        }

        // ------------------------------------------- calendário de constância
        SystemPanel(title = "CONSTÂNCIA") {
            ConsistencyHeatmap()
            Spacer(Modifier.height(6.dp))
            Row {
                Text("■ ", color = Sys.Green, fontSize = 12.sp); Text("Missão cumprida  ", color = Sys.Muted, fontSize = 11.sp)
                Text("■ ", color = Sys.Blue, fontSize = 12.sp); Text("Escudo  ", color = Sys.Muted, fontSize = 11.sp)
                Text("■ ", color = Sys.BlueDim, fontSize = 12.sp); Text("Só XP", color = Sys.Muted, fontSize = 11.sp)
            }
            SectionHint("Não quebre a corrente: cada quadrado é um dia.")
        }

        // --------------------------------------------- relatório da semana
        val r = remember(d.xpByDate, d.dailyClears, d.lastDailyClear, d.transactions, d.workouts, d.studySessions, d.weights, Game.today()) {
            Game.weekReport()
        }
        SystemPanel(title = "RELATÓRIO DA SEMANA") {
            // XP por dia (últimos 7 dias)
            val days = (6 downTo 0).map { java.time.LocalDate.now().minusDays(it.toLong()) }
            val values = days.map { d.xpByDate[it.toString()] ?: 0 }
            val maxV = (values.maxOrNull() ?: 0).coerceAtLeast(1)
            Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.fillMaxWidth().height(70.dp)) {
                values.forEachIndexed { i, v ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                        if (v > 0) Text("$v", color = Sys.Muted, fontSize = 9.sp)
                        androidx.compose.foundation.layout.Box(
                            Modifier
                                .width(16.dp)
                                .height((48f * v / maxV).coerceAtLeast(2f).dp)
                                .clip(androidx.compose.foundation.shape.RoundedCornerShape(2.dp))
                                .background(if (i == 6) Sys.Gold else Sys.Blue)
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth()) {
                days.forEach { day ->
                    Text(
                        day.dayOfWeek.getDisplayName(java.time.format.TextStyle.NARROW, java.util.Locale("pt", "BR")).uppercase(),
                        color = Sys.Muted, fontSize = 10.sp, modifier = Modifier.weight(1f),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row {
                SheetCell("XP", "+${r.xp}", Modifier.weight(1f))
                SheetCell("MISSÃO", "${r.dailyDone}/7 dias", Modifier.weight(1f))
                SheetCell("TREINOS", "${r.workouts} · ${r.workoutMinutes}min", Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row {
                SheetCell("ESTUDO", "${r.studyMinutes} min", Modifier.weight(1f))
                SheetCell("GASTOS", Game.showMoney(r.spent), Modifier.weight(1f))
                SheetCell(
                    "PESO",
                    r.weightDelta?.let { (if (it <= 0) "▼ " else "▲ ") + Game.fmtKg(kotlin.math.abs(it)) } ?: "—",
                    Modifier.weight(1f)
                )
            }
            SectionHint("Aos domingos o Sistema manda este resumo como notificação.")
        }

        // ------------------------------------------------------- conquistas
        var showAll by remember { mutableStateOf(false) }
        val all = com.lorenziinfo.lifeleveling.data.Achievements.all
        SystemPanel(title = "CONQUISTAS ${d.achievements.size}/${all.size}", accent = Sys.Gold) {
            SectionHint("Cada conquista dá +50 XP e um título. Toque numa conquista liberada para equipar o título.")
            val sorted = all.sortedByDescending { it.id in d.achievements }
            (if (showAll) sorted else sorted.take(6)).forEach { a ->
                val unlocked = a.id in d.achievements
                val (cur, target) = a.progress(d)
                val equipped = d.equippedTitle == a.title
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (unlocked) Modifier.clickableSfx { Game.equipTitle(if (equipped) "" else a.title) } else Modifier)
                        .padding(vertical = 6.dp)
                ) {
                    SysIcon(if (unlocked) "trofeu" else "caixa", size = 20.dp, color = if (unlocked) Sys.Text else Sys.Muted, glow = if (unlocked) Sys.Gold else Color.Transparent)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.name, color = if (unlocked) Sys.Text else Sys.Muted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(a.description, color = Sys.Muted, fontSize = 11.sp)
                        if (!unlocked && target > 1) {
                            ProgressBar(cur.toFloat() / target, height = 3, color = Sys.Gold)
                            Text("${cur.coerceAtMost(target)}/$target", color = Sys.Muted, fontSize = 10.sp)
                        }
                    }
                    if (unlocked) {
                        Text(
                            if (equipped) "✓ ${a.title}" else a.title,
                            color = if (equipped) Sys.Gold else Sys.Purple, fontSize = 12.sp, fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Text(
                if (showAll) "▴ Mostrar menos" else "▾ Ver todas (${all.size})",
                color = Sys.Blue, fontSize = 13.sp,
                modifier = Modifier.clickableSfx { showAll = !showAll }.padding(vertical = 6.dp)
            )
        }

        // ---------------------------------------------------- registro
        SystemPanel(title = "REGISTRO DO SISTEMA") {
            if (d.log.isEmpty()) {
                SectionHint("Nada por aqui ainda. Conclua sua primeira quest.")
            }
            d.log.take(12).forEach { e ->
                Row(Modifier.padding(vertical = 3.dp)) {
                    Text(e.date, color = Sys.Muted, fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.width(82.dp))
                    Text(Game.maskMoney(e.text), color = Sys.Text, fontSize = 13.sp)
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

@Composable
private fun SheetCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(end = 6.dp)) {
        Text(label, color = Sys.Muted, fontSize = 10.sp, letterSpacing = 1.5.sp, fontFamily = FontFamily.Monospace)
        Text(value, color = Sys.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

/** Mapa de quadradinhos dos últimos 4 meses (estilo GitHub). */
@Composable
private fun ConsistencyHeatmap() {
    val d = Game.data
    val clears = d.dailyClears.toSet() + d.lastDailyClear
    val shields = d.shieldDays.toSet()
    val today = java.time.LocalDate.now()
    val weeks = 18
    // começa na segunda-feira de 17 semanas atrás
    val start = today.minusWeeks((weeks - 1).toLong()).with(java.time.DayOfWeek.MONDAY)
    val green = Sys.Green
    val blue = Sys.Blue
    val dim = Sys.BlueDim
    val empty = Sys.PanelDark
    androidx.compose.foundation.Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp)
    ) {
        val gap = 3.dp.toPx()
        val cell = minOf((size.width - gap * (weeks - 1)) / weeks, (size.height - gap * 6) / 7)
        for (w in 0 until weeks) for (dow in 0 until 7) {
            val day = start.plusDays((w * 7 + dow).toLong())
            if (day.isAfter(today)) continue
            val key = day.toString()
            val color = when {
                key in clears -> green
                key in shields -> blue
                (d.xpByDate[key] ?: 0) > 0 -> dim
                else -> empty
            }
            drawRoundRect(
                color = color,
                topLeft = androidx.compose.ui.geometry.Offset(w * (cell + gap), dow * (cell + gap)),
                size = androidx.compose.ui.geometry.Size(cell, cell),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(2.dp.toPx())
            )
        }
    }
}


/** Linha de barra (HP/XP): ícone e sigla à esquerda, barra em cápsula com brilho e o valor embaixo à direita. */
@Composable
private fun StatusBarRow(icon: String, label: String, value: Float, text: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(38.dp)) {
            SysIcon(icon, size = 20.dp, glow = color)
            Text(label, color = Sys.Text, fontSize = 11.sp, fontWeight = FontWeight.Black, style = glow(color))
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            SystemBar(value, color)
            Text(text, color = Sys.Text, fontSize = 10.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.align(Alignment.End).padding(top = 2.dp))
        }
    }
}
