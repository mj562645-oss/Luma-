package com.luma.features.keyboard

import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.EditorInfo
import com.luma.core.common.log.LumaLog
import com.luma.core.preferences.KeyboardSettings
import kotlinx.coroutines.flow.Flow

/** What the service needs from the settings layer, so the host is testable without DataStore. */
interface KeyboardSettingsSource {
    val settings: Flow<KeyboardSettings>

    suspend fun update(transform: (KeyboardSettings) -> KeyboardSettings)

    /** Deletes the learned-word list from disk (the IME reloads it on next start). */
    suspend fun clearLearnedWords()

    companion object {
        /** Installed once by the app's composition root; the IME runs in the same process. */
        @Volatile
        var installed: KeyboardSettingsSource? = null
    }
}

/**
 * The one place Android's IME contract meets Luma's keyboard.
 *
 * Everything about the keys, the composing word and the suggestions lives in
 * [com.luma.features.keyboard.model.KeyboardController] (pure Kotlin, unit-tested).
 * Everything visual lives in [LumaKeyboardView] (Compose). This class only: creates
 * the Compose host view, owns the view-tree owners an IME window needs, forwards key
 * taps to the controller, and applies the user's height/haptics/sound preferences.
 */
class LumaInputMethodService : InputMethodService() {

    private var host: KeyboardHost? = null

    private companion object {
        const val TAG = "LumaInputMethodService"
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val existing = host
        if (existing != null) return existing.view
        val source = KeyboardSettingsSource.installed
            ?: return super.onCreateInputView().also { LumaLog.w(TAG, "Settings source not installed; using the system input view") }
        val created = KeyboardHost(service = this, settings = source)
        host = created
        return created.view
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        host?.startInput(editorInfo, currentInputConnection)
    }

    override fun onFinishInput() {
        host?.finishInput()
    }

    override fun onDestroy() {
        host?.destroy()
        host = null
        super.onDestroy()
    }
}
