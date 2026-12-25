package com.latkovsky.rezka.tv

import org.junit.Assert.assertEquals
import org.junit.Test

class TvPlayerLogicTest {
    @Test
    fun seekStaysInsideVideoBounds() {
        assertEquals(15_000L, clampSeekTarget(25_000L, -10_000L, 120_000L))
        assertEquals(120_000L, clampSeekTarget(115_000L, 10_000L, 120_000L))
        assertEquals(0L, clampSeekTarget(5_000L, -10_000L, 120_000L))
    }

    @Test
    fun seekWithoutKnownDurationNeverGoesNegative() {
        assertEquals(0L, clampSeekTarget(3_000L, -10_000L, 0L))
        assertEquals(13_000L, clampSeekTarget(3_000L, 10_000L, -1L))
    }

    @Test
    fun modalIndexWrapsInBothDirections() {
        assertEquals(0, wrapIndex(2, 1, 3))
        assertEquals(2, wrapIndex(0, -1, 3))
        assertEquals(1, wrapIndex(1, 0, 3))
        assertEquals(0, wrapIndex(4, 2, 0))
    }

    @Test
    fun seekFeedbackReflectsDirection() {
        assertEquals("−10 сек", seekFeedbackText(-SEEK_STEP_MS))
        assertEquals("+10 сек", seekFeedbackText(SEEK_STEP_MS))
    }
}
