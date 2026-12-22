package com.lorenziinfo.lifeleveling.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.lorenziinfo.lifeleveling.backup.Transfer
import com.lorenziinfo.lifeleveling.data.Game
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Endereço da versão para computador e iPhone. */
const val WEB_APP_URL = "douglas-lorenzi-saldanha.github.io/life_leveling"

/**
 * Mostra o progresso em QR codes que passam em sequência, para o computador (ou iPhone) ler com a câmera.
 * Nada sai pela internet: os dados vão criptografados nos QR codes e só abrem com o código mostrado aqui.
 */
@Composable
fun TransferDialog(onDismiss: () -> Unit) {
    var session by remember { mutableStateOf<Transfer.Session?>(null) }
    var matrices by remember { mutableStateOf<List<BitMatrix>>(emptyList()) }
    var index by remember { mutableIntStateOf(0) }
    var slow by remember { mutableStateOf(false) }
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.Default) {
            val s = Transfer.encode(Game.exportJson(Game.avatarDataUrl(160), withPetPhotos = false))
            val writer = QRCodeWriter()
            val hints = mapOf(EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.L, EncodeHintType.MARGIN to 2)
            matrices = s.frames.map { writer.encode(it, BarcodeFormat.QR_CODE, 0, 0, hints) }
            session = s
        }
    }
    LaunchedEffect(matrices, slow) {
        if (matrices.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(if (slow) 900 else 450)
            index = (index + 1) % matrices.size
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Levar para o computador", color = Sys.Blue) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val s = session
                if (s == null) {
                    Text("Preparando os QR codes...", color = Sys.Muted)
                } else {
                    Text("1. No computador ou iPhone, abra:", color = Sys.Text, fontSize = 13.sp)
                    Text(WEB_APP_URL, color = Sys.Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("2. Lá, vá em Mais → Configurações → Receber por QR code e aponte a câmera para esta tela.", color = Sys.Text, fontSize = 13.sp)
                    val m = matrices[index]
                    Canvas(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .background(Color.White)
                            .padding(4.dp)
                    ) {
                        val cell = size.width / m.width
                        for (y in 0 until m.height) for (x in 0 until m.width) {
                            if (m.get(x, y)) drawRect(Color.Black, Offset(x * cell, y * cell), Size(cell + 0.5f, cell + 0.5f))
                        }
                    }
                    Text("QR ${index + 1} de ${matrices.size} · passam sozinhos", color = Sys.Muted, fontSize = 12.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Text("3. Digite este código no outro aparelho:", color = Sys.Text, fontSize = 13.sp)
                    Text(
                        s.code.chunked(3).joinToString(" "), color = Sys.Gold, fontSize = 34.sp, fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                    )
                    SysButton(if (slow) "Passar mais rápido" else "A câmera não está lendo? Passar mais devagar", Modifier.fillMaxWidth(), color = Sys.Muted) { slow = !slow }
                    Spacer(Modifier.height(2.dp))
                    SectionHint(
                        "Os dados vão criptografados dentro dos QR codes e só abrem com o código acima. Nada passa pela internet. " +
                            "No outro aparelho, o progresso de lá é substituído por este. Aumente o brilho da tela se a câmera tiver dificuldade."
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar", color = Sys.Blue) } }
    )
}
