package com.lorenziinfo.lifeleveling.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.lorenziinfo.lifeleveling.data.Game
import java.io.File
import java.io.FileOutputStream

/** Foto de perfil numa moldura de "janela de status", com cantoneiras. */
@Composable
fun AvatarFrame(size: Int, onClick: () -> Unit) {
    val version = Game.data.settings.avatarVersion
    val image: ImageBitmap? = remember(version) { loadAvatar() }
    val accent = Sys.Blue
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size.dp)
            .clickableSfx(onClick)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .padding(5.dp)
                .fillMaxSize()
                .clip(RoundedCornerShape(4.dp))
                .background(Sys.PanelDark)
                .border(1.dp, Sys.BlueDim, RoundedCornerShape(4.dp))
        ) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = "Foto de perfil",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("?", color = Sys.Blue, fontSize = 36.sp)
                    Text("foto", color = Sys.Muted, fontSize = 11.sp)
                }
            }
        }
        // Cantoneiras da moldura
        Canvas(Modifier.fillMaxSize()) {
            val l = this.size.width * 0.22f
            val w = 3.dp.toPx()
            val max = this.size.width
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                drawLine(accent, Offset(x, y), Offset(x + dx * l, y), w)
                drawLine(accent, Offset(x, y), Offset(x, y + dy * l), w)
            }
            corner(0f, 0f, 1f, 1f)
            corner(max, 0f, -1f, 1f)
            corner(0f, max, 1f, -1f)
            corner(max, max, -1f, -1f)
        }
    }
}

private fun loadAvatar(): ImageBitmap? = runCatching {
    val f = Game.avatarFile()
    if (!f.exists()) null else BitmapFactory.decodeFile(f.path)?.asImageBitmap()
}.getOrNull()

/** Menu para tirar foto, escolher da galeria ou remover. */
@Composable
fun AvatarMenu(onDismiss: () -> Unit) {
    var styling by remember { androidx.compose.runtime.mutableStateOf(false) }
    if (styling) {
        AvatarStyleDialog(onDismiss = { styling = false; onDismiss() })
        return
    }
    val context = LocalContext.current
    val cameraFile = remember { File(context.cacheDir, "camera/foto.jpg").also { it.parentFile?.mkdirs() } }
    val cameraUri = remember { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cameraFile) }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) saveAvatar(context, cameraUri)
        onDismiss()
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) saveAvatar(context, uri)
        onDismiss()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Sys.PanelDark,
        title = { Text("Foto do caçador", color = Sys.Blue) },
        text = {
            Column {
                SysButton("📷  Tirar foto", Modifier.fillMaxWidth().padding(bottom = 8.dp), filled = true) {
                    runCatching { takePicture.launch(cameraUri) }
                        .onFailure { Game.notify("Não encontrei um app de câmera.") }
                }
                SysButton("🖼  Escolher da galeria", Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                    pickImage.launch("image/*")
                }
                if (Game.avatarFile().exists()) {
                    SysButton("✨ Aplicar estilo anime", Modifier.fillMaxWidth().padding(bottom = 8.dp), color = Sys.Gold, filled = true) {
                        styling = true
                    }
                    SysButton("Remover foto", Modifier.fillMaxWidth(), color = Sys.Red) {
                        Game.removeAvatar()
                        onDismiss()
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Fechar", color = Sys.Muted) } }
    )
}

/** Botões de câmera e galeria direto na tela (usado na boas-vindas). */
@Composable
fun AvatarButtons() {
    val context = LocalContext.current
    val cameraFile = remember { File(context.cacheDir, "camera/foto.jpg").also { it.parentFile?.mkdirs() } }
    val cameraUri = remember { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cameraFile) }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) saveAvatar(context, cameraUri)
    }
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) saveAvatar(context, uri)
    }
    androidx.compose.foundation.layout.Row(
        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        SysButton("📷 Tirar foto", Modifier.weight(1f), filled = true) {
            runCatching { takePicture.launch(cameraUri) }.onFailure { Game.notify("Não encontrei um app de câmera.") }
        }
        SysButton("🖼 Galeria", Modifier.weight(1f)) { pickImage.launch("image/*") }
    }
}

/** Lê a imagem, corta em quadrado, reduz para 768 px e salva como a foto de perfil. */
private fun saveAvatar(context: Context, uri: Uri) {
    val ok = runCatching {
        val bmp: Bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // ImageDecoder já corrige a rotação da foto (EXIF).
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val w = info.size.width
                val h = info.size.height
                val scale = 768f / maxOf(w, h)
                if (scale < 1f) decoder.setTargetSize((w * scale).toInt(), (h * scale).toInt())
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
            context.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, opts) }!!
        }
        val side = minOf(bmp.width, bmp.height)
        val square = Bitmap.createBitmap(bmp, (bmp.width - side) / 2, (bmp.height - side) / 2, side, side)
        FileOutputStream(Game.avatarFile()).use { square.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        FileOutputStream(Game.avatarOriginalFile()).use { square.compress(Bitmap.CompressFormat.JPEG, 92, it) }
    }.isSuccess
    if (ok) {
        Game.avatarChanged()
        Game.notify("Foto de perfil atualizada.")
    } else {
        Game.notify("Não consegui carregar essa imagem.")
    }
}

