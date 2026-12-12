package org.solyton.solawi.bid.module.bid.component

import androidx.compose.runtime.*
import org.evoleq.compose.Markup
import org.evoleq.math.round
import org.evoleq.optics.lens.Lens
import org.evoleq.optics.storage.Storage
import org.evoleq.optics.transform.times
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.dom.*
import org.solyton.solawi.bid.module.bid.data.BidApplication
import org.solyton.solawi.bid.module.bid.data.bidround.Round
import org.solyton.solawi.bid.module.bid.data.bidround.bidRoundEvaluation
import kotlin.math.roundToInt
import org.solyton.solawi.bid.module.bid.data.evaluation.WeightedBid

data class BidRoundEvaluationConfig(
    val showEvaluationDiagrams:Boolean = false
)

@Markup
@Composable
@Suppress("FunctionName")
fun BidRoundEvaluation(
    storage: Storage<BidApplication>,
    round: Lens<BidApplication, Round>,
    config: BidRoundEvaluationConfig = BidRoundEvaluationConfig()
) {
    val result = (storage * round * bidRoundEvaluation).read()
    val details = result.auctionDetails
    Div({
        style {
            property("overflow", "auto")
            property("box-sizing", "border-box")
            padding(24.px)
            height(100.percent)
        }
    }) {
        EvaluationSummary(
            details.targetAmount ?: 0.0,
            result.totalSumOfWeightedBids,
            result.totalNumberOfShares
        )
        if (config.showEvaluationDiagrams) {
            val reference = (details.benchmark ?: 0.0) + (details.solidarityContribution ?: 0.0)
            BidDetails(result.weightedBids, reference)
        }
    }
}

internal fun Double.fixed(digits: Int = 2): String = asDynamic().toFixed(digits) as String

@Composable
internal fun BidDetails(rows: List<WeightedBid>, reference: Double) {
    val stats = remember(rows, reference) { analyseRound(rows, reference) }
    if (stats == null) {
        P { Text("Für diese Runde liegen keine Gebote vor.") }
        return
    }
    var includeReference by remember { mutableStateOf(true) }
    H4 { Text("Gebote pro Anteil") }
    P { Text("Minimum: ${stats.low.bid} € (${stats.low.weight} Anteile)") }
    P { Text("Maximum: ${stats.high.bid} € (${stats.high.weight} Anteile)") }
    P { Text("Verhältnis Max / Min: " + (stats.ratio?.fixed() ?: "–")) }
    P { Text("Richtwert mit Solibeitrag: ${reference.fixed()} €") }
    P { Text("Aktiv abgegeben: " + stats.describe(stats.active)) }
    P { Text("Unter dem Standardgebot: " + stats.describe(stats.below)) }
    P { Text("Ø Gebot pro Anteil: " + (stats.meanPrice?.let { it.fixed() + " €" } ?: "–")) }
    Label {
        CheckboxInput(checked = includeReference, attrs = {
            onInput { includeReference = it.value }
        })
        Text(" Standardgebote im Preisdiagramm anzeigen")
    }
    FrequencyBars(stats.prices(includeReference))
    H4 { Text("Anteile pro Gebot") }
    P { Text("Ø Anteile: ${stats.meanShares.fixed(3)}") }
    FrequencyBars(stats.shares)
}

@Composable
private fun FrequencyBars(bars: List<Frequency>) {
    P { Text("Balkenlänge: Anzahl der Gebote") }
    val peak = bars.maxOfOrNull { it.count }
    if (peak == null) {
        P { Text("Keine Gebote für diese Auswahl.") }
        return
    }
    Div({ style { property("max-height", "18rem"); overflowY("auto") } }) {
        for (bar in bars) {
            Div({ style {
                property("display", "grid")
                property("grid-template-columns", "minmax(7rem, auto) 1fr 4rem")
                property("align-items", "center")
                property("gap", "0.5rem")
            } }) {
                Span { Text(bar.label) }
                Div({ style {
                    property("width", "${100.0 * bar.count / peak}%")
                    property("background-color", "#438A63")
                    property("height", "0.8rem")
                } })
                Span { Text(bar.count.toString()) }
            }
        }
    }
}

@Composable
fun EvaluationSummary(
    targetAmount: Double,
    achievedAmount: Double,
    totalShares: Int
) {
    val difference = (achievedAmount - targetAmount).round(2)
    val targetReached = difference >= 0

    val percentage = if (targetAmount != 0.0) {
        (difference / targetAmount * 100).roundToInt()
    } else {
        0
    }

    Div({
        style {
            property("max-width", "520px")
            width(100.percent)
            property("box-sizing", "border-box")
            property("margin", "0 auto")

            padding(24.px)
            borderRadius(12.px)
            backgroundColor(Color("#F8FBF8"))
        }
    }) {

        H3({
            style {
                marginTop(0.px)
                marginBottom(20.px)
                color(
                    if (targetReached) Color("#438A63")
                    else Color("#C0392B")
                )
            }
        }) {
            Text(
                if (targetReached)
                    "✓ Ziel erreicht!"
                else
                    "Ziel nicht erreicht"
            )
        }

        EvaluationRow("Zielsumme", "$targetAmount €")
        EvaluationRow("Erreichte Summe", "$achievedAmount €")

        Hr({
            style {
                margin(16.px, 0.px)
                border(0.px)
                border(1.px, LineStyle.Solid, Color("#E2E8E4"))
            }
        })

        EvaluationRow(
            "Differenz",
            "${if (difference >= 0) "+" else ""}$difference € ($percentage %)",
            highlighted = true,
            positive = targetReached
        )

        EvaluationRow(
            "Gesamtanzahl Anteile",
            "$totalShares"
        )
    }
}

@Composable
private fun EvaluationRow(
    label: String,
    value: String,
    highlighted: Boolean = false,
    positive: Boolean = true
) {
    Div({
        style {
            display(DisplayStyle.Flex)
            justifyContent(JustifyContent.SpaceBetween)
            alignItems(AlignItems.Center)
            gap(20.px)
            padding(10.px, 0.px)
        }
    }) {

        Span({
            style {
                color(Color("#718078"))
                fontSize(14.px)
            }
        }) {
            Text(label)
        }

        Span({
            style {
                fontWeight(if (highlighted) "700" else "600")
                fontSize(14.px)

                color(
                    if (highlighted) {
                        if (positive) Color("#438A63")
                        else Color("#C0392B")
                    } else {
                        Color("#243B2C")
                    }
                )
            }
        }) {
            Text(value)
        }
    }
}
