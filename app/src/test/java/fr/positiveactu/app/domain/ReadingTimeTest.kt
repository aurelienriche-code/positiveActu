package fr.positiveactu.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingTimeTest {

    private fun words(count: Int) = List(count) { "mot" }.joinToString(" ")

    @Test
    fun estimate_returnsNullForShortExcerpt() {
        assertNull(ReadingTime.estimateMinutes(words(80)))
        assertNull(ReadingTime.estimateMinutes(""))
        assertNull(ReadingTime.estimateMinutes(null))
    }

    @Test
    fun estimate_roundsUpToTheMinute() {
        assertEquals(1, ReadingTime.estimateMinutes(words(150)))
        assertEquals(1, ReadingTime.estimateMinutes(words(230)))
        assertEquals(2, ReadingTime.estimateMinutes(words(231)))
        assertEquals(5, ReadingTime.estimateMinutes(words(1_100)))
    }

    @Test
    fun countWords_ignoresPunctuationTokens() {
        assertEquals(4, ReadingTime.countWords("Une  belle — nouvelle\n\naujourd'hui !"))
    }
}
