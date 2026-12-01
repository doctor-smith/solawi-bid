package org.solyton.solawi.bid.module.bid.action.db

import org.evoleq.exposedx.transaction.resultTransaction
import org.evoleq.ktorx.DbAction
import org.evoleq.ktorx.KlAction
import org.evoleq.ktorx.result.Result
import org.evoleq.ktorx.result.bindSuspend
import org.evoleq.math.MathDsl
import org.evoleq.math.x
import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.and
import org.solyton.solawi.bid.module.bid.data.api.ApiBidRound
import org.solyton.solawi.bid.module.bid.data.api.Bid
import org.solyton.solawi.bid.module.bid.data.api.RoundState
import org.solyton.solawi.bid.module.bid.data.toApiType
import org.solyton.solawi.bid.module.bid.exception.BidRoundException
import org.solyton.solawi.bid.module.bid.schema.*
import org.solyton.solawi.bid.module.bid.schema.BidRound as BidRoundEntity

@MathDsl
val StoreBid: KlAction<Result<Bid>, Result<ApiBidRound>> = KlAction { bid: Result<Bid> ->  DbAction {
    database -> bid bindSuspend  {data -> resultTransaction(database) {

        val stored = storeBid(data)
        stored.toApiType().copy(numberOfShares = (getBidderDetails(stored.bidder) as BidderDetails.SolawiTuebingen).numberOfShares)
    } } x database
} }

fun Transaction.storeBid(bid: Bid): BidRoundEntity {
    // get corresponding round
    val round = Round.find { Rounds.link eq bid.link }.firstOrNull()
        ?: throw BidRoundException.LinkNotPresent(bid.link)

    val auction = lockAuction(round.auction.id.value)
    validateAuctionNotAccepted(auction)

    val bidder = if (auction.shareResultsExported != null) {
        findShareBidder(auction, bid)
    } else {
        auction.bidders.firstOrNull { it.username.equals(bid.username, ignoreCase = true) }
            ?: if (Bidder.find { Bidders.username eq bid.username }.empty()) {
                throw BidRoundException.UnregisteredBidder(bid.username)
            } else {
                throw BidRoundException.RegisteredBidderNotPartOfTheAuction(bid.username)
            }
    }


    // validate round status
    if(round.state != "${RoundState.Started}" )
        throw BidRoundException.RoundNotStarted

    // update bid-round if present,
    // create a new one otherwise
    val bidRound = BidRoundEntity.find {
        (BidRounds.auction eq round.auction.id.value) and
        (BidRounds.round eq round.id.value) and
        (BidRounds.bidder eq bidder.id.value)
    }.firstOrNull()
    return if(bidRound != null) {
        bidRound.amount = bid.amount
        bidRound
    }
    else {
        BidRoundEntity.new{
            this.auction = auction
            this.round = round
            amount = bid.amount
            this.bidder = bidder
        }
    }
}
