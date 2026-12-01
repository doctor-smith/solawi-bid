package org.solyton.solawi.bid.module.bid.service

import org.solyton.solawi.bid.module.bid.data.bidround.BidRoundResults

fun BidRoundResults.toCsvContent(): String {
    val includeSubscriptionId = bidRoundResults.any { it.shareSubscriptionId != null }
    return buildString {
        append("Email;Anteile;Gebot;HatGeboten")
        if (includeSubscriptionId) append(";Subscription-ID")
        for (result in bidRoundResults) {
            with(result) {
                append("\n$resultingUsername;$resultingNumberOfShares;$resultingBidAmount;$resultingHasPlacedBid")
                if (includeSubscriptionId) append(";${shareSubscriptionId.orEmpty()}")
            }
        }
    }
}
