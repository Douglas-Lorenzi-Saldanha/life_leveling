package com.lorenziinfo.lifeleveling.ui

// Foto pela câmera ou galeria, recortada em quadrado, com os mesmos estilos da foto do Jogador.
// Usado pelos Pets (e serve para qualquer outra foto do app).

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.core.content.FileProvider
import com.lorenziinfo.lifeleveling.data.Game
import com.lorenziinfo.lifeleveling.photo.PhotoFilters
import java.io.File
import java.io.FileOutputStream

/** Lê a imagem (já corrigindo a rotação), corta o centro em quadrado e reduz para [max] px. */
fun decodeSquare(context: Context, uri: Uri, max: Int = 512): Bitmap? = runCatching {
    val bmp: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
            val scale = max * 1.6f / minOf(info.size.width, info.size.height)
            if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
        context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opts) }!!
    }
    val side = minOf(bmp.width, bmp.height)
    val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
    if (side > max) Bitmap.createScaledBitmap(square, max, max, true) else square
}.getOrNull()

fun saveJpeg(bmp: Bitmap, file: File, quality: Int = 88): Boolean =
    runCatching { FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, quality, it) } }.isSuccess

fun loadBitmap(file: File): Bitmap? = runCatching { if (file.exists()) BitmapFactory.decodeFile(file.path) else null }.getOrNull()

class PhotoPicker(val camera: () -> Unit, val gallery: () -> Unit)

/** Câmera e galeria. [onPicked] recebe a foto já quadrada. */
@Composable
fun rememberPhotoPicker(max: Int = 512, onPicked: (Bitmap) -> Unit): PhotoPicker {
    val context = LocalContext.current
    val cameraFile = remember { File(context.cacheDir, "camera/foto_pick.jpg").also { it.parentFile?.mkdirs() } }
    val cameraUri = remember { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cameraFile) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) decodeSquare(context, cameraUri, max)?.let(onPicked) ?: Game.notify("Não consegui carregar essa imagem.")
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) decodeSquare(context, uri, max)?.let(onPicked) ?: Game.notify("Não consegui carregar essa imagem.")
    }
    return remember(take, pick) {
        PhotoPicker(
            camera = { runCatching { take.launch(cameraUri) }.onFailure { Game.notify("Não encontrei um app de câmera.") } },
            gallery = { runCatching { pick.launch("image/*") }.onFailure { Game.notify("Não encontrei a galeria.") } }
        )
    }
}

/**
 * Quadro de foto com os botões Tirar foto / Galeria / Estilo / Remover.
 * [photo] é a foto atual (ou null); [onChange] recebe a nova foto e a original (para refazer o estilo).
 */
@Composable
fun PhotoEditor(
    photo: Bitmap?,
    original: Bitmap?,
    placeholderIcon: String,
    accent: Color,
    onChange: (photo: Bitmap?, original: Bitmap?) -> Unit,
    size: Dp = 120.dp
) {
    var styling by remember { mutableStateOf(false) }
    val picker = rememberPhotoPicker { bmp -> onChange(bmp, bmp); styling = true }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        PhotoFrame(photo, placeholderIcon, accent, size)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            SysButton("📷 Tirar foto", Modifier.weight(1f), color = accent, filled = true) { picker.camera() }
            SysButton("🖼 Galeria", Modifier.weight(1f), color = accent) { picker.gallery() }
        }
        if (photo != null) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                SysButton("✨ Estilo", Modifier.weight(1f), color = Sys.Purple) { styling = true }
                SysButton("Remover", Modifier.weight(1f), color = Sys.Red) { onChange(null, null) }
            }
        }
    }
    val src = original ?: photo
    if (styling && src != null) {
        PhotoStyleDialog(src, "[ ESTILO DA FOTO ]", accent, onDismiss = { styling = false }) { styled -> onChange(styled, src) }
    }
}

@Composable
fun PhotoFrame(photo: Bitmap?, placeholderIcon: String, accent: Color, size: Dp, onClick: (() -> Unit)? = null) {
    val shape = CutCornerShape(10.dp)
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(Sys.PanelDark)
            .border(1.5.dp, accent, shape)
            .let { if (onClick != null) it.clickableSfx(onClick) else it }
    ) {
        if (photo != null) Image(photo.asImageBitmap(), "Foto", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        else SysIcon(placeholderIcon, size = size * 0.5f, color = Sys.Muted, glow = accent)
        if (onClick != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp).size(26.dp).clip(RoundedCornerShape(13.dp))
                    .background(Sys.Bg.copy(alpha = 0.85f)).border(1.dp, accent, RoundedCornerShape(13.dp))
            ) { SysIcon("camera", size = 15.dp, color = accent) }
        }
    }
}

/** Escolha de estilo (Original, Anime, Sistema...) com prévia — os mesmos da foto do Jogador. */
@Composable
fun PhotoStyleDialog(source: Bitmap, title: String, accent: Color, onDismiss: () -> Unit, onUse: (Bitmap) -> Unit) {
    val styles = PhotoFilters.Style.entries
    var style by remember { mutableStateOf(styles.first()) }
    var result by remember { mutableStateOf<Bitmap?>(source) }
    var busy by remember { mutableStateOf(false) }
    val cache = remember { mutableMapOf<PhotoFilters.Style, Bitmap>() }
    LaunchedEffect(style) {
        cache[style]?.let { result = it; return@LaunchedEffect }
        busy = true
        val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { PhotoFilters.apply(source, style) }.getOrNull()
        }
        busy = false
        if (bmp != null) { cache[style] = bmp; result = bmp } else Game.notify("Não consegui aplicar esse estilo.")
    }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(Sys.PanelDark)
                .border(1.5.dp, accent, RoundedCornerShape(8.dp)).padding(16.dp)
        ) {
            Text(title, color = accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.size(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(6.dp)).background(Sys.Bg)
            ) {
                result?.let { Image(it.asImageBitmap(), "Prévia", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                if (busy) Box(Modifier.fillMaxSize().background(Sys.Bg.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent)
                }
            }
            Spacer(Modifier.size(10.dp))
            FlowChips { styles.forEach { s -> Chip(s.label, style == s, color = accent) { if (!busy) style = s } } }
            Text(style.description, color = Sys.Muted, fontSize = 12.sp)
            Spacer(Modifier.size(12.dp))
            SysButton("Usar este estilo", Modifier.fillMaxWidth().padding(bottom = 8.dp), color = accent, filled = true, enabled = !busy && result != null) {
                result?.let(onUse)
                onDismiss()
            }
            SysButton("Cancelar", Modifier.fillMaxWidth(), color = Sys.Muted) { onDismiss() }
        }
    }
}
