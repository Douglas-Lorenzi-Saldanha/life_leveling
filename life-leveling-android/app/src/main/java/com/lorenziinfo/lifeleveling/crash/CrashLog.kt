package com.lorenziinfo.lifeleveling.crash

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Relatório de travamento local.
 * Se o app fechar por erro, o motivo fica salvo num arquivo dentro do app
 * e aparece na próxima abertura. Nada é enviado para fora do celular:
 * o jogador decide se copia e manda o texto.
 */
object CrashLog {

    private const val FILE = "ultimo_erro.txt"
    private const val MAX_CHARS = 6000
    @Volatile private var installed = false

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching { File(app.filesDir, FILE).writeText(build(app, thread, error)) }
            previous?.uncaughtException(thread, error)
        }
    }

    internal fun build(context: Context?, thread: Thread, error: Throwable): String {
        val version = runCatching {
            context!!.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "?"
        val sw = StringWriter()
        error.printStackTrace(PrintWriter(sw))
        val trace = sw.toString().let { if (it.length > MAX_CHARS) it.take(MAX_CHARS) + "\n…(cortado)" else it }
        return buildString {
            appendLine("[SISTEMA] Relatório de erro — Life Leveling")
            appendLine("Quando: ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss"))}")
            appendLine("Versão do app: $version")
            appendLine("Aparelho: ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Linha de execução: ${thread.name}")
            appendLine()
            append(trace)
        }
    }

    /** Texto do último erro, ou null se o app não travou desde a última vez. */
    fun pending(context: Context): String? =
        runCatching { File(context.filesDir, FILE).takeIf { it.exists() }?.readText() }.getOrNull()

    fun clear(context: Context) {
        runCatching { File(context.filesDir, FILE).delete() }
    }
}
