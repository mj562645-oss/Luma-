package com.luma.features.keyboard

import com.luma.core.preferences.KeyboardSettings
import com.luma.core.preferences.LumaSettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.File

/** Reads the keyboard block of Luma's settings for the IME service (which has no graph). */
class LumaKeyboardSettingsSource(
    private val repository: LumaSettingsRepository,
    private val learnedWordsFile: File,
) : KeyboardSettingsSource {
    override val settings: Flow<KeyboardSettings> = repository.settings.map { it.keyboard }

    override suspend fun update(transform: (KeyboardSettings) -> KeyboardSettings) =
        repository.updateKeyboard(transform)

    override suspend fun clearLearnedWords() {
        learnedWordsFile.delete()
    }
}
