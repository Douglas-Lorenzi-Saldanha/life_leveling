package com.lorenziinfo.lifeleveling.backup

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.lorenziinfo.lifeleveling.data.Game
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.security.SecureRandom
import java.time.LocalDate
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Backup do progresso:
 *  - com senha opcional (criptografia AES-256-GCM, chave derivada da senha com PBKDF2);
 *  - automático, uma vez por dia, numa pasta escolhida pelo jogador (guarda os 7 últimos).
 *
 * As configurações daqui ficam num arquivo separado ("deste aparelho"), fora do backup.
 */
object Backup {
    private const val PREFS = "life_leveling_device"
    private const val MARK = "lifeLevelingBackup"
    private const val ITERATIONS = 120_000

    private lateinit var prefs: SharedPreferences

    var hasPassword by mutableStateOf(false)
        private set
    var autoEnabled by mutableStateOf(false)
        private set
    var folderName by mutableStateOf<String?>(null)
        private set
    var lastAuto by mutableLongStateOf(0L)
        private set

    fun init(context: Context) {
        if (::prefs.isInitialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        hasPassword = !prefs.getString("password", null).isNullOrEmpty()
        autoEnabled = prefs.getBoolean("auto", false)
        folderName = prefs.getString("folder_name", null)
        lastAuto = prefs.getLong("last_auto", 0L)
    }

    // ------------------------------------------------------------------ senha

    fun setPassword(password: String?) {
        prefs.edit().putString("password", password?.takeIf { it.isNotEmpty() }).apply()
        hasPassword = !password.isNullOrEmpty()
    }

    private fun password(): String? = prefs.getString("password", null)?.takeIf { it.isNotEmpty() }

    private fun key(password: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }

    fun encrypt(plain: String, password: String): String {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        val data = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
        val b64 = Base64.getEncoder()
        return JsonObject(
            mapOf(
                MARK to JsonPrimitive(2),
                "salt" to JsonPrimitive(b64.encodeToString(salt)),
                "iv" to JsonPrimitive(b64.encodeToString(iv)),
                "data" to JsonPrimitive(b64.encodeToString(data))
            )
        ).toString()
    }

    fun isEncrypted(text: String): Boolean = text.contains("\"$MARK\"")

    /** Devolve o texto original, ou null se a senha estiver errada. */
    fun decrypt(text: String, password: String): String? = runCatching {
        val o = Json.parseToJsonElement(text).jsonObject
        val b64 = Base64.getDecoder()
        val salt = b64.decode(o["salt"]!!.jsonPrimitive.content)
        val iv = b64.decode(o["iv"]!!.jsonPrimitive.content)
        val data = b64.decode(o["data"]!!.jsonPrimitive.content)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
        String(cipher.doFinal(data), Charsets.UTF_8)
    }.getOrNull()

    /** Conteúdo do backup: criptografado se houver senha. */
    fun content(): String {
        val plain = Game.exportJson()
        val pw = password() ?: return plain
        return encrypt(plain, pw)
    }

    fun fileName(prefix: String = "life-leveling-backup"): String = "$prefix-${LocalDate.now()}.json"

    // ------------------------------------------------------ backup automático

    fun setFolder(context: Context, uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        val name = DocumentFile.fromTreeUri(context, uri)?.name ?: "pasta escolhida"
        prefs.edit().putString("folder", uri.toString()).putString("folder_name", name).putBoolean("auto", true).apply()
        folderName = name
        autoEnabled = true
    }

    fun setAuto(on: Boolean) {
        prefs.edit().putBoolean("auto", on).apply()
        autoEnabled = on
    }

    /** Faz o backup automático se estiver ligado e já tiver passado um dia. */
    fun autoIfDue(context: Context): Boolean {
        init(context)
        if (!autoEnabled) return false
        if (System.currentTimeMillis() - lastAuto < 20 * 3_600_000L) return false
        return autoNow(context)
    }

    /** Grava o backup na pasta escolhida e apaga os automáticos mais antigos (fica com 7). */
    fun autoNow(context: Context): Boolean = runCatching {
        init(context)
        val uri = Uri.parse(prefs.getString("folder", null) ?: return false)
        val dir = DocumentFile.fromTreeUri(context, uri) ?: return false
        val name = fileName("life-leveling-auto")
        dir.findFile(name)?.delete()
        val file = dir.createFile("application/json", name) ?: return false
        context.contentResolver.openOutputStream(file.uri)?.use { it.write(content().toByteArray()) } ?: return false
        dir.listFiles()
            .filter { (it.name ?: "").startsWith("life-leveling-auto-") }
            .sortedByDescending { it.name }
            .drop(7)
            .forEach { it.delete() }
        lastAuto = System.currentTimeMillis()
        prefs.edit().putLong("last_auto", lastAuto).apply()
        true
    }.getOrDefault(false)

    /** Cria o arquivo de backup e abre o "Compartilhar" (ex.: Salvar no Drive, WhatsApp). */
    private fun shareIntent(context: Context): Intent {
        val dir = File(context.cacheDir, "camera").also { it.mkdirs() }
        val file = File(dir, fileName())
        file.writeText(content())
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        return Intent(Intent.ACTION_SEND)
            .setType("application/json")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TITLE, file.name)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    fun share(context: Context) {
        context.startActivity(Intent.createChooser(shareIntent(context), "Enviar backup para...").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Abre direto o "Salvar no Drive" do app Google Drive. Sem o app, cai no compartilhar normal. */
    fun saveToDrive(context: Context) {
        val drive = shareIntent(context).setPackage("com.google.android.apps.docs").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(drive)
        } catch (e: android.content.ActivityNotFoundException) {
            Game.notify("Não achei o app Google Drive. Escolha onde salvar.")
            share(context)
        }
    }
}
