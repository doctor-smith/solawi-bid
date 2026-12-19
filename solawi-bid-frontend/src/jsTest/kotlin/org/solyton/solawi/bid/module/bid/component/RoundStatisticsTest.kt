package org.solyton.solawi.bid.module.bid.component

import kotlin.test.*
import org.solyton.solawi.bid.module.bid.data.evaluation.WeightedBid

class RoundStatisticsTest {
    @Test
    fun distributionCountsBidsWhilePriceWeightsShares() {
        val rows = listOf(WeightedBid(2, 20.0, true), WeightedBid(1, 10.0, false), WeightedBid(1, 10.0, true))
        val stats = assertNotNull(analyseRound(rows, 10.0))
        assertEquals(15.0, stats.meanPrice)
        assertEquals(1.33, stats.meanShares)
        assertEquals(2, stats.active)
        assertEquals(0, stats.below)
        assertEquals(2.0, stats.ratio)
        assertEquals(listOf(2, 1), stats.prices(true).map { it.count })
        assertEquals(listOf(1), stats.prices(false).map { it.count })
        assertEquals(listOf(Frequency("1", 2), Frequency("2", 1)), stats.shares)
    }

    @Test
    fun emptyAndZeroHaveDefinedDisplays() {
        assertNull(analyseRound(emptyList(), 10.0))
        val stats = assertNotNull(analyseRound(listOf(WeightedBid(0, 0.0, false)), 0.0))
        assertNull(stats.ratio)
        assertNull(stats.meanPrice)
        assertTrue(stats.prices(false).isEmpty())
    }
}
