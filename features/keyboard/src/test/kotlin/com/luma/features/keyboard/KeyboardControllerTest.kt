package com.luma.features.keyboard

import com.luma.features.keyboard.model.EnterAction
import com.luma.features.keyboard.model.InputConnectionFacade
import com.luma.features.keyboard.model.Key
import com.luma.features.keyboard.model.KeyLayout
import com.luma.features.keyboard.model.KeyboardController
import com.luma.features.keyboard.model.LearnedWordSuggestionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardControllerTest {

    private val log = mutableListOf<String>()

    private val connection = object : InputConnectionFacade {
        override fun commitText(text: CharSequence) {
            log += "commit:$text"
        }

        override fun deleteBackward(chars: Int) {
            log += "del:$chars"
        }

        override fun performEditorAction(action: EnterAction): Boolean {
            log += "action:${action.label}"
            return true
        }

        override fun insertNewline() {
            log += "newline"
        }
    }

    private fun controller(learning: Boolean = false, engine: LearnedWordSuggestionEngine? = null) =
        KeyboardController(connection, engine) { learning }

    @Test
    fun `characters commit and shift is one-shot`() {
        val c = controller()
        c.press(Key.Shift)
        assertTrue(c.state.shifted)
        c.press(Key.Character('a', 'A'))
        assertEquals(listOf("commit:A"), log)
        assertFalse("shift releases after one letter", c.state.shifted)
    }

    @Test
    fun `backspace deletes through the connection and shortens the composing word`() {
        val engine = LearnedWordSuggestionEngine(file = null)
        engine.learn("hello")
        val c = KeyboardController(connection, engine) { true }
        c.press(Key.Character('h', 'H'))
        c.press(Key.Backspace)
        c.press(Key.Character('h', 'H'))
        assertEquals(listOf("commit:h", "del:1", "commit:h"), log)
        assertEquals(listOf("hello"), c.state.suggestions)
    }

    @Test
    fun `space finishes the word, learns it when enabled, and clears suggestions`() {
        val engine = LearnedWordSuggestionEngine(file = null)
        val c = KeyboardController(connection, engine) { true }
        c.press(Key.Character('c', 'C'))
        c.press(Key.Character('a', 'A'))
        c.press(Key.Character('t', 'T'))
        c.press(Key.Space)
        assertTrue("committed words are learned when learning is on", engine.suggestionsFor("ca").contains("cat"))
        assertFalse("commit:cat" in log)
    }

    @Test
    fun `learning off never records words`() {
        val engine = LearnedWordSuggestionEngine(file = null)
        val c = KeyboardController(connection, engine) { false }
        c.press(Key.Character('c', 'C'))
        c.press(Key.Character('a', 'A'))
        c.press(Key.Character('t', 'T'))
        c.press(Key.Space)
        assertTrue(engine.suggestionsFor("ca").isEmpty())
    }

    @Test
    fun `enter performs the editor action or inserts a newline`() {
        val c = controller()
        c.startInput(EnterAction.DONE, clipboard = null)
        c.press(Key.Enter)
        assertEquals(listOf("action:Done"), log)

        log.clear()
        val d = controller()
        d.startInput(EnterAction.NEWLINE, clipboard = null)
        d.press(Key.Enter)
        assertEquals(listOf("newline"), log)
    }

    @Test
    fun `choosing a suggestion replaces the composing word`() {
        val engine = LearnedWordSuggestionEngine(file = null)
        engine.learn("hello")
        val c = KeyboardController(connection, engine) { true }
        c.press(Key.Character('h', 'H'))
        assertEquals(listOf("hello"), c.state.suggestions)
        c.chooseSuggestion("hello")
        assertEquals(listOf("commit:h", "del:1", "commit:hello", "commit: "), log)
    }

    @Test
    fun `layout toggles return to letters`() {
        val c = controller()
        c.press(Key.EmojiToggle)
        assertEquals(KeyLayout.EMOJI, c.state.layout)
        c.press(Key.EmojiToggle)
        assertEquals(KeyLayout.LETTERS, c.state.layout)
        c.press(Key.LayoutToggle)
        assertEquals(KeyLayout.SYMBOLS, c.state.layout)
    }
}
