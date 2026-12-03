package com.luma.assistant.rules

import com.luma.core.actions.SettingsDestination

/**
 * What a typed request to the assistant means. Closed: anything that does not match is
 * [Unknown], and the assistant then answers with what it *can* do rather than guessing.
 */
sealed interface ParsedCommand {
    data class Flashlight(val on: Boolean) : ParsedCommand
    data class Alarm(val hour: Int, val minute: Int, val label: String?) : ParsedCommand
    data class OpenSettings(val destination: SettingsDestination) : ParsedCommand
    data class Dial(val number: String) : ParsedCommand
    /** Resolved against installed apps' labels by the executor; may be ambiguous or missing. */
    data class LaunchApp(val appName: String) : ParsedCommand
    data object Help : ParsedCommand
    data class Unknown(val text: String) : ParsedCommand
}

/**
 * A deliberately small, deterministic grammar — no model, no network, no guessing.
 * Every rule is anchored on a verb so a stray word in a message cannot trigger anything,
 * and nothing sensitive is produced without the OS side confirming it.
 */
object AssistantGrammar {

    private val alarmPattern = Regex(
        "^(?:set\\s+)?(?:an?\\s+)?alarm(?:\\s+for|\\s+at)?\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\s*(.*)$",
    )
    private val wakePattern = Regex(
        "^wake\\s+me\\s+(?:at|in)\\s+(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?\\s*(.*)$",
    )
    private val dialPattern = Regex("^(?:call|dial|phone)\\s+\\+?[\\d][\\d\\s()-]{2,}$")
    private val settingsScreens = mapOf(
        "display" to SettingsDestination.SYSTEM_DISPLAY,
        "brightness" to SettingsDestination.SYSTEM_DISPLAY,
        "wallpaper" to SettingsDestination.SYSTEM_DISPLAY,
        "sound" to SettingsDestination.SYSTEM_SOUND,
        "volume" to SettingsDestination.SYSTEM_SOUND,
        "battery" to SettingsDestination.SYSTEM_BATTERY,
        "home" to SettingsDestination.SYSTEM_HOME,
        "about" to SettingsDestination.ABOUT,
        "device" to SettingsDestination.DEVICE,
        "settings" to SettingsDestination.SYSTEM_SETTINGS,
        "system" to SettingsDestination.SYSTEM_SETTINGS,
    )

    fun parse(raw: String): ParsedCommand {
        val text = raw.trim().replace(Regex("\\s+"), " ")
        val lower = text.lowercase()
        if (lower.isEmpty()) return ParsedCommand.Unknown(text)

        if (lower == "help" || lower.startsWith("what can you do")) return ParsedCommand.Help

        if (lower.startsWith("flashlight") || lower.startsWith("torch")) {
            // The bare keyword ("Flashlight") means "on"; `substringAfter(' ')` would echo the
            // whole word when there is no space, so the keyword itself is stripped first.
            val rest = lower.substringAfter(' ', "").trim()
            return when {
                rest.isEmpty() || rest == "on" || rest.startsWith("turn on") || rest.startsWith("switch on") -> ParsedCommand.Flashlight(on = true)
                rest == "off" || rest.startsWith("turn off") || rest.startsWith("switch off") -> ParsedCommand.Flashlight(on = false)
                else -> ParsedCommand.Unknown(text)
            }
        }

        alarmPattern.matchEntire(lower)?.let { match -> return alarm(match, text) }
        wakePattern.matchEntire(lower)?.let { match -> return alarm(match, text) }

        dialPattern.matchEntire(lower)?.let { ParsedCommand.Dial(lower.substringAfter(' ').replace(Regex("[^\\d+]"), ""))?.let { return it } }

        if (lower.startsWith("open ") && lower.endsWith(" settings")) {
            val screen = lower.removePrefix("open ").removeSuffix(" settings").trim()
            if (screen.isEmpty()) return ParsedCommand.OpenSettings(SettingsDestination.SYSTEM_SETTINGS)
            settingsScreens[screen]?.let { return ParsedCommand.OpenSettings(it) }
            // A Luma screen the assistant cannot open from its own process, or an unknown one.
            return ParsedCommand.Unknown(text)
        }
        if (lower == "open settings" || lower == "settings") return ParsedCommand.OpenSettings(SettingsDestination.SYSTEM_SETTINGS)

        if (lower.startsWith("open ") || lower.startsWith("launch ") || lower.startsWith("start ")) {
            val name = text.substringAfter(' ').trim()
            if (name.isNotEmpty()) return ParsedCommand.LaunchApp(name)
        }

        return ParsedCommand.Unknown(text)
    }

    /** The reply to an unknown request: honest, and short enough to read on a phone. */
    fun helpText(): String = "I can: turn the flashlight on or off · set an alarm for a time · " +
        "open display, sound, battery, home, device or system settings · call a number (you confirm) · " +
        "open an app by name. Everything runs on this device."

    private fun alarm(match: MatchResult, original: String): ParsedCommand {
        val hourRaw = match.groupValues[1].toIntOrNull() ?: return ParsedCommand.Unknown(original)
        val minute = match.groupValues[2].ifEmpty { "0" }.toIntOrNull() ?: return ParsedCommand.Unknown(original)
        val meridiem = match.groupValues[3]
        val hour = when (meridiem) {
            "am" -> if (hourRaw == 12) 0 else hourRaw
            "pm" -> if (hourRaw == 12) 12 else hourRaw + 12
            else -> hourRaw
        }
        if (hour !in 0..23 || minute !in 0..59) return ParsedCommand.Unknown(original)
        val label = match.groupValues[4].trim().replace(Regex("^(?:labelled|labeled|called|named)\\s+"), "").ifEmpty { null }
        return ParsedCommand.Alarm(hour, minute, label)
    }
}
