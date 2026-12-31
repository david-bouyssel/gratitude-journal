package io.github.davidbouyssel.gratitude

import io.github.davidbouyssel.gratitude.domain.Count
import io.github.davidbouyssel.gratitude.domain.FrequentWords
import org.junit.Assert.assertTrue
import org.junit.Test

/** Splitting Chinese and Japanese into words relies on Android's own dictionaries. */
class EastAsianWordsTest {
    @Test
    fun japaneseWordsAreSplit() {
        val words = FrequentWords.of(listOf("家族と公園を散歩しました", "公園で家族と昼ごはん"))
        assertTrue("$words", Count("家族", 2) in words && Count("公園", 2) in words)
    }

    @Test
    fun chineseWordsAreSplit() {
        val words = FrequentWords.of(listOf("和朋友在公园散步", "朋友陪我去公园"))
        assertTrue("$words", Count("朋友", 2) in words && Count("公园", 2) in words)
    }

    @Test
    fun koreanWordsAreSplit() {
        val words = FrequentWords.of(listOf("가족 산책", "가족 저녁 식사"))
        assertTrue("$words", Count("가족", 2) in words)
    }
}
