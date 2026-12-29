package com.tanin.novakeyboard

import java.util.Locale

/**
 * Predictable, offline text cleanups. These are transparent grammar/spelling
 * rules, not a generative AI model; the user invokes them explicitly.
 */
object OfflineTextAssistant {
    private val phraseRules = listOf(
        Regex("\\b(he|she|it) don['’]?t\\b", RegexOption.IGNORE_CASE) to "\$1 doesn't",
        Regex("\\b(they|we|you) doesn['’]?t\\b", RegexOption.IGNORE_CASE) to "\$1 don't",
        Regex("\\bi has\\b", RegexOption.IGNORE_CASE) to "I have",
        Regex("\\b(he|she|it) have\\b", RegexOption.IGNORE_CASE) to "\$1 has",
        Regex("\\b(could|should|would) of\\b", RegexOption.IGNORE_CASE) to "\$1've"
    )

    private val spelling = mapOf(
        "teh" to "the", "adn" to "and", "thier" to "their", "recieve" to "receive",
        "becuase" to "because", "seperate" to "separate", "definately" to "definitely",
        "occured" to "occurred", "goverment" to "government", "enviroment" to "environment",
        "wich" to "which", "whta" to "what", "taht" to "that", "waht" to "what",
        "becouse" to "because", "begining" to "beginning", "accomodate" to "accommodate",
        "untill" to "until", "freind" to "friend", "acheive" to "achieve", "knowlege" to "knowledge"
    )

    fun correct(source: String): String {
        if (source.isBlank()) return source
        var result = source.replace(Regex("[ \\t]{2,}"), " ")
            .replace(Regex("\\s+([,.;!?])"), "$1")
        for ((wrong, right) in spelling) {
            result = result.replace(Regex("\\b$wrong\\b", RegexOption.IGNORE_CASE)) { match ->
                preserveCase(match.value, right)
            }
        }
        phraseRules.forEach { (pattern, replacement) ->
            result = pattern.replace(result, replacement)
        }
        result = result.replace(Regex("\\bi\\b"), "I")
            .replace(Regex("\\bi(['’](?:m|ve|ll|d))\\b", RegexOption.IGNORE_CASE)) { match ->
                "I" + match.groupValues[1].lowercase(Locale.ROOT)
            }
            .replace(Regex("([.!?])(?=[A-Za-z])"), "$1 ")
        result = result.trim()
        if (result.isNotEmpty()) {
            val first = result.indexOfFirst { it.isLetter() }
            if (first >= 0) result = result.substring(0, first) +
                result[first].uppercaseChar() + result.substring(first + 1)
        }
        return result
    }

    private fun preserveCase(original: String, replacement: String): String = when {
        original.all { !it.isLetter() || it.isUpperCase() } -> replacement.uppercase(Locale.ROOT)
        original.firstOrNull()?.isUpperCase() == true -> replacement.replaceFirstChar { it.uppercase(Locale.ROOT) }
        else -> replacement
    }
}
