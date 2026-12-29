package com.nexaplay

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaClassificationTest {

    @Test
    fun portraitVideoUnderSixMinutesIsShort() {
        assertTrue(isShortVideoFormat(5 * 60_000L + 59_000L, 720, 1280))
    }

    @Test
    fun portraitVideoAtSixMinutesIsShort() {
        assertTrue(isShortVideoFormat(6 * 60_000L, 720, 1280))
    }

    @Test
    fun portraitVideoOverSixMinutesIsNotShort() {
        assertFalse(isShortVideoFormat(6 * 60_000L + 1L, 720, 1280))
    }

    @Test
    fun landscapeVideoIsNotShortEvenWhenBrief() {
        assertFalse(isShortVideoFormat(90_000L, 1920, 1080))
    }

    @Test
    fun missingDimensionsDoNotCreateShortVideoClassification() {
        assertFalse(isShortVideoFormat(90_000L, 0, 0))
    }
}
