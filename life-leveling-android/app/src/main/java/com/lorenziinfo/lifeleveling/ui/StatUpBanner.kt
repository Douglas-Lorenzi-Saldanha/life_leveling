package com.lorenziinfo.lifeleveling.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.timer.Sfx
import kotlinx.coroutines.delay

/**
 * Faixa discreta "ATRIBUTO AUMENTOU": desce no topo por ~3 s, uma por vez.
 * Espera a janela de LEVEL UP fechar, para não brigar com ela.
 */
@Composable
fun StatUpBanner(modifier: Modifier = Modifier) {
    val current = Game.statUps.firstOrNull()
    val blocked = Game.levelUp != null
    var visible by remember { mutableStateOf(false) }
    val reduce = Game.data.settings.a11y.reduceMotion
    val longNotices = Game.data.settings.a11y.longNotices

    LaunchedEffect(current?.id, blocked) {
        if (current == null || blocked) return@LaunchedEffect
        delay(250)
        Sfx.play(Sfx.Sound.NOTICE, 0.45f)
        visible = true
        delay(if (longNotices) 5000 else 2800)
        visible = false
        delay(350)
        Game.statUps.removeAll { it.id == current.id }
    }

    val shown = current ?: return
    AnimatedVisibility(
        visible = visible,
        enter = if (reduce) fadeIn(tween(150)) else slideInVertically(tween(300)) { -it } + fadeIn(tween(300)),
        exit = if (reduce) fadeOut(tween(150)) else slideOutVertically(tween(300)) { -it } + fadeOut(tween(300)),
        modifier = modifier.statusBarsPadding().padding(top = 8.dp)
    ) {
        val shape = CutCornerShape(8.dp)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .widthIn(max = 340.dp)
                .background(Sys.PanelDark.copy(alpha = 0.96f), shape)
                .border(1.dp, Sys.Purple, shape)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            SysIcon(shown.stat.icon, size = 26.dp, color = Sys.Purple, glow = Sys.Purple)
            Spacer(Modifier.width(10.dp))
            Column {
                Text("[ ATRIBUTO AUMENTOU ]", color = Sys.Purple, fontSize = 10.sp, fontFamily = FontFamily.Monospace, letterSpacing = 1.5.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(shown.stat.label.uppercase(), color = Sys.Text, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text("${shown.from} → ", color = Sys.Muted, fontSize = 14.sp)
                    Text("${shown.to}", color = Sys.Blue, fontSize = 16.sp, fontWeight = FontWeight.Black, style = glow(Sys.Blue))
                }
            }
            Spacer(Modifier.width(12.dp))
            Text("+${shown.to - shown.from}", color = Sys.Gold, fontSize = 15.sp, fontWeight = FontWeight.Black)
        }
    }
}
