package com.luma.features.keyboard

import com.luma.features.keyboard.model.LearnedWordSuggestionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LearnedWordSuggestionEngineTest {

    @Test
    fun `suggestions are learned words that start with the prefix, most frequent first`() {
        val e = LearnedWordSuggestionEngine(file = null)
        e.learn("luma")
        e.learn("lunch")
        e.learn("luma")
        assertEquals(listOf("luma", "lunch"), e.suggestionsFor("l"))
        // A two-letter prefix is enough; exact words are not suggested for themselves.
        assertEquals(listOf("luma", "lunch"), e.suggestionsFor("lu"))
        assertTrue(e.suggestionsFor("luma").isEmpty())
        assertTrue(e.suggestionsFor("z").isEmpty())
    }

    @Test
    fun `only letters and three to twenty characters are learnable`() {
        val e = LearnedWordSuggestionEngine(file = null)
        e.learn("hi")
        e.learn("a1b2")
        e.learn("secret")
        assertEquals(listOf("secret"), e.suggestionsFor("se"))
    }

    @Test
    fun `words can be cleared`() {
        val e = LearnedWordSuggestionEngine(file = null)
        e.learn("luma")
        e.clear()
        assertTrue(e.suggestionsFor("l").isEmpty())
    }
}
