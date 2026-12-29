package com.tanin.novakeyboard

/**
 * UniJoy Unicode fixed keyboard layout. Lowercase/uppercase entries represent
 * the normal and Shift layers of the documented UniJoy layout.
 */
object UniJoy {
    private val keys = mapOf(
        'q' to "ঙ", 'Q' to "ং",
        'w' to "য", 'W' to "য়",
        'e' to "ড", 'E' to "ঢ",
        'r' to "প", 'R' to "ফ",
        't' to "ট", 'T' to "ঠ",
        'y' to "চ", 'Y' to "ছ",
        'u' to "জ", 'U' to "ঝ",
        'i' to "হ", 'I' to "ঞ",
        'o' to "গ", 'O' to "ঘ",
        'p' to "ড়", 'P' to "ঢ়",
        'a' to "ৃ", 'A' to "র্",
        's' to "ু", 'S' to "ূ",
        'd' to "ি", 'D' to "ী",
        'f' to "া", 'F' to "অ",
        'g' to "্", 'G' to "।",
        'h' to "ব", 'H' to "ভ",
        'j' to "ক", 'J' to "খ",
        'k' to "ত", 'K' to "থ",
        'l' to "দ", 'L' to "ধ",
        'z' to "্র", 'Z' to "্য",
        'x' to "ো", 'X' to "ৌ",
        'c' to "ে", 'C' to "ৈ",
        'v' to "র", 'V' to "ল",
        'b' to "ন", 'B' to "ণ",
        'n' to "স", 'N' to "ষ",
        'm' to "ম", 'M' to "শ",
        '\\' to "ৎ", '|' to "ঃ",
        '7' to "৭", '&' to "ঁ",
        '1' to "১", '2' to "২", '3' to "৩", '4' to "৪",
        '5' to "৫", '6' to "৬", '8' to "৮", '9' to "৯", '0' to "০",
        '-' to "—", '$' to "৳"
    )

    private val independentVowels = mapOf(
        'a' to "ঋ", 's' to "উ", 'S' to "ঊ",
        'd' to "ই", 'D' to "ঈ", 'f' to "আ",
        'c' to "এ", 'C' to "ঐ", 'x' to "ও", 'X' to "ঔ"
    )

    fun map(key: Char): String = keys[key] ?: key.toString()

    fun isVowelSignKey(key: Char): Boolean = key in independentVowels.keys

    fun independentVowel(key: Char): String = independentVowels[key] ?: map(key)
}
