package com.tanin.novakeyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UniJoyTest {
    @Test
    fun mapsCoreLetters() {
        assertEquals("ঙ", UniJoy.map('q'))
        assertEquals("ক", UniJoy.map('j'))
        assertEquals("্", UniJoy.map('g'))
    }

    @Test
    fun vowelSignsBecomeIndependentAtWordStart() {
        assertEquals("আ", UniJoy.mapForContext('f', ""))
        assertEquals("আ", UniJoy.mapForContext('f', "hello "))
        assertEquals("আ", UniJoy.mapForContext('f', "বাংলা,"))
    }

    @Test
    fun vowelSignsRemainDependentAfterBengaliConsonant() {
        assertEquals("া", UniJoy.mapForContext('f', "ক"))
        assertEquals("ি", UniJoy.mapForContext('d', "ব"))
    }

    @Test
    fun nonVowelKeysDoNotChangeWithContext() {
        assertEquals("ক", UniJoy.mapForContext('j', "hello "))
    }
}

class AvroDictionaryTest {
    @Test
    fun returnsCommonBanglaSuggestionsForPrefix() {
        val suggestions = AvroDictionary.suggest("am")
        assertTrue(suggestions.isNotEmpty())
        assertTrue(suggestions.contains("আমি"))
        assertTrue(suggestions.size <= 4)
    }

    @Test
    fun returnsNoSuggestionsForVeryShortOrUnknownInput() {
        assertTrue(AvroDictionary.suggest("a").isEmpty())
        assertTrue(AvroDictionary.suggest("zzzzzz").isEmpty())
    }

    @Test
    fun offersTypoTolerantBanglaAlternative() {
        assertTrue(AvroDictionary.suggest("bngla").contains("বাংলা"))
    }

    @Test
    fun respectsRequestedSuggestionLimit() {
        assertTrue(AvroDictionary.suggest("a", 0).isEmpty())
        assertFalse(AvroDictionary.suggest("am", 1).size > 1)
    }
}
