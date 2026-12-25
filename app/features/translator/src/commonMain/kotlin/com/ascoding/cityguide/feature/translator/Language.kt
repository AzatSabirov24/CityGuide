package com.ascoding.cityguide.feature.translator

/** Коды языков — как в Google Translate. */
enum class Language(val code: String, val title: String, private vararg val letters: CharRange) {
    RUSSIAN("ru", "Русский", CYRILLIC),
    ENGLISH("en", "Английский", *LATIN),
    KAZAKH("kk", "Казахский", CYRILLIC),
    ARABIC("ar", "Арабский", '\u0600'..'\u06FF'),
    VIETNAMESE("vi", "Вьетнамский", *LATIN),
    GEORGIAN("ka", "Грузинский", '\u10A0'..'\u10FF'),
    SPANISH("es", "Испанский", *LATIN),
    ITALIAN("it", "Итальянский", *LATIN),
    CHINESE("zh-CN", "Китайский", HAN),
    // Целые слоги и отдельные буквы, пока слог набирают
    KOREAN("ko", "Корейский", '\uAC00'..'\uD7A3', '\u3130'..'\u318F'),
    KYRGYZ("ky", "Киргизский", CYRILLIC),
    GERMAN("de", "Немецкий", *LATIN),
    THAI("th", "Тайский", '\u0E00'..'\u0E7F'),
    TURKISH("tr", "Турецкий", *LATIN),
    UZBEK("uz", "Узбекский", *LATIN),
    FRENCH("fr", "Французский", *LATIN),
    JAPANESE("ja", "Японский", '\u3040'..'\u30FF', HAN),
    ;

    private fun has(char: Char) = letters.any { char in it }

    /** Есть буква, которой нет в [other]. */
    private fun owns(word: String, other: Language) = word.any { has(it) && !other.has(it) }

    /**
     * Похоже, что текст написан на языке [other], а не на этом. Считаем слова, а не буквы:
     * «Где Starbucks» — всё ещё русский.
     */
    // ponytail: различаем только алфавиты; для русский — казахский или английский — турецкий нужен ML Kit Language ID
    fun looksLikeOther(text: String, other: Language): Boolean {
        val words = text.split(' ', '\n')
        return words.count { other.owns(it, this) } > words.count { owns(it, other) }
    }
}

private val CYRILLIC = '\u0400'..'\u04FF'
private val HAN = '\u4E00'..'\u9FFF'
private val LATIN = arrayOf('A'..'Z', 'a'..'z', '\u00C0'..'\u024F', '\u1E00'..'\u1EFF')
