package com.jarvis.app

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import java.nio.FloatBuffer

/** openWakeWord pipeline: audio -> mel frames -> embeddings -> "hey jarvis" score */
class WakeWord(private val context: Context) {
    private val env = OrtEnvironment.getEnvironment()
    private fun load(name: String) = env.createSession(context.assets.open(name).readBytes())
    private val mel = load("melspectrogram.onnx")
    private val embed = load("embedding_model.onnx")
    private val model = load("hey_jarvis_v0.1.onnx")
    private var tail = FloatArray(480)
    private val mels = ArrayDeque<FloatArray>()
    private val feats = ArrayDeque<FloatArray>()

    private fun <T> run(s: OrtSession, data: FloatArray, vararg shape: Long, read: (Any) -> T): T =
        OnnxTensor.createTensor(env, FloatBuffer.wrap(data), shape).use { t ->
            s.run(mapOf(s.inputNames.first() to t)).use { read(it[0].value) }
        }

    fun reset() { tail = FloatArray(480); mels.clear(); feats.clear() }

    /** Takes 1280 samples (80 ms at 16 kHz) */
    @Suppress("UNCHECKED_CAST")
    fun score(chunk: ShortArray): Float {
        val audio = tail + FloatArray(chunk.size) { chunk[it].toFloat() }
        tail = audio.copyOfRange(audio.size - 480, audio.size)
        run(mel, audio, 1L, audio.size.toLong()) { v ->
            (v as Array<Array<Array<FloatArray>>>)[0][0].forEach { row -> mels.addLast(FloatArray(32) { row[it] / 10f + 2f }) }
        }
        while (mels.size > 76) mels.removeFirst()
        if (mels.size < 76) return 0f
        val window = FloatArray(76 * 32) { mels[it / 32][it % 32] }
        feats.addLast(run(embed, window, 1L, 76L, 32L, 1L) { v ->
            (v as Array<Array<Array<FloatArray>>>)[0][0][0].copyOf()
        })
        while (feats.size > 16) feats.removeFirst()
        if (feats.size < 16) return 0f
        val input = FloatArray(16 * 96) { feats[it / 96][it % 96] }
        return run(model, input, 1L, 16L, 96L) { v -> (v as Array<FloatArray>)[0][0] }
    }
}
