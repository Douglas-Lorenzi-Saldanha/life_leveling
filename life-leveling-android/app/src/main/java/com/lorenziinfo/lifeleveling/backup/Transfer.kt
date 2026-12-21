package com.lorenziinfo.lifeleveling.backup

import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Transferência do progresso por QR code (celular → computador/iPhone), sem internet e sem servidor.
 *
 * O backup completo é comprimido (deflate), criptografado com AES-256-GCM usando um código de 6 letras
 * que só aparece na tela de quem envia, e dividido em vários QR codes que passam em sequência.
 * Quem recebe lê os QR codes com a câmera e digita o código. Formato de cada QR:
 *   LLT1:<sessão>:<parte>:<total>:<pedaço em base64>
 * Pacote (antes do base64): sal(16) + iv(12) + dados criptografados. O mesmo formato existe na versão web.
 */
object Transfer {
    const val PREFIX = "LLT1"
    const val CHUNK = 380
    private const val ITERATIONS = 120_000
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    class Session(val code: String, val frames: List<String>)

    fun newCode(rnd: SecureRandom = SecureRandom()): String = (1..6).map { ALPHABET[rnd.nextInt(ALPHABET.length)] }.joinToString("")

    private fun key(code: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(code.uppercase().toCharArray(), salt, ITERATIONS, 256)
        return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
    }

    fun deflate(bytes: ByteArray): ByteArray {
        val d = Deflater(Deflater.BEST_COMPRESSION, true)
        d.setInput(bytes); d.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return out.toByteArray()
    }

    fun inflate(bytes: ByteArray): ByteArray {
        val i = Inflater(true)
        i.setInput(bytes)
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (!i.finished()) {
            val n = i.inflate(buf)
            if (n == 0 && (i.needsInput() || i.needsDictionary())) break
            out.write(buf, 0, n)
        }
        i.end()
        return out.toByteArray()
    }

    /** Monta os QR codes a partir do JSON do backup. */
    fun encode(json: String, code: String = newCode()): Session {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(code, salt), GCMParameterSpec(128, iv))
        val packet = salt + iv + cipher.doFinal(deflate(json.toByteArray(Charsets.UTF_8)))
        val b64 = Base64.getEncoder().encodeToString(packet)
        val parts = b64.chunked(CHUNK)
        val sid = (1..4).map { "0123456789abcdef"[rnd.nextInt(16)] }.joinToString("")
        return Session(code, parts.mapIndexed { i, p -> "$PREFIX:$sid:${i + 1}:${parts.size}:$p" })
    }

    /** Junta os QR codes lidos e devolve o JSON, ou null se faltar parte ou o código estiver errado. */
    fun decode(frames: Collection<String>, code: String): String? = runCatching {
        val parsed = frames.mapNotNull { f ->
            val p = f.split(":", limit = 5)
            if (p.size == 5 && p[0] == PREFIX) Triple(p[1], p[2].toInt() to p[3].toInt(), p[4]) else null
        }
        val sid = parsed.first().first
        val same = parsed.filter { it.first == sid }.associate { it.second.first to it.third }
        val total = parsed.first().second.second
        if ((1..total).any { it !in same }) return null
        val packet = Base64.getDecoder().decode((1..total).joinToString("") { same.getValue(it) })
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(code, packet.copyOfRange(0, 16)), GCMParameterSpec(128, packet.copyOfRange(16, 28)))
        String(inflate(cipher.doFinal(packet.copyOfRange(28, packet.size))), Charsets.UTF_8)
    }.getOrNull()
}
