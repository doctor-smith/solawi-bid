package org.solyton.solawi.bid.module.bid.service

import org.solyton.solawi.bid.module.bid.data.bidround.BidRoundResults

fun BidRoundResults.toCsvContent(): String {
    val includeBidderId = bidRoundResults.any { it.bidderId != null }
    return buildString {
        append("Email;Anteile;Gebot;HatGeboten")
        if (includeBidderId) append(";Bieter-ID")
        for (result in bidRoundResults) {
            with(result) {
                append("\n$resultingUsername;$resultingNumberOfShares;$resultingBidAmount;$resultingHasPlacedBid")
                if (includeBidderId) append(";${bidderId.orEmpty()}")
            }
        }
    }
}
