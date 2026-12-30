package com.tanin.novakeyboard

import java.util.Locale

/**
 * Small, offline starter lexicon for common Bangla words.
 * The Avro parser remains the primary transliterator; these entries add
 * useful selectable alternatives while a user is typing.
 */
object AvroDictionary {
    private val entries = listOf(
        "ami" to "আমি", "amar" to "আমার", "amra" to "আমরা", "amake" to "আমাকে",
        "apni" to "আপনি", "apnar" to "আপনার", "achhe" to "আছে", "ache" to "আছে",
        "achi" to "আছি", "achhi" to "আছি", "ar" to "আর", "abar" to "আবার",
        "aj" to "আজ", "akta" to "একটা", "ekta" to "একটা", "ekhon" to "এখন",
        "ekhane" to "এখানে", "kemon" to "কেমন", "kemonacho" to "কেমন আছো",
        "ki" to "কি", "kivabe" to "কিভাবে", "kothay" to "কোথায়", "keno" to "কেন",
        "ke" to "কে", "keu" to "কেউ", "kor" to "কর", "koro" to "করো",
        "kore" to "করে", "korbo" to "করব", "korte" to "করতে", "korechi" to "করেছি",
        "khub" to "খুব", "onek" to "অনেক", "bhalo" to "ভালো", "valo" to "ভালো",
        "bhalobashi" to "ভালোবাসি", "dhonnobad" to "ধন্যবাদ", "doya" to "দয়া",
        "bangla" to "বাংলা", "bangladesh" to "বাংলাদেশ", "bangladeshi" to "বাংলাদেশি",
        "dhaka" to "ঢাকা", "barishal" to "বরিশাল", "khulna" to "খুলনা",
        "tumi" to "তুমি", "tomar" to "তোমার", "tomake" to "তোমাকে",
        "tar" to "তার", "tara" to "তারা", "take" to "তাকে",
        "hoy" to "হয়", "hobe" to "হবে", "hoyeche" to "হয়েছে", "hoyto" to "হয়তো",
        "na" to "না", "naki" to "নাকি", "nei" to "নেই", "nai" to "নাই",
        "haan" to "হ্যাঁ", "hya" to "হ্যাঁ", "thik" to "ঠিক", "thikache" to "ঠিক আছে",
        "theke" to "থেকে", "jonno" to "জন্য", "sathe" to "সাথে", "shathe" to "সাথে",
        "shob" to "সব", "sobai" to "সবাই", "shomoy" to "সময়", "somoy" to "সময়",
        "din" to "দিন", "rat" to "রাত", "sokal" to "সকাল", "bikel" to "বিকেল",
        "school" to "স্কুল", "college" to "কলেজ", "bishwabidyaloy" to "বিশ্ববিদ্যালয়",
        "porashona" to "পড়াশোনা", "boi" to "বই", "pani" to "পানি", "khabar" to "খাবার",
        "math" to "ম্যাথ", "gonit" to "গণিত", "shikkha" to "শিক্ষা", "desh" to "দেশ",
        "manush" to "মানুষ", "prithibi" to "পৃথিবী", "islam" to "ইসলাম",
        "assalamu" to "আসসালামু", "salam" to "সালাম", "inshallah" to "ইনশাআল্লাহ",
        "mashallah" to "মাশাআল্লাহ", "alhamdulillah" to "আলহামদুলিল্লাহ",
        "shuvo" to "শুভ", "shubho" to "শুভ", "ratri" to "রাত্রি",
        "bujhi" to "বুঝি", "bujhte" to "বুঝতে", "bol" to "বল", "bolo" to "বলো",
        "bolun" to "বলুন", "likho" to "লিখো", "dekho" to "দেখো", "dao" to "দাও",
        "den" to "দিন", "hobe na" to "হবে না", "amar nam" to "আমার নাম",
        "amader" to "আমাদের", "amio" to "আমিও", "tader" to "তাদের", "tomra" to "তোমরা",
        "tomader" to "তোমাদের", "jibon" to "জীবন", "jibone" to "জীবনে", "mon" to "মন", "mone" to "মনে",
        "manusher" to "মানুষের", "shundor" to "সুন্দর", "sundor" to "সুন্দর", "shotti" to "সত্যি",
        "shotto" to "সত্য", "proyojon" to "প্রয়োজন", "dorkar" to "দরকার", "kaj" to "কাজ",
        "kotha" to "কথা", "kothao" to "কোথাও", "basha" to "বাসা", "bari" to "বাড়ি", "ghor" to "ঘর",
        "bondhu" to "বন্ধু", "bondhutto" to "বন্ধুত্ব", "shomossa" to "সমস্যা", "somossa" to "সমস্যা",
        "shomadhan" to "সমাধান", "somadhan" to "সমাধান", "shikkhok" to "শিক্ষক", "chatro" to "ছাত্র",
        "chhatro" to "ছাত্র", "porikkha" to "পরীক্ষা", "chakri" to "চাকরি", "bisesh" to "বিশেষ",
        "bishoy" to "বিষয়", "shadhinota" to "স্বাধীনতা", "shadhin" to "স্বাধীন", "shorkar" to "সরকার",
        "sorkar" to "সরকার", "onnno" to "অন্য", "onnanno" to "অন্যান্য", "prothom" to "প্রথম",
        "ditiyo" to "দ্বিতীয়", "tritiyo" to "তৃতীয়", "bujhlam" to "বুঝলাম", "bujhtechi" to "বুঝতেছি",
        "jante" to "জানতে", "jani" to "জানি", "janina" to "জানিনা", "bolte" to "বলতে",
        "hothat" to "হঠাৎ", "kintu" to "কিন্তু", "tobe" to "তবে", "jodi" to "যদি",
        "tahole" to "তাহলে", "karone" to "কারণে", "shobai" to "সবাই", "shokol" to "সকল",
        "pore" to "পরে", "age" to "আগে", "akhon" to "এখন", "ekhono" to "এখনো",
        "onnodike" to "অন্যদিকে", "proti" to "প্রতি", "shobcheye" to "সবচেয়ে"
    )

