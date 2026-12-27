package com.ef50.ko.ui

/**
 * Strips noisy ROM dump tags like `(USA)`, `(Europe)`, `(Rev 1)`, `(En,Fr,De)`,
 * and `[!]` from display titles while leaving the underlying ROM filename/id intact.
 */
internal object TitleCleaner {
    private val BRACKET_TAG = Regex("""\[[^\]]*]""")
    private val PAREN_TAG = Regex("""\(([^)]*)\)""")
    private val MULTI_SPACE = Regex("""\s{2,}""")
    private val TRAILING_SEP = Regex("""[\s\-_:–]+$""")

    private val REGION_WORDS = setOf(
        "usa", "u", "europe", "e", "japan", "j", "world", "w", "uk", "france", "f",
        "germany", "g", "spain", "s", "italy", "i", "korea", "k", "china", "c",
        "asia", "australia", "a", "brazil", "canada", "netherlands", "sweden",
        "norway", "denmark", "finland", "russia", "taiwan", "hong kong", "mexico",
        "pal", "ntsc", "japan, usa", "usa, europe", "usa, australia",
        "europe, australia", "japan, europe", "en", "fr", "de", "es", "it", "pt",
        "nl", "sv", "no", "da", "fi", "ja", "zh", "ko", "ru", "pl", "cs", "hu",
    )

    private val DUMP_PATTERNS = listOf(
        Regex("""^rev\s*[a-z0-9.]+$""", RegexOption.IGNORE_CASE),
        Regex("""^v\d+(\.\d+)*[a-z]?$""", RegexOption.IGNORE_CASE),
        Regex("""^ver\.?\s*\d+(\.\d+)*$""", RegexOption.IGNORE_CASE),
        Regex("""^beta(\s*\d*)?$""", RegexOption.IGNORE_CASE),
        Regex("""^alpha(\s*\d*)?$""", RegexOption.IGNORE_CASE),
        Regex("""^proto(\s*\d*)?$""", RegexOption.IGNORE_CASE),
        Regex("""^demo(\s*\d*)?$""", RegexOption.IGNORE_CASE),
        Regex("""^sample$""", RegexOption.IGNORE_CASE),
        Regex("""^kiosk(\s*demo)?$""", RegexOption.IGNORE_CASE),
        Regex("""^unl$""", RegexOption.IGNORE_CASE),
        Regex("""^unlicensed$""", RegexOption.IGNORE_CASE),
        Regex("""^aftermarket$""", RegexOption.IGNORE_CASE),
        Regex("""^virtual\s+console$""", RegexOption.IGNORE_CASE),
        Regex("""^switch\s+online$""", RegexOption.IGNORE_CASE),
        Regex("""^sgb\s+enhanced$""", RegexOption.IGNORE_CASE),
        Regex("""^gb\s+compatible$""", RegexOption.IGNORE_CASE),
        Regex("""^gbc\s+enhanced$""", RegexOption.IGNORE_CASE),
        Regex("""^rumble\s+version$""", RegexOption.IGNORE_CASE),
        Regex("""^np$""", RegexOption.IGNORE_CASE),
        Regex("""^alt(\s*\d*)?$""", RegexOption.IGNORE_CASE),
        Regex("""^debug$""", RegexOption.IGNORE_CASE),
        Regex("""^bios$""", RegexOption.IGNORE_CASE),
        Regex("""^pirate$""", RegexOption.IGNORE_CASE),
        Regex("""^promo$""", RegexOption.IGNORE_CASE),
        Regex("""^competition\s+cart$""", RegexOption.IGNORE_CASE),
        Regex("""^fds\s+conversion$""", RegexOption.IGNORE_CASE),
        Regex("""^enhancement\s+chip$""", RegexOption.IGNORE_CASE),
        Regex("""^nintendo\s+power$""", RegexOption.IGNORE_CASE),
        Regex("""^classic\s+nes(\s+series)?$""", RegexOption.IGNORE_CASE),
        Regex("""^famicom\s+mini$""", RegexOption.IGNORE_CASE),
        Regex("""^20\d{2}-\d{2}-\d{2}$"""),
        Regex("""^19\d{2}-\d{2}-\d{2}$"""),
        Regex("""^(?:en|fr|de|es|it|pt|nl|sv|no|da|fi|ja|zh|ko|ru|pl)(?:\s*,\s*(?:en|fr|de|es|it|pt|nl|sv|no|da|fi|ja|zh|ko|ru|pl))+$""", RegexOption.IGNORE_CASE),
    )

    private fun isNoisyParenContent(inner: String): Boolean {
        val trimmed = inner.trim()
        if (trimmed.isEmpty()) return true
        val lower = trimmed.lowercase()
        if (lower in REGION_WORDS) return true
        if (DUMP_PATTERNS.any { it.matches(trimmed) }) return true
        // Multi-region lists like "USA, Europe" or "Japan, Korea"
        if (',' in lower) {
            val parts = lower.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            if (parts.isNotEmpty() && parts.all { it in REGION_WORDS || DUMP_PATTERNS.any { p -> p.matches(it) } }) {
                return true
            }
        }
        return false
    }

    fun clean(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return trimmed
        var out = BRACKET_TAG.replace(trimmed, " ")
        out = PAREN_TAG.replace(out) { match ->
            if (isNoisyParenContent(match.groupValues[1])) " " else match.value
        }
        out = MULTI_SPACE.replace(out, " ").trim()
        out = TRAILING_SEP.replace(out, "").trim()
        return out.ifBlank { trimmed }
    }
}
