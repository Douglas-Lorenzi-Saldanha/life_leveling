package com.lorenziinfo.lifeleveling.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.documentfile.provider.DocumentFile
import com.lorenziinfo.lifeleveling.data.Game
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import java.util.concurrent.Executors

/**
 * Save ligado a um arquivo (ex.: no Google Drive). O app lê o arquivo ao abrir e grava nele quando algo muda,
 * e quem leva para a nuvem é o próprio app do Drive. Assim o mesmo save vale no celular e no computador.
 *
 * Regras (iguais às da versão web):
 * - Ao abrir: se o arquivo for mais novo que a última sincronização, carrega ele.
 * - Mudou algo aqui: grava no arquivo 20 s depois (e ao sair do app), só se o conteúdo mudou.
 * - Os dois mudaram desde a última vez: vale o mais recente; o outro fica guardado como "cópia anterior".
 */
object LinkedSave {
    data class FileInfo(val text: String, val savedAt: Long, val by: String, val name: String, val level: Int)

    private const val WRITE_DELAY = 20_000L
    private lateinit var appContext: Context
    private val prefs by lazy { appContext.getSharedPreferences("linked_save", Context.MODE_PRIVATE) }
    private val main = Handler(Looper.getMainLooper())
    private val io = Executors.newSingleThreadExecutor()
    @Volatile private var suppress = false
    @Volatile private var pending = false

    var fileName by mutableStateOf<String?>(null)
        private set
    var lastSync by mutableStateOf(0L)
        private set
    var hasPrevious by mutableStateOf(false)
        private set
    /** Ao ligar a um save que já existe: o que tem no arquivo, para a pessoa escolher. */
    var choice by mutableStateOf<FileInfo?>(null)

    fun init(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        fileName = prefs.getString("name", null)
        lastSync = prefs.getLong("synced_at", 0)
        hasPrevious = prefs.getString("previous", null) != null
        Game.changeListener = { onLocalChange() }
    }

    val linked: Boolean get() = ::appContext.isInitialized && prefs.getString("uri", null) != null
    private fun uri(): Uri? = prefs.getString("uri", null)?.let(Uri::parse)

