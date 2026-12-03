package com.luma.features.keyboard.model

/** Which key set the keyboard is showing. */
enum class KeyLayout { LETTERS, SYMBOLS, EMOJI, CLIPBOARD }

/** A physical key on Luma's keyboard. Character keys carry their lower-case glyph. */
sealed interface Key {
    data class Character(val lower: Char, val upper: Char = lower.uppercaseChar(), val alt: Char? = null) : Key
    data object Shift : Key
    data object Backspace : Key
    data object Space : Key
    data object LayoutToggle : Key
    data object EmojiToggle : Key
    data object ClipboardToggle : Key
    data class Emoji(val glyph: String) : Key
    data object Paste : Key
    data object Enter : Key
}

/** What the Enter key should do, derived from the editor's `imeOptions`. */
enum class EnterAction(val label: String) {
    DONE("Done"), GO("Go"), NEXT("Next"), SEARCH("Search"), SEND("Send"), NEWLINE("↵");

    companion object {
        /** `EditorInfo.IME_ACTION_*` values; anything else (or none) inserts a newline. */
        fun fromImeAction(imeAction: Int): EnterAction = when (imeAction) {
            6 -> DONE
            2 -> GO
            5 -> NEXT
            3 -> SEARCH
            4 -> SEND
            else -> NEWLINE
        }
    }
}

/** The key sets. Four rows each, so a thumb never has to reach a fifth. */
object KeyLayouts {

    val topRow = "qwertyuiop".map { Key.Character(it) }
    val homeRow = "asdfghjkl".map { Key.Character(it) }
    val bottomRow = "zxcvbnm".map { Key.Character(it) }

    val symbolRows: List<List<Key>> = listOf(
        "1234567890".map { Key.Character(it) },
        "@#\$_&-+()".map { Key.Character(it) },
        listOf(
            Key.Character('*'), Key.Character('"'), Key.Character('\''), Key.Character(':'),
            Key.Character(';'), Key.Character('!'), Key.Character('?'),
        ),
    )

    /** Punctuation that is one tap away from the letters, as on most keyboards. */
    val bottomPunctuation = listOf(Key.Character(','), Key.Character('.'))

    /** Lower-case glyphs; the view shows upper-case while Shift is on. */
    fun letters(): List<List<Key>> = listOf(
        topRow,
        homeRow,
        listOf(Key.Shift) + bottomRow + Key.Backspace,
        listOf(Key.LayoutToggle) + bottomPunctuation + Key.Space + Key.Character('.', upper = '.') + Key.Enter,
    )

    fun symbols(): List<List<Key>> = symbolRows + listOf(
        listOf(Key.LayoutToggle) + bottomPunctuation + Key.Space + Key.Character('/', upper = '/') + Key.Enter,
    )


    /**
     * Emoji are a fixed, curated set — Luma does not ship a font or a database of
     * thousands; it shows what the system font can render and keeps the panel small.
     */
    val emoji: List<List<Key>> = listOf(
        "😀 😃 😄 😁 😆 😅 🤣 😊 🙂 😉 😍 🥰 😘 😎 🤔 🤗 😴 😭 😠 👍 👏 🙏 💪".split(" "),
        "❤️ 💔 ✨ 🔥 🎉 🎂 🎁 ⭐ ✅ ❌ ⚠️ 💡 📱 💻 ⏰ 📅 📷 🎵 🎧 ☕ 🍕 🍰".split(" "),
        "🚗 ✈️ 🏠 🏞️ 🌅 🌙 ⛅ 🌧️ 🐶 🐱 🌸 🍀 ⚽ 🎮 📚 ✏️ 🔒 🔑 💬 📌 🧭".split(" "),
        "💼 🗂️ 📎 🖇️ ✂️ 🔓 📈 💱 🛒 🧸 🪴 🚀 🛰️ 🏆 🥇 🎯 🎲 🧩 ⌚ ⏱️".split(" "),
    ).map { row -> row.map { Key.Emoji(it) } }
}