/** Escolha de estilo da foto: Original, Anime, Sistema, Monarca, Mangá e Anime IA, com prévia. */
@Composable
fun AvatarStyleDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val styles = com.lorenziinfo.lifeleveling.photo.PhotoFilters.Style.entries
    val original: Bitmap? = remember {
        runCatching {
            val f = if (Game.avatarOriginalFile().exists()) Game.avatarOriginalFile() else Game.avatarFile()
            BitmapFactory.decodeFile(f.path)
        }.getOrNull()
    }
    var style by remember { androidx.compose.runtime.mutableStateOf(styles.first()) }
    var result by remember { androidx.compose.runtime.mutableStateOf(original) }
    var busy by remember { androidx.compose.runtime.mutableStateOf(false) }
    val cache = remember { mutableMapOf<com.lorenziinfo.lifeleveling.photo.PhotoFilters.Style, Bitmap>() }

    androidx.compose.runtime.LaunchedEffect(style) {
        val src = original ?: return@LaunchedEffect
        cache[style]?.let { result = it; return@LaunchedEffect }
        busy = true
        val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                if (style == com.lorenziinfo.lifeleveling.photo.PhotoFilters.Style.ANIME_IA) {
                    com.lorenziinfo.lifeleveling.photo.AnimeAI.stylize(context, src)
                } else {
                    com.lorenziinfo.lifeleveling.photo.PhotoFilters.apply(src, style)
                }
            }.getOrNull()
        }
        busy = false
        if (bmp != null) {
            cache[style] = bmp
            result = bmp
        } else {
            Game.notify("Não consegui aplicar esse estilo.")
        }
    }

    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Sys.PanelDark)
                .border(1.5.dp, Sys.Blue, RoundedCornerShape(8.dp))
                .padding(16.dp)
        ) {
            Text("[ ESTILO DO JOGADOR ]", color = Sys.Blue, fontSize = 13.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
            androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .androidxAspectSquare()
                    .clip(RoundedCornerShape(6.dp))
                    .background(Sys.Bg)
                    .border(1.dp, Sys.BlueDim, RoundedCornerShape(6.dp))
            ) {
                val img = result
                if (img != null) {
                    Image(bitmap = img.asImageBitmap(), contentDescription = "Prévia", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Text("Coloque uma foto primeiro", color = Sys.Muted)
                }
                if (busy) {
                    Box(Modifier.fillMaxSize().background(Sys.Bg.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            androidx.compose.material3.CircularProgressIndicator(color = Sys.Blue)
                            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
                            Text(
                                if (style == com.lorenziinfo.lifeleveling.photo.PhotoFilters.Style.ANIME_IA) "A IA está desenhando..." else "Aplicando estilo...",
                                color = Sys.Text, fontSize = 13.sp
                            )
                        }
                    }
                }
            }
            androidx.compose.foundation.layout.Spacer(Modifier.size(10.dp))
            FlowChips {
                styles.forEach { s -> Chip(s.label, style == s, color = if (s.name == "ANIME_IA") Sys.Gold else Sys.Blue) { if (!busy) style = s } }
            }
            Text(style.description, color = Sys.Muted, fontSize = 12.sp)
            if (style == com.lorenziinfo.lifeleveling.photo.PhotoFilters.Style.ANIME_IA) {
                Text("Funciona melhor com selfie de frente e bem iluminada. Tudo roda no celular: a foto não sai do aparelho.", color = Sys.Muted, fontSize = 11.sp)
            }
            androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
            SysButton("Usar este estilo", Modifier.fillMaxWidth().padding(bottom = 8.dp), filled = true, enabled = !busy && result != null) {
                val img = result
                if (img != null) {
                    runCatching {
                        FileOutputStream(Game.avatarFile()).use { img.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                    }
                    Game.avatarChanged()
                    com.lorenziinfo.lifeleveling.timer.Sfx.play(com.lorenziinfo.lifeleveling.timer.Sfx.Sound.COMPLETE)
                    Game.notify(if (style == com.lorenziinfo.lifeleveling.photo.PhotoFilters.Style.ORIGINAL) "Foto original restaurada." else "Estilo ${style.label} aplicado.")
                }
                onDismiss()
            }
            SysButton("Cancelar", Modifier.fillMaxWidth(), color = Sys.Muted) { onDismiss() }
        }
    }
}

private fun Modifier.androidxAspectSquare(): Modifier = this.then(Modifier.aspectRatio(1f))
