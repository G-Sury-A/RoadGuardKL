package com.kerala.roadguard.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Test

class MilestoneCalculatorTest {

    @Test
    fun compute_handlesZeroPartialAndExactMilestoneBoundaries() {
        val zero = MilestoneCalculator.compute(0)
        assertEquals(5_000, zero.nextTargetInr)
        assertEquals(0f, zero.progress, 0.001f)
        assertEquals(5_000, zero.remainingInr)

        val mid = MilestoneCalculator.compute(3_000)
        assertEquals(5_000, mid.nextTargetInr)
        assertEquals(0.6f, mid.progress, 0.001f)
        assertEquals(2_000, mid.remainingInr)

        val exact = MilestoneCalculator.compute(5_000)
        assertEquals(10_000, exact.nextTargetInr)
        assertEquals(0f, exact.progress, 0.001f)
        assertEquals(5_000, exact.remainingInr)

        val higher = MilestoneCalculator.compute(14_000)
        assertEquals(15_000, higher.nextTargetInr)
        assertEquals(0.8f, higher.progress, 0.001f)
        assertEquals(1_000, higher.remainingInr)
    }
}