    // Pre-index every useful prefix once. A keystroke should not scan the
    // entire lexicon and allocate/sort a new list on the keyboard's hot path.
    private val prefixIndex: Map<String, List<String>> by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val index = mutableMapOf<String, List<String>>()
        entries.forEach { (roman, bangla) ->
            for (length in 2..roman.length) {
                val prefix = roman.substring(0, length)
                val current = index[prefix].orEmpty()
                if (bangla !in current) index[prefix] = current + bangla
            }
        }
        index
    }

    /** Build the prefix index off the UI thread before first use. */
    fun warmUp() { prefixIndex.size }

    fun suggest(input: String, limit: Int = 4): List<String> {
        val query = input.trim().lowercase(Locale.ROOT)
        if (query.length < 2 || limit <= 0) return emptyList()

        val exact = prefixIndex[query].orEmpty().take(limit)
        if (exact.size >= limit || query.length < 3) return exact

        // Typo-tolerant alternatives are a fallback only when the direct
        // prefix has too few results.
        val extras = entries.asSequence()
            .filter { it.first.length >= 3 && !it.first.startsWith(query) }
            .filter { distanceAtMostOne(query, it.first) }
            .sortedBy { it.first.length }
            .map { it.second }
            .filter { it !in exact }
            .distinct()
            .take(limit - exact.size)
            .toList()
        return exact + extras
    }

    private fun distanceAtMostOne(left: String, right: String): Boolean {
        if (kotlin.math.abs(left.length - right.length) > 1) return false
        var i = 0
        var j = 0
        var edits = 0
        while (i < left.length && j < right.length) {
            if (left[i] == right[j]) {
                i++
                j++
            } else {
                edits++
                if (edits > 1) return false
                when {
                    left.length > right.length -> i++
                    right.length > left.length -> j++
                    else -> { i++; j++ }
                }
            }
        }
        if (i < left.length || j < right.length) edits++
        return edits <= 1
    }
}
