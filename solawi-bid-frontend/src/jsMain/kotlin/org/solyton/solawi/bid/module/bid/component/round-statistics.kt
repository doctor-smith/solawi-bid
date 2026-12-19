package org.solyton.solawi.bid.module.bid.component

import org.evoleq.math.round
import org.solyton.solawi.bid.module.bid.data.evaluation.WeightedBid

internal data class Frequency(val label: String, val count: Int)

internal class RoundStatistics(rows: List<WeightedBid>, private val reference: Double) {
    private val size = rows.size
    private val units = rows.sumOf { it.weight }
    private val amounts = rows.groupingBy(WeightedBid::bid).eachCount().entries.sortedBy { it.key }
    val shares = rows.groupingBy(WeightedBid::weight).eachCount().entries.sortedBy { it.key }
        .map { Frequency(it.key.toString(), it.value) }
    val low = rows.minBy(WeightedBid::bid)
    val high = rows.maxBy(WeightedBid::bid)
    val ratio = if (low.bid == 0.0) null else high.bid / low.bid
    val active = rows.count(WeightedBid::hasPlacedBid)
    val below = rows.count { it.bid < reference }
    val meanShares = (units.toDouble() / size).round(2)
    val meanPrice = if (units == 0) null else rows.sumOf { it.bid * it.weight }.round(2) / units

    fun prices(includeReference: Boolean): List<Frequency> = amounts.mapNotNull { (price, n) ->
        if (!includeReference && price == reference) null else Frequency("$price €", n)
    }

    fun describe(n: Int) = "$n von $size (${(100.0 * n / size).fixed()} %)"
}

internal fun analyseRound(rows: List<WeightedBid>, reference: Double): RoundStatistics? =
    if (rows.isEmpty()) null else RoundStatistics(rows, reference)
