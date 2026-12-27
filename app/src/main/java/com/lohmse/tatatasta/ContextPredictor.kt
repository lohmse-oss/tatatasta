package com.lohmse.tatatasta

import android.content.Context
import org.tensorflow.lite.Interpreter
import java.io.File

interface ContextPredictor {
    fun predict(contextWords: List<String>, candidates: List<String>, limit: Int): List<String>
}

class NGramPredictor(private val wordStore: WordStore) : ContextPredictor {
    override fun predict(contextWords: List<String>, candidates: List<String>, limit: Int): List<String> {
        val previous = contextWords.lastOrNull()?.lowercase().orEmpty()
        val fromContext = wordStore.contextSuggestions(previous, limit)
        val fromCandidates = candidates.filter { c -> fromContext.contains(c) }
        return (fromContext + fromCandidates + candidates).distinct().take(limit)
    }
}

class TfliteContextPredictor(
    private val context: Context,
    private val fallback: ContextPredictor
) : ContextPredictor {

    private var interpreter: Interpreter? = null
    private var loadAttempted = false

    override fun predict(contextWords: List<String>, candidates: List<String>, limit: Int): List<String> {
        if (candidates.isEmpty()) return emptyList()
        val interpreter = getInterpreter() ?: return fallback.predict(contextWords, candidates, limit)
        return try {
            val input = Array(1) { FloatArray(CONTEXT_SIZE) }
            contextWords.takeLast(CONTEXT_SIZE).forEachIndexed { index, word ->
                input[0][index] = (word.hashCode() % 1000) / 1000f
            }
            val output = Array(1) { FloatArray(candidates.size) }
            interpreter.run(input, output)
            candidates.zip(output[0].toList())
                .sortedByDescending { it.second }
                .take(limit)
                .map { it.first }
        } catch (e: Exception) {
            fallback.predict(contextWords, candidates, limit)
        }
    }

    private fun getInterpreter(): Interpreter? {
        if (loadAttempted) return interpreter
        loadAttempted = true
        interpreter = try {
            val modelFile = File(context.cacheDir, "next_word.tflite")
            context.assets.open(MODEL_ASSET).use { input -> input.copyTo(modelFile.outputStream()) }
            Interpreter(modelFile)
        } catch (e: Exception) {
            null
        }
        return interpreter
    }

    companion object {
        private const val MODEL_ASSET = "models/next_word.tflite"
        private const val CONTEXT_SIZE = 16
    }
}
