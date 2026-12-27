package com.lohmse.tatatasta

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class WordStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val words = JSONObject(prefs.getString(KEY_WORDS, null) ?: "{}")
    private val tapOffsets = JSONObject(prefs.getString(KEY_OFFSETS, null) ?: "{}")
    private val bigrams = JSONObject(prefs.getString(KEY_BIGRAMS, null) ?: "{}")
    private var lastWord: String = prefs.getString(KEY_LAST_WORD, null) ?: ""
    private var componentCache: List<Pair<String, Int>>? = null

    @Synchronized
    fun addWord(word: String, weight: Int = 1) {
        val normalized = word.trim().lowercase()
        if (normalized.length < 2 || normalized.none { it.isLetter() }) return
        words.put(normalized, words.optInt(normalized, 0) + weight)
        if (words.length() > MAX_WORDS) evictLeastUsed()
        if (lastWord.isNotEmpty()) {
            val followers = bigrams.optJSONObject(lastWord) ?: JSONObject()
            followers.put(normalized, followers.optInt(normalized, 0) + weight)
            bigrams.put(lastWord, followers)
        }
        lastWord = normalized
        prefs.edit()
            .putString(KEY_WORDS, words.toString())
            .putString(KEY_BIGRAMS, bigrams.toString())
            .putString(KEY_LAST_WORD, lastWord)
            .apply()
    }

    @Synchronized
    fun contextSuggestions(previousWord: String, limit: Int): List<String> {
        val followers = bigrams.optJSONObject(previousWord.lowercase()) ?: return emptyList()
        return followers.keys().asSequence()
            .map { it to followers.optInt(it, 0) }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
            .toList()
    }

    @Synchronized
    fun resetContext() {
        lastWord = ""
        prefs.edit().putString(KEY_LAST_WORD, "").apply()
    }

    @Synchronized
    fun compoundSuggestions(prefix: String, limit: Int): List<String> {
        if (prefix.length < MIN_COMPOUND_PREFIX) return emptyList()
        val p = prefix.lowercase()
        val components = componentCache ?: buildComponentCache().also { componentCache = it }
        if (components.isEmpty()) return emptyList()
        val scores = HashMap<String, Double>()
        for ((c1, n1) in components) {
            if (!(p.startsWith(c1) || c1.startsWith(p))) continue
            val rest = p.drop(c1.length)
            for (form in FUGEN_FORMS) {
                if (!rest.startsWith(form)) continue
                val remainder = rest.drop(form.length)
                for ((c2, n2) in components) {
                    if (c2 == c1 || !c2.startsWith(remainder)) continue
                    val candidate = c1 + form + c2
                    if (candidate.length <= p.length || !candidate.startsWith(p)) continue
                    val score = Math.log((n1 + 1).toDouble()) + Math.log((n2 + 1).toDouble())
                    if (score > (scores[candidate] ?: Double.MIN_VALUE)) scores[candidate] = score
                }
            }
        }
        return scores.entries
            .sortedByDescending { it.value }
            .take(limit)
            .map { it.key }
    }

    private fun buildComponentCache(): List<Pair<String, Int>> {
        componentCache = words.keys().asSequence()
            .map { it to words.optInt(it, 0) }
            .filter { it.first.length in 2..12 && it.second >= 2 }
            .sortedByDescending { it.second }
            .take(MAX_COMPONENTS)
            .toList()
        return componentCache!!
    }

    @Synchronized
    fun suggestions(prefix: String, limit: Int): List<String> {
        val p = prefix.lowercase()
        return words.keys().asSequence()
            .filter { it.startsWith(p) && it.length > p.length }
            .map { it to words.optInt(it, 0) }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.first }
            .toList()
    }

    @Synchronized
    fun recordTap(code: Int, dx: Float, dy: Float) {
        val key = code.toString()
        val entry = tapOffsets.optJSONArray(key) ?: JSONArray()
        val count = entry.optInt(2, 0) + 1
        tapOffsets.put(key, JSONArray()
            .put(entry.optDouble(0, 0.0) + dx)
            .put(entry.optDouble(1, 0.0) + dy)
            .put(count))
        prefs.edit().putString(KEY_OFFSETS, tapOffsets.toString()).apply()
    }

    @Synchronized
    fun tapOffset(code: Int): Pair<Float, Float>? {
        val entry = tapOffsets.optJSONArray(code.toString()) ?: return null
        val count = entry.optInt(2, 0)
        if (count < MIN_TAPS_FOR_OFFSET) return null
        return (entry.optDouble(0, 0.0) / count).toFloat() to (entry.optDouble(1, 0.0) / count).toFloat()
    }

    private fun evictLeastUsed() {
        var worstKey: String? = null
        var worstCount = Int.MAX_VALUE
        for (key in words.keys()) {
            val count = words.optInt(key, 0)
            if (count < worstCount) {
                worstCount = count
                worstKey = key
            }
        }
        worstKey?.let { words.remove(it) }
    }

    companion object {
        private const val PREFS_NAME = "tatatasta_learned"
        private const val KEY_WORDS = "words"
        private const val KEY_OFFSETS = "tap_offsets"
        private const val KEY_BIGRAMS = "bigrams"
        private const val KEY_LAST_WORD = "last_word"
        private const val MAX_WORDS = 5000
        private const val MIN_TAPS_FOR_OFFSET = 5
        private const val MIN_COMPOUND_PREFIX = 4
        private const val MAX_COMPONENTS = 400
        private val FUGEN_FORMS = listOf("", "s", "es", "en", "n", "er", "ns")
    }
}
