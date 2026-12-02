package com.luma.features.keyboard.model

import java.io.File

/** Gives up to three completions for the word being typed. */
interface SuggestionEngine {
    fun suggestionsFor(prefix: String): List<String>

    /** Records a finished word. */
    fun learn(word: String)

    fun clear()

    /** Persists what was learned, if the engine stores anything. */
    fun flush()
}

/**
 * Suggestions from the user's own committed words only: a bounded frequency list kept
 * in a plain file in Luma's private storage. No dictionary, no network, no account —
 * and it only ever runs when the user has switched learning on.
 */
class LearnedWordSuggestionEngine(private val file: File?, private val maxWords: Int = 2_000) : SuggestionEngine {

    private val counts: LinkedHashMap<String, Int> = LinkedHashMap()

    @Volatile
    private var loaded = false

    private fun ensureLoaded() {
        if (loaded) return
        loaded = true
        val lines = file?.takeIf { it.exists() }?.useLines { it.toList() } ?: return
        lines.forEach { line ->
            val word = line.substringBefore(' ')
            val count = line.substringAfter(' ', "0").toIntOrNull() ?: return@forEach
            if (isLearnable(word)) counts[word] = count
        }
    }

    override fun suggestionsFor(prefix: String): List<String> {
        ensureLoaded()
        val needle = prefix.lowercase()
        if (needle.length < 2) return emptyList()
        return counts.entries
            .filter { it.key.startsWith(needle) && it.key != needle }
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .take(3)
            .map { it.key }
    }

    override fun learn(word: String) {
        ensureLoaded()
        if (!isLearnable(word)) return
        val key = word.lowercase()
        counts[key] = (counts[key] ?: 0) + 1
        // Least-recently-learned entries go first; the bounded list stays bounded.
        while (counts.size > maxWords) counts.remove(counts.keys.first())
    }

    override fun clear() {
        counts.clear()
        loaded = true
        file?.delete()
    }

    override fun flush() {
        val target = file ?: return
        if (counts.isEmpty()) {
            target.delete()
            return
        }
        runCatching {
            target.parentFile?.mkdirs()
            target.writeText(counts.entries.joinToString("\n") { "${it.key} ${it.value}" })
        }
    }

    companion object {
        /** Letters only, at least three of them: nothing that looks like a password, number, code or name fragment. */
        fun isLearnable(word: String): Boolean = word.length in 3..20 && word.all { it.isLetter() }
    }
}
