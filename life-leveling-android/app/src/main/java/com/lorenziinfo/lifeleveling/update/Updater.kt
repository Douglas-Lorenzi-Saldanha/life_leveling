package com.lorenziinfo.lifeleveling.update

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.pm.PackageInfoCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Atualização pelo próprio app: procura a versão mais nova na página de Releases
 * do GitHub, baixa o APK e abre o instalador do Android (que instala por cima,
 * mantendo o progresso, porque todas as versões usam a mesma chave).
 */
object Updater {
    private const val API = "https://api.github.com/repos/Douglas-Lorenzi-Saldanha/life_leveling/releases?per_page=10"
    private const val ALLOWED = "https://github.com/Douglas-Lorenzi-Saldanha/life_leveling/releases/download/"
    private const val FILE = "LifeLeveling.apk"

    data class Release(val versionCode: Long, val name: String, val notes: String, val apkUrl: String)

    /** Versão nova encontrada (mostra a janela de atualização quando não é nula). */
    var available by mutableStateOf<Release?>(null)
    var checking by mutableStateOf(false)

    /** Procura atualização; [manual] = o jogador tocou em "Procurar". Retorna uma mensagem para mostrar. */
    suspend fun check(context: Context, manual: Boolean): String? {
        checking = true
        val r = latest()
        checking = false
        return when {
            r == null -> if (manual) "Não consegui consultar o GitHub. Verifique a internet." else null
            r.versionCode > currentVersionCode(context) -> { available = r; null }
            else -> if (manual) "Você já está na versão mais nova." else null
        }
    }

    fun currentVersionCode(context: Context): Long =
        PackageInfoCompat.getLongVersionCode(context.packageManager.getPackageInfo(context.packageName, 0))

    fun currentVersionName(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

    /** Busca a versão oficial mais nova (ignora versões de teste). */
    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        runCatching {
            val conn = URL(API).openConnection() as HttpURLConnection
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            Json.parseToJsonElement(body).jsonArray.mapNotNull { el ->
                val o = el.jsonObject
                val tag = o["tag_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                val name = o["name"]?.jsonPrimitive?.content ?: tag
                if (!tag.startsWith("android-v") || name.contains("teste")) return@mapNotNull null
                val code = tag.substringAfterLast('.').toLongOrNull() ?: return@mapNotNull null
                val url = o["assets"]?.jsonArray
                    ?.map { it.jsonObject["browser_download_url"]?.jsonPrimitive?.content ?: "" }
                    ?.firstOrNull { it.startsWith(ALLOWED) && it.endsWith(".apk") }
                    ?: return@mapNotNull null
                val notes = o["body"]?.jsonPrimitive?.content ?: ""
                Release(code, name, notes, url)
            }.maxByOrNull { it.versionCode }
        }.getOrNull()
    }

    /** O Android exige permitir "instalar apps desconhecidos" para este app (uma vez só). */
    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        context.startActivity(
            Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private var receiver: BroadcastReceiver? = null

    /** Baixa o APK (com notificação de progresso) e abre o instalador ao terminar. */
    fun download(context: Context, release: Release, onError: (String) -> Unit) {
        if (!release.apkUrl.startsWith(ALLOWED)) return onError("Endereço de download inválido.")
        val app = context.applicationContext
        runCatching {
            val dm = app.getSystemService(DownloadManager::class.java)
            File(app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FILE).delete()
            val req = DownloadManager.Request(Uri.parse(release.apkUrl))
                .setTitle("Life Leveling ${release.name.removePrefix("Life Leveling ")}")
                .setDescription("Baixando atualização do Sistema")
                .setMimeType("application/vnd.android.package-archive")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalFilesDir(app, Environment.DIRECTORY_DOWNLOADS, FILE)
            val id = dm.enqueue(req)

            receiver?.let { runCatching { app.unregisterReceiver(it) } }
            val r = object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    if (i.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1) != id) return
                    runCatching { app.unregisterReceiver(this) }
                    receiver = null
                    val uri = dm.getUriForDownloadedFile(id) ?: return onError("O download falhou. Tente de novo.")
                    val install = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { app.startActivity(install) }.onFailure { onError("Não consegui abrir o instalador.") }
                }
            }
            receiver = r
            ContextCompat.registerReceiver(
                app, r, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE), ContextCompat.RECEIVER_EXPORTED
            )
        }.onFailure { onError("Não consegui iniciar o download.") }
    }
}
