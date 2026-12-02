package com.luma.features.keyboard

import android.content.Context
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.luma.core.preferences.KeyboardSettings
import com.luma.features.keyboard.model.EnterAction
import com.luma.features.keyboard.model.InputConnectionFacade
import com.luma.features.keyboard.model.Key
import com.luma.features.keyboard.model.KeyboardController
import com.luma.features.keyboard.model.KeyboardUiState
import com.luma.features.keyboard.model.LearnedWordSuggestionEngine
import java.io.File

/**
 * Composes [LumaKeyboardView] into the IME's input view.
 *
 * An IME window has no Activity, so — exactly like the floating controls in
 * `:integrations:overlay` — the Compose view needs a `LifecycleOwner` and a
 * `SavedStateRegistryOwner` in its view tree. Compose only needs them to exist;
 * the lifecycle here is driven by the window (RESUMED while shown, DESTROYED when
 * the service goes away, which disposes the composition).
 */
internal class KeyboardHost(
    private val service: LumaInputMethodService,
    private val settings: KeyboardSettingsSource,
    private val engine: LearnedWordSuggestionEngine = LearnedWordSuggestionEngine(
        File(service.filesDir, "keyboard/learned_words.txt"),
    ),
) : LifecycleOwner, SavedStateRegistryOwner {

    private val registry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = registry
    override val savedStateRegistry get() = savedStateController.savedStateRegistry

    /** Latest preferences; read on key presses, written from the composition (main thread). */
    private var latest: KeyboardSettings = KeyboardSettings()

    private val facade = object : InputConnectionFacade {
        private val connection: InputConnection? get() = service.currentInputConnection

        override fun commitText(text: CharSequence) {
            connection?.commitText(text, 1)
        }

        override fun deleteBackward(chars: Int) {
            connection?.deleteSurroundingText(chars, 0)
        }

        override fun performEditorAction(action: EnterAction): Boolean {
            val code = when (action) {
                EnterAction.DONE -> EditorInfo.IME_ACTION_DONE
                EnterAction.GO -> EditorInfo.IME_ACTION_GO
                EnterAction.NEXT -> EditorInfo.IME_ACTION_NEXT
                EnterAction.SEARCH -> EditorInfo.IME_ACTION_SEARCH
                EnterAction.SEND -> EditorInfo.IME_ACTION_SEND
                EnterAction.NEWLINE -> return false
            }
            return connection?.performEditorAction(code) == true
        }

        override fun insertNewline() {
            connection?.commitText("\n", 1)
        }
    }

    private val controller = KeyboardController(
        connection = facade,
        suggestions = engine,
        learningEnabled = { latest.learnWords },
    )

    private var state by mutableStateOf(KeyboardUiState())

    val view: View by lazy {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        val composeView = ComposeView(service).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@KeyboardHost)
            setViewTreeSavedStateRegistryOwner(this@KeyboardHost)
            setContent {
                val current by settings.settings.collectAsStateWithLifecycle(initialValue = KeyboardSettings(), lifecycle = registry)
                latest = current
                LumaKeyboardView(state = state, onKey = ::onKey, onSuggestion = controller::chooseSuggestion)
            }
        }
        registry.currentState = Lifecycle.State.RESUMED
        composeView
    }

    private fun onKey(key: Key) {
        controller.press(key)
        state = controller.state
        if (latest.hapticFeedback) view.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP)
        if (latest.soundOnKeyPress) view.playSoundEffect(android.view.SoundEffectConstants.CLICK)
    }

    fun startInput(editorInfo: EditorInfo?, connection: InputConnection?) {
        controller.startInput(
            enterAction = EnterAction.fromImeAction(editorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: 0),
            clipboard = readClipboard(),
        )
        state = controller.state
    }

    fun finishInput() {
        controller.finish()
    }

    fun destroy() {
        controller.finish()
        registry.currentState = Lifecycle.State.DESTROYED
    }

    private fun readClipboard(): String? = runCatching {
        val cm = service.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(service)
        text?.toString()?.takeIf { it.isNotBlank() }
    }.getOrNull()
}
