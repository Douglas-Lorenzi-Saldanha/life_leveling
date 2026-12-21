package com.lorenziinfo.lifeleveling.ui

import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.data.Reward

/** Loja de recompensas: troque os Cristais das missões por recompensas reais que você define. */
@Composable
fun ShopScreen() {
    val d = Game.data
    var editing by remember { mutableStateOf<Reward?>(null) }
    var buying by remember { mutableStateOf<Reward?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        SystemPanel(title = "LOJA DO SISTEMA", accent = Sys.Purple) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SysIcon("cristal", size = 30.dp, glow = Sys.Purple)
                Spacer(Modifier.width(8.dp))
                Text("${d.crystals}", color = Sys.Purple, fontSize = 30.sp, fontWeight = FontWeight.Black, modifier = Modifier.weight(1f))
                IconText("escudo", "${d.streakShields}/${Game.MAX_SHIELDS}", Sys.Blue)
            }
            SectionHint("Cristais vêm das missões (1 a cada 5 XP). O lazer passa a ser conquistado, não culpado.")
        }

        SystemPanel(title = "RECOMPENSAS") {
            if (d.rewards.isEmpty()) SectionHint("Crie suas recompensas abaixo.")
            d.rewards.sortedBy { it.cost }.forEach { r ->
                val can = d.crystals >= r.cost
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
                    SysIcon(rewardIcon(r.glyph), size = 28.dp, glow = Sys.Purple)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f).clickableSfx { editing = r }) {
                        Text(r.name, color = Sys.Text, fontWeight = FontWeight.Bold)
                        IconText("cristal", "${r.cost}" + if (!can) " · faltam ${r.cost - d.crystals}" else "", if (can) Sys.Purple else Sys.Muted, size = 13.dp, glow = Sys.Purple, fontSize = 12.sp, bold = false)
                    }
                    SysButton("Resgatar", color = Sys.Purple, filled = can, enabled = can) { buying = r }
                }
            }
            Spacer(Modifier.height(8.dp))
            SysButton("+ Nova recompensa", Modifier.fillMaxWidth(), color = Sys.Purple) { editing = Reward(0, "", 50, "presente") }
            SectionHint("Toque no nome de uma recompensa para editar ou apagar.")
        }

        SystemPanel(title = "ITENS ESPECIAIS", accent = Sys.Blue) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SysIcon("escudo", size = 28.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Escudo de sequência", color = Sys.Text, fontWeight = FontWeight.Bold)
                    Text("Protege a sequência se você falhar um dia. ${Game.SHIELD_COST} cristais", color = Sys.Muted, fontSize = 12.sp)
                }
                SysButton(
                    "Comprar", color = Sys.Blue,
                    enabled = d.crystals >= Game.SHIELD_COST && d.streakShields < Game.MAX_SHIELDS
                ) { Game.buyShield() }
            }
            SectionHint("Você também ganha 1 escudo a cada 7 dias seguidos de Missão Diária (máximo ${Game.MAX_SHIELDS}).")
        }

        val purchases = d.log.filter { it.text.startsWith("Recompensa:") }.take(10)
        if (purchases.isNotEmpty()) {
            SystemPanel(title = "ÚLTIMOS RESGATES", accent = Sys.Muted) {
                purchases.forEach { Text("${it.date} · ${it.text.removePrefix("Recompensa: ")}", color = Sys.Muted, fontSize = 12.sp) }
            }
        }
    }

    buying?.let { r ->
        AlertDialog(
            onDismissRequest = { buying = null },
            containerColor = Sys.PanelDark,
            title = { Text("Resgatar ${r.name}?", color = Sys.Purple) },
            text = { Text("Custa ${r.cost} cristais. Você fica com ${d.crystals - r.cost}.", color = Sys.Text) },
            confirmButton = { TextButton(onClick = { Game.buyReward(r.id); buying = null }) { Text("Resgatar", color = Sys.Purple) } },
            dismissButton = { TextButton(onClick = { buying = null }) { Text("Cancelar", color = Sys.Muted) } }
        )
    }
    editing?.let { r -> RewardDialog(r, onDismiss = { editing = null }) }
}

@Composable
private fun RewardDialog(r: Reward, onDismiss: () -> Unit) {
    val isNew = r.id == 0L
    var name by remember { mutableStateOf(r.name) }
    var cost by remember { mutableStateOf(r.cost) }
    var glyph by remember { mutableStateOf(r.glyph) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text(if (isNew) "Nova recompensa" else "Editar recompensa", color = Sys.Purple) },
        text = {
            Column {
                OutlinedTextField(name, { name = it }, label = { Text("Recompensa (ex.: ir ao cinema)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Stepper("Preço", cost, "cristais", min = 10, max = 2000, step = 10) { cost = it }
                Spacer(Modifier.height(6.dp))
                FlowChips {
                    REWARD_ICONS.forEach { g -> IconChip(g, rewardIcon(glyph) == g) { glyph = g } }
                }
                SectionHint("Referência: um dia bom de missões rende uns 40 a 60 cristais.")
                if (!isNew) {
                    Spacer(Modifier.height(8.dp))
                    SysButton("⧉ Duplicar recompensa", Modifier.fillMaxWidth()) { Game.duplicateReward(r.id); onDismiss() }
                    Spacer(Modifier.height(8.dp))
                    SysButton("Apagar recompensa", Modifier.fillMaxWidth(), color = Sys.Red) { Game.deleteReward(r.id); onDismiss() }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { Game.saveReward(r.copy(name = name.trim(), cost = cost, glyph = glyph)); onDismiss() }) {
                Text("Salvar", color = Sys.Purple)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar", color = Sys.Muted) } }
    )
}
