package org.solyton.solawi.bid.module.bid.action.db

import kotlinx.coroutines.coroutineScope
import org.evoleq.exposedx.transaction.resultTransaction
import org.evoleq.ktorx.Contextual
import org.evoleq.ktorx.DbAction
import org.evoleq.ktorx.KlAction
import org.evoleq.ktorx.result.Result
import org.evoleq.ktorx.result.bindSuspend
import org.evoleq.math.MathDsl
import org.evoleq.math.x
import org.jetbrains.exposed.sql.Transaction
import org.solyton.solawi.bid.module.bid.data.api.*
import org.solyton.solawi.bid.module.bid.exception.BidRoundException
import org.solyton.solawi.bid.module.bid.schema.AuctionEntity
import org.solyton.solawi.bid.module.bid.schema.AuctionsTable
import org.solyton.solawi.bid.module.bid.schema.BidRoundEntity
import org.solyton.solawi.bid.module.bid.schema.BidRoundsTable
import org.solyton.solawi.bid.module.bid.schema.BidderDetailsSolawiTuebingenEntity
import org.solyton.solawi.bid.module.bid.schema.Round
import org.jetbrains.exposed.sql.SqlExpressionBuilder.inList
import org.jetbrains.exposed.sql.and
import java.util.*

internal const val EXPORT_RESULTS_RIGHT = "EXPORT_RESULTS"

@MathDsl
val ExportResults = KlAction<Result<Contextual<ExportBidRound>>, Result<BidRoundResults>> {
    roundData -> DbAction {
        database -> coroutineScope { roundData bindSuspend {contextual -> resultTransaction(database) {
            exportResults(
                UUID.fromString(contextual.data.auctionId),
                UUID.fromString(contextual.data.roundId),
                contextual.userId
            )
        } } } x database
    }
}

@MathDsl
val EvaluateBidRound = KlAction<Result<Contextual<EvaluateBidRound>>, Result<BidRoundEvaluation>> {
    roundData -> DbAction {
        database -> coroutineScope { roundData bindSuspend {contextual -> resultTransaction(database) {
            evaluateBidRound(
                UUID.fromString(contextual.data.auctionId),
                UUID.fromString(contextual.data.roundId)
            )
        } } } x database
    }
}

@MathDsl
val PreEvaluateBidRound = KlAction<Result<Contextual<PreEvaluateBidRound>>, Result<BidRoundPreEvaluation>> {
    roundData -> DbAction {
        database -> coroutineScope { roundData bindSuspend {contextual -> resultTransaction(database) {
            preEvaluateBidRound(
                UUID.fromString(contextual.data.auctionId),
                UUID.fromString(contextual.data.roundId)
            )
        } } } x database
    }
}


fun Transaction.getResults(auctionId: UUID, roundId: UUID, includeEarlierRounds: Boolean = true): BidRoundResults {
    val auction = readAuction(auctionId)
    val round = readRound(roundId.toString(), auctionId.toString())
    val details = if (auction.shareResultsExported != null) {
        shareBidderDetails(auction)
    } else {
        getBidderDetails(auction).associateBy { it.bidder.id.value }
    }
    return getResults(auction, round, includeEarlierRounds, details)
}

internal fun Transaction.getResults(
    auction: AuctionEntity,
    selectedRound: Round,
    includeEarlierRounds: Boolean,
    details: Map<UUID, BidderDetailsSolawiTuebingenEntity>
): BidRoundResults {
    val roundIds = if (includeEarlierRounds) {
        auction.rounds.filter { it.number <= selectedRound.number }.map { it.id }
    } else {
        listOf(selectedRound.id)
    }
    val bids = BidRoundEntity.find {
        (BidRoundsTable.auction eq auction.id) and (BidRoundsTable.round inList roundIds) and
            (BidRoundsTable.bidder inList details.keys)
    }.groupBy { it.bidder.id.value }.mapValues { (_, entries) -> entries.maxBy { it.round.number } }

    val defaultAmount = when (val auctionDetails = getAuctionDetails(auction)) {
        is AuctionDetails.SolawiTuebingen -> auctionDetails.benchmark + auctionDetails.solidarityContribution
        is AuctionDetails.Empty -> 0.0
    }

    return BidRoundResults(selectedRound.id.value.toString(), auction.bidders.map { bidder ->
        val id = bidder.id.value
        val detail = details[id] ?: throw BidRoundException.MissingBidderDetails
        val bid = bids[id]
        val integrated = auction.shareResultsExported != null
        BidResult(
            username = if (integrated) detail.requireSubscription().userProfile.user.username else bidder.username,
            numberOfShares = detail.numberOfShares,
            amount = bid?.amount ?: defaultAmount,
            hasPlacedBid = bid != null,
            round = bid?.round?.number ?: 0,
            bidderId = id.toString().takeIf { integrated },
            shareSubscriptionId = if (integrated) detail.requireSubscription().id.value.toString() else null
        )
    })
}

fun Transaction.preEvaluateBidRound(auctionId: UUID, roundId: UUID): BidRoundPreEvaluation {
    // Collect data
    val auction = AuctionEntity.find{ AuctionsTable.id eq auctionId}.firstOrNull()
        ?: throw BidRoundException.NoSuchAuction
    val bidRoundResults = getResults(auctionId, roundId)
    val auctionDetails = getAuctionDetails(auction) as AuctionDetails.SolawiTuebingen

    // Start computations
    val totalNumberOfShares = bidRoundResults.results.fold(0) {
            acc, next -> acc + next.numberOfShares
    }

    return BidRoundPreEvaluation(
        auctionDetails = auctionDetails,
        totalNumberOfShares = totalNumberOfShares
    )
}

fun Transaction.evaluateBidRound(auctionId: UUID, roundId: UUID): BidRoundEvaluation {
    // Collect data
    val auction = AuctionEntity.find{ AuctionsTable.id eq auctionId}.firstOrNull()
        ?: throw BidRoundException.NoSuchAuction
    val bidRoundResults = getResults(auctionId, roundId)
    val auctionDetails = getAuctionDetails(auction) as AuctionDetails.SolawiTuebingen

    // Start computations.
    // The targetAmount refers to a year. But the bid amounts refer to
    // single shares and months. Thus,
    // to compute the relevant quantity, each share has to be weighted
    // by its corresponding numberOfShares and the sum has to be multiplied
    // by 12.
    val totalSumOfWeightedBids = 12.0 * bidRoundResults.results.fold(0.0) {
        acc, next -> acc + next.numberOfShares.toDouble() * next.amount
    }
    val totalNumberOfShares = bidRoundResults.results.fold(0) {
        acc, next -> acc + next.numberOfShares
    }
    val weightedBids = bidRoundResults.results.map {
        WeightedBid(
            weight = it.numberOfShares,
            bid = it.amount,
            hasPlacedBid = it.hasPlacedBid
        )
    }

    return BidRoundEvaluation(
        auctionDetails = auctionDetails,
        totalSumOfWeightedBids = totalSumOfWeightedBids,
        totalNumberOfShares = totalNumberOfShares,
        weightedBids = weightedBids
    )
}