    /** Liga ao arquivo escolhido. [isNew] = arquivo acabou de ser criado (grava o save daqui nele). */
    fun link(context: Context, uri: Uri, isNew: Boolean) {
        init(context)
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }.onFailure { Game.notify("O app de arquivos não deixou guardar o acesso: talvez precise ligar de novo depois.") }
        val name = runCatching { DocumentFile.fromSingleUri(context, uri)?.name }.getOrNull() ?: "save"
        prefs.edit().putString("uri", uri.toString()).putString("name", name).putLong("synced_at", 0).putString("hash", "").apply()
        fileName = name
        lastSync = 0
        io.execute {
            if (isNew) {
                val ok = writeNow(force = true)
                Game.notifyAsync(if (ok) "Save ligado: $name. Agora ele se atualiza sozinho." else "Não consegui gravar nesse arquivo.")
            } else {
                val info = readFile()
                main.post {
                    when {
                        info == null -> { unlink(); Game.notify("Não consegui ler esse arquivo.") }
                        info.savedAt == 0L && info.level == 0 -> io.execute { writeNow(force = true); Game.notifyAsync("Save ligado: $name.") }
                        else -> choice = info
                    }
                }
            }
        }
    }

    /** Resposta da pergunta ao ligar: usar o save do arquivo ou o deste aparelho. */
    fun resolveChoice(useFile: Boolean) {
        val info = choice ?: return
        choice = null
        if (useFile) applyFile(info) else io.execute { writeNow(force = true); Game.notifyAsync("Arquivo atualizado com o save deste celular.") }
    }

    fun unlink() {
        uri()?.let { u -> runCatching { appContext.contentResolver.releasePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION) } }
        prefs.edit().remove("uri").remove("name").remove("synced_at").remove("hash").apply()
        fileName = null
        lastSync = 0
        main.removeCallbacks(writeRun)
        pending = false
    }

    private fun onLocalChange() {
        if (suppress || !linked) return
        prefs.edit().putLong("local_at", System.currentTimeMillis()).apply()
        pending = true
        main.removeCallbacks(writeRun)
        main.postDelayed(writeRun, WRITE_DELAY)
    }

    private val writeRun = Runnable { io.execute { writeNow() } }

    /** Ao sair do app: grava o que estiver pendente. */
    fun flush() {
        if (!linked || !pending) return
        main.removeCallbacks(writeRun)
        io.execute { writeNow() }
    }

    /** Ao abrir o app: confere se o arquivo tem um save mais novo. */
    fun syncOnOpen() {
        if (!linked) return
        io.execute {
            val info = readFile() ?: return@execute
            val synced = prefs.getLong("synced_at", 0)
            val localAt = prefs.getLong("local_at", 0)
            when {
                info.savedAt > synced && localAt > synced && localAt > info.savedAt -> {
                    // os dois mudaram e o daqui é mais novo: guarda o do arquivo e grava o daqui
                    keepPrevious(info.text)
                    writeNow(force = true)
                    Game.notifyAsync("Save do Drive e deste celular mudaram. Ficou o deste celular (mais novo); o outro está em \"cópia anterior\".")
                }
                info.savedAt > synced -> main.post { applyFile(info, conflict = localAt > synced) }
                localAt > synced -> writeNow()
            }
        }
    }

    private fun applyFile(info: FileInfo, conflict: Boolean = false) {
        keepPrevious(Game.exportJson())
        suppress = true
        val ok = try { Game.importJson(info.text, silent = true) } finally { suppress = false }
        if (!ok) { Game.notify("O arquivo de save está com problema. Nada foi trocado."); return }
        pending = false
        prefs.edit().putLong("synced_at", info.savedAt).putLong("local_at", info.savedAt).putString("hash", hashOf(Game.exportJson())).apply()
        lastSync = info.savedAt
        Game.notify(
            (if (conflict) "Os dois saves mudaram; ficou o mais novo. " else "") +
                "Save carregado do arquivo (${info.by}, ${fmt(info.savedAt)})."
        )
    }

    /** Volta para o save que estava antes da última troca. */
    fun restorePrevious() {
        val text = prefs.getString("previous", null) ?: return
        val now = Game.exportJson()
        suppress = true
        val ok = try { Game.importJson(text, silent = true) } finally { suppress = false }
        if (!ok) { Game.notify("A cópia anterior está com problema."); return }
        prefs.edit().putString("previous", now).apply()
        onLocalChange()
        Game.notify("Voltou para a cópia anterior. O arquivo será atualizado.")
    }

    private fun keepPrevious(text: String) {
        prefs.edit().putString("previous", text).apply()
        main.post { hasPrevious = true }
    }

    private fun hashOf(text: String): String =
        java.security.MessageDigest.getInstance("SHA-1").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }

    /** Grava o save no arquivo, com a hora e o aparelho. Pula se nada mudou desde a última gravação. */
    private fun writeNow(force: Boolean = false): Boolean = runCatching {
        val u = uri() ?: return false
        val body = Game.exportJson()
        val hash = hashOf(body)
        pending = false
        if (!force && hash == prefs.getString("hash", "")) return true
        val now = System.currentTimeMillis()
        val text = "{\"savedAt\":$now,\"savedBy\":\"Android\"," + body.trim().removePrefix("{")
        val out = runCatching { appContext.contentResolver.openOutputStream(u, "wt") }.getOrNull()
            ?: appContext.contentResolver.openOutputStream(u, "w") ?: return false
        out.use { it.write(text.toByteArray()) }
        prefs.edit().putLong("synced_at", now).putLong("local_at", now).putString("hash", hash).apply()
        main.post { lastSync = now }
        true
    }.getOrDefault(false)

    private fun readFile(): FileInfo? = runCatching {
        val u = uri() ?: return null
        val text = appContext.contentResolver.openInputStream(u)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return null
        if (text.isBlank()) return FileInfo("", 0, "", "", 0)
        val obj = Game.json.parseToJsonElement(text.trim()).jsonObject
        val player = obj["player"]?.jsonObject
        FileInfo(
            text,
            obj["savedAt"]?.jsonPrimitive?.long ?: 0L,
            obj["savedBy"]?.jsonPrimitive?.content ?: "backup",
            player?.get("name")?.jsonPrimitive?.content ?: "",
            player?.get("level")?.jsonPrimitive?.int ?: 0
        )
    }.getOrNull()

    fun fmt(ms: Long): String = if (ms <= 0) "nunca" else
        java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm"))
}
