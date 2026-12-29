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
        "den" to "দিন", "hobe na" to "হবে না", "amar nam" to "আমার নাম"
    )

    fun suggest(input: String, limit: Int = 4): List<String> {
        val query = input.trim().lowercase(Locale.ROOT)
        if (query.length < 2 || limit <= 0) return emptyList()
        return entries.asSequence()
            .filter { it.first.startsWith(query) }
            .sortedBy { if (it.first == query) 0 else it.first.length }
            .map { it.second }
            .distinct()
            .take(limit)
            .toList()
    }
}
