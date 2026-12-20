package com.lorenziinfo.lifeleveling.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lorenziinfo.lifeleveling.crash.CrashLog
import com.lorenziinfo.lifeleveling.data.Game

/** Na abertura: se o app travou da última vez, mostra o relatório para copiar. */
@Composable
fun CrashDialog() {
    val context = LocalContext.current
    var report by remember { mutableStateOf(CrashLog.pending(context)) }
    val text = report ?: return
    val close = { CrashLog.clear(context); report = null }
    Dialog(onDismissRequest = close) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Sys.PanelDark)
                .border(1.dp, Sys.Red)
                .padding(16.dp)
        ) {
            Text("[ ALERTA DO SISTEMA ]", color = Sys.Red, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "O app fechou por um erro da última vez. Seu progresso está salvo. " +
                    "Copie o relatório e mande para quem cuida do app, para ele corrigir.",
                color = Sys.Text, fontSize = 14.sp
            )
            Spacer(Modifier.height(10.dp))
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .background(Sys.Panel)
                    .verticalScroll(rememberScrollState())
                    .padding(8.dp)
            ) {
                Text(text, color = Sys.Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SysButton("Copiar relatório", Modifier.weight(1f)) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Relatório de erro", text))
                    Game.notify("Relatório copiado. Cole numa mensagem e envie.")
                    close()
                }
                SysButton("Fechar", Modifier.weight(1f)) { close() }
            }
        }
    }
}
