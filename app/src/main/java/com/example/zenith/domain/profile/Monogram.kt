package com.example.zenith.domain.profile

/** The initials shown in the profile avatar: first and last word, one letter each. */
object Monogram {
    private const val FALLBACK = "Z"

    fun of(name: String?): String {
        val words = name.orEmpty().trim().split(Regex("\\s+"))
            .filter { word -> word.codePoints().anyMatch { Character.isLetterOrDigit(it) || !Character.isISOControl(it) && !isPunctuation(it) } }
        if (words.isEmpty()) return FALLBACK
        val first = initial(words.first())
        return if (words.size == 1) first else first + initial(words.last())
    }

    // The first code point, so an emoji or a rare letter is never cut in half.
    private fun initial(word: String): String =
        String(Character.toChars(word.codePointAt(0))).uppercase()

    private fun isPunctuation(cp: Int): Boolean = when (Character.getType(cp).toByte()) {
        Character.DASH_PUNCTUATION, Character.START_PUNCTUATION, Character.END_PUNCTUATION,
        Character.CONNECTOR_PUNCTUATION, Character.OTHER_PUNCTUATION,
        Character.INITIAL_QUOTE_PUNCTUATION, Character.FINAL_QUOTE_PUNCTUATION,
        Character.MATH_SYMBOL -> true
        else -> false
    }
}
