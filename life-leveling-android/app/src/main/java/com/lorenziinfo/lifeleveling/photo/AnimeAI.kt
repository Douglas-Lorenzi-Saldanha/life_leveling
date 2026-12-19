package com.lorenziinfo.lifeleveling.photo

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import java.nio.FloatBuffer

/**
 * "Anime IA": redesenha o retrato como anime usando a rede AnimeGAN2 (Face Portrait v2,
 * de Bryan Lee, licença MIT), rodando 100% no celular com o ONNX Runtime.
 * A foto não sai do aparelho.
 */
object AnimeAI {
    private const val MODEL = "anime_face_v2.onnx"
    private const val SIZE = 512
    private var session: OrtSession? = null

    private fun session(context: Context): OrtSession {
        session?.let { return it }
        val env = OrtEnvironment.getEnvironment()
        val bytes = context.assets.open(MODEL).use { it.readBytes() }
        val opts = OrtSession.SessionOptions().apply { setIntraOpNumThreads(4) }
        return env.createSession(bytes, opts).also { session = it }
    }

    /** Roda o modelo (leva alguns segundos; chame fora da thread principal). */
    fun stylize(context: Context, src: Bitmap): Bitmap {
        val bmp = Bitmap.createScaledBitmap(src, SIZE, SIZE, true)
        val n = SIZE * SIZE
        val px = IntArray(n)
        bmp.getPixels(px, 0, SIZE, 0, 0, SIZE, SIZE)

        // Entrada: [1, 3, 512, 512] com valores de -1 a 1
        val input = FloatBuffer.allocate(3 * n)
        for (c in 0 until 3) for (i in 0 until n) {
            val v = when (c) {
                0 -> Color.red(px[i])
                1 -> Color.green(px[i])
                else -> Color.blue(px[i])
            }
            input.put(v / 127.5f - 1f)
        }
        input.rewind()

        val env = OrtEnvironment.getEnvironment()
        val sess = session(context)
        OnnxTensor.createTensor(env, input, longArrayOf(1, 3, SIZE.toLong(), SIZE.toLong())).use { tensor ->
            sess.run(mapOf("input" to tensor)).use { result ->
                val out = (result[0] as OnnxTensor).floatBuffer
                val pixels = IntArray(n)
                for (i in 0 until n) {
                    fun ch(c: Int) = (((out.get(c * n + i) + 1f) * 127.5f).toInt()).coerceIn(0, 255)
                    pixels[i] = Color.rgb(ch(0), ch(1), ch(2))
                }
                return Bitmap.createBitmap(pixels, SIZE, SIZE, Bitmap.Config.ARGB_8888)
            }
        }
    }
}
