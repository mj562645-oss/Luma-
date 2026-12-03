package com.luma.features.keyboard.model

/**
 * The narrow slice of an `InputConnection` the keyboard needs. An interface so the
 * key handling is a unit test, not a device.
 */
interface InputConnectionFacade {
    fun commitText(text: CharSequence)
    fun deleteBackward(chars: Int = 1)
    fun performEditorAction(action: EnterAction): Boolean
    fun insertNewline()
}

/** Everything the keyboard view shows. */
data class KeyboardUiState(
    val layout: KeyLayout = KeyLayout.LETTERS,
    val shifted: Boolean = false,
    val enterAction: EnterAction = EnterAction.NEWLINE,
    val suggestions: List<String> = emptyList(),
    /** The first line of the system clipboard, for the Paste key; `null` when empty or unreadable. */
    val clipboard: String? = null,
)

/**
 * Key presses → input-connection calls and the next view state. Pure: no Android types.
 *
 * Shift is "one-shot": it capitalises the next letter and then releases itself; tapping
 * it while already shifted releases it. There is no caps-lock.
 */
class KeyboardController(
    private val connection: InputConnectionFacade,
    private val suggestions: SuggestionEngine?,
    private val learningEnabled: () -> Boolean,
) {
    var state: KeyboardUiState = KeyboardUiState()
        private set

    /** The word being typed, for suggestions; blank when the cursor is not in a word. */
    private var composing = ""

    fun startInput(enterAction: EnterAction, clipboard: String?) {
        state = KeyboardUiState(layout = KeyLayout.LETTERS, enterAction = enterAction, clipboard = clipboard)
        composing = ""
    }

    fun press(key: Key) {
        when (key) {
            is Key.Character -> {
                val glyph = if (state.shifted) key.upper else key.lower
                commit(glyph.toString())
                if (state.shifted) state = state.copy(shifted = false)
            }
            Key.Shift -> state = state.copy(shifted = !state.shifted)
            Key.Backspace -> {
                connection.deleteBackward(1)
                composing = composing.dropLast(1)
                refreshSuggestions()
            }
            Key.Space -> {
                finishWord()
                connection.commitText(" ")
            }
            Key.LayoutToggle -> state = state.copy(
                layout = if (state.layout == KeyLayout.SYMBOLS) KeyLayout.LETTERS else KeyLayout.SYMBOLS,
            )
            Key.EmojiToggle -> state = state.copy(layout = if (state.layout == KeyLayout.EMOJI) KeyLayout.LETTERS else KeyLayout.EMOJI)
            Key.ClipboardToggle -> state = state.copy(layout = if (state.layout == KeyLayout.CLIPBOARD) KeyLayout.LETTERS else KeyLayout.CLIPBOARD)
            is Key.Emoji -> connection.commitText(key.glyph)
            Key.Paste -> state.clipboard?.let { connection.commitText(it) }
            Key.Enter -> {
                finishWord()
                val action = state.enterAction
                // Done/Send/… go to the editor as actions; a plain newline is just a newline.
                if (action == EnterAction.NEWLINE || !connection.performEditorAction(action)) connection.insertNewline()
            }
        }
    }

    fun chooseSuggestion(word: String) {
        connection.deleteBackward(composing.length)
        commit(word)
        connection.commitText(" ")
        composing = ""
        refreshSuggestions()
    }

    fun refreshSuggestions() {
        state = state.copy(suggestions = suggestions?.suggestionsFor(composing) ?: emptyList())
    }

    fun clipboardChanged(text: String?) {
        state = state.copy(clipboard = text?.takeIf { it.isNotBlank() }?.lineSequence()?.firstOrNull())
    }

    /** Called when the input view goes away: persist what was learned. */
    fun finish() {
        suggestions?.flush()
    }

    private fun commit(text: String) {
        connection.commitText(text)
        composing = if (text.length == 1 && text[0].isLetter()) composing + text else ""
        refreshSuggestions()
    }

    private fun finishWord() {
        if (composing.length >= 2 && learningEnabled()) suggestions?.learn(composing)
        composing = ""
        state = state.copy(suggestions = emptyList())
    }

}
