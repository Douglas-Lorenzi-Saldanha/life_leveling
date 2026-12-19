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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
    }.isSuccess
    if (ok) {
        Game.avatarChanged()
        Game.notify("Foto de perfil atualizada.")
    } else {
        Game.notify("Não consegui carregar essa imagem.")
    }
}
