package org.solyton.solawi.bid.module.bid.action.db

import org.evoleq.exposedx.transaction.resultTransaction
import org.evoleq.ktorx.Contextual
import org.evoleq.ktorx.DbAction
import org.evoleq.ktorx.KlAction
import org.evoleq.ktorx.result.Result
import org.evoleq.ktorx.result.bindSuspend
import org.evoleq.math.MathDsl
import org.evoleq.math.x
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.insert
import org.jetbrains.exposed.sql.selectAll
import org.joda.time.DateTime
import org.solyton.solawi.bid.module.application.repository.contextIdOf
import org.solyton.solawi.bid.module.banking.repository.updateSepaMandateDataMappingAmounts
import org.solyton.solawi.bid.module.bid.data.api.Bid
import org.solyton.solawi.bid.module.bid.data.api.BidRoundResults
import org.solyton.solawi.bid.module.bid.data.api.BidderInfo
import org.solyton.solawi.bid.module.bid.data.api.ImportBiddersFromOrganization
import org.solyton.solawi.bid.module.bid.data.toApiType
import org.solyton.solawi.bid.module.bid.exception.BidRoundException
import org.solyton.solawi.bid.module.bid.schema.*
import org.solyton.solawi.bid.module.permission.action.db.isGranted
import org.solyton.solawi.bid.module.permission.action.db.isGrantedOneOf
import org.solyton.solawi.bid.module.permission.PermissionException
import org.solyton.solawi.bid.module.shares.application.SHARE_MANAGEMENT_APPLICATION_NAME
import org.solyton.solawi.bid.module.shares.data.internal.ChangeReason
import org.solyton.solawi.bid.module.shares.data.internal.ChangedBy
import org.solyton.solawi.bid.module.shares.data.internal.ShareStatus
import org.solyton.solawi.bid.module.shares.data.values.ShareSubscriptionId
import org.solyton.solawi.bid.module.shares.repository.next
import org.solyton.solawi.bid.module.shares.schema.*
import java.util.UUID

internal const val SHARE_BIDDER_PREFIX = "share-bidder:"

internal fun Transaction.lockAuction(auctionId: UUID): AuctionEntity =
    AuctionsTable.select(AuctionsTable.id).where { AuctionsTable.id eq auctionId }.forUpdate()
        .firstOrNull()?.let { AuctionEntity.findById(auctionId) }
        ?: throw BidRoundException.NoSuchAuction

private fun organizationOf(auction: AuctionEntity): UUID =
    OrganizationAuctionsTable.select(OrganizationAuctionsTable.organizationId)
        .where { OrganizationAuctionsTable.auctionId eq auction.id }
        .singleOrNull()?.get(OrganizationAuctionsTable.organizationId)
        ?: throw PermissionException.AccessDenied

@MathDsl
val ImportBiddersFromOrganization = KlAction { input: Result<Contextual<ImportBiddersFromOrganization>> -> DbAction {
    database: Database -> input bindSuspend { request ->
        resultTransaction(database) {
            val auction = lockAuction(UUID.fromString(request.data.auctionId.value))
            validateAuctionNotAccepted(auction)
            val organizationId = organizationOf(auction)
            if (organizationId != UUID.fromString(request.data.organizationId.value) ||
                !isGranted(request.userId, auction.context.id.value, "IMPORT_BIDDERS")
            ) throw PermissionException.AccessDenied

            val sharesContext = contextIdOf(organizationId, SHARE_MANAGEMENT_APPLICATION_NAME)
            if (!isGrantedOneOf(request.userId, sharesContext, listOf(
                    "READ_SHARE_SUBSCRIPTIONS", "MANAGE_SHARE_SUBSCRIPTIONS", "MANAGE_SHARES"
                ))
            ) throw PermissionException.AccessDenied

            val existing = if (auction.shareResultsExported == null) {
                if (!auction.bidders.empty()) {
                    throw BidRoundException.InvalidShareAuction("Existing bidders have no verified subscription mapping")
                }
                emptyMap()
            } else {
                shareBidderDetails(auction, organizationId).values.associateBy { it.requireSubscription().id }
            }

            val offers = (ShareOffersTable innerJoin ShareTypesTable).select(ShareOffersTable.id)
                .where { ShareTypesTable.providerId eq organizationId }
                .map { it[ShareOffersTable.id] }
            val subscriptions = ShareSubscriptionEntity.find { ShareSubscriptionsTable.shareOfferId inList offers }
                .filter { it.status.isEqualTo(ShareStatus.ClearedForAuction) }
            val added = subscriptions.filterNot { it.id in existing }.map { subscription ->
                val bidderId = UUID.randomUUID()
                val bidder = BidderEntity.new(bidderId) {
                    username = SHARE_BIDDER_PREFIX + bidderId
                    type = auction.type
                    createdBy = request.userId
                }
                val detail = BidderDetailsSolawiTuebingenEntity.new {
                    this.bidder = bidder
                    this.subscription = subscription
                    weblingId = 0
                    numberOfShares = subscription.numberOfShares
                    createdBy = request.userId
                }
                AuctionBiddersTable.insert {
                    it[auctionId] = auction.id
                    it[AuctionBiddersTable.bidderId] = bidder.id
                }
                detail
            }
            auction.shareResultsExported = false
            auction.toApiType().copy(
                auctionDetails = getAuctionDetails(auction),
                bidderInfo = (existing.values + added).map {
                    BidderInfo(it.bidder.id.value.toString(), it.numberOfShares,
                        ShareSubscriptionId(it.requireSubscription().id.value.toString()))
                }
            )
        }
    } x database
} }

internal fun BidderDetailsSolawiTuebingenEntity.requireSubscription(): ShareSubscriptionEntity =
    subscription ?: throw BidRoundException.InvalidShareAuction("Share subscription no longer exists")

internal fun Transaction.shareBidderDetails(
    auction: AuctionEntity,
    organizationId: UUID = organizationOf(auction),
    lockSubscriptions: Boolean = false
): Map<UUID, BidderDetailsSolawiTuebingenEntity> {
    val bidders = auction.bidders.map { it.id.value }.toSet()
    val rows = BidderDetailsSolawiTuebingenTable.selectAll()
        .where { BidderDetailsSolawiTuebingenTable.bidderId inList bidders }.toList()
    val details = rows.associateBy { it[BidderDetailsSolawiTuebingenTable.bidderId].value }
    if (details.keys != bidders || rows.size != details.size) {
        throw BidRoundException.InvalidShareAuction("Missing or ambiguous bidder details for integrated auction")
    }

    val subscriptions = rows.mapNotNull { it[BidderDetailsSolawiTuebingenTable.shareSubscriptionId] }
    if (subscriptions.size != bidders.size || subscriptions.toSet().size != bidders.size) {
        throw BidRoundException.InvalidShareAuction("Missing or ambiguous share subscription mapping")
    }

    if (lockSubscriptions) {
        val locked = ShareSubscriptionsTable.select(ShareSubscriptionsTable.id)
            .where { ShareSubscriptionsTable.id inList subscriptions }
            .orderBy(ShareSubscriptionsTable.id).forUpdate().toList()
        if (locked.size != subscriptions.size) {
            throw BidRoundException.InvalidShareAuction("Share subscription no longer exists")
        }
    }

    return details.mapValues { (_, row) ->
        val detail = BidderDetailsSolawiTuebingenEntity.wrapRow(row)
        val subscription = detail.requireSubscription()
        if (subscription.shareOffer.shareType.providerId != organizationId) throw PermissionException.AccessDenied
        detail
    }
}

internal fun Transaction.findShareBidder(auction: AuctionEntity, bid: Bid): BidderEntity {
    val matches = shareBidderDetails(auction).values.filter {
        it.requireSubscription().userProfile.user.username.equals(bid.username, ignoreCase = true) &&
            (bid.bidderId == null || it.bidder.id.value.toString() == bid.bidderId)
    }
    if (matches.size > 1) throw BidRoundException.AmbiguousBidder
    return matches.singleOrNull()?.bidder ?: throw BidRoundException.UnregisteredBidder(bid.username)
}

internal fun Transaction.exportResults(auctionId: UUID, roundId: UUID, actor: UUID): BidRoundResults {
    val auction = lockAuction(auctionId)
    val round = readRound(roundId.toString(), auctionId.toString())
    if (!isGranted(actor, auction.context.id.value, EXPORT_RESULTS_RIGHT)) throw PermissionException.AccessDenied

    val acceptedRound = AcceptedRoundEntity.find { AcceptedRoundsTable.auctionId eq auction.id }.singleOrNull()
    if (auction.shareResultsExported == null || acceptedRound?.round?.id != round.id) {
        return getResults(auctionId, roundId)
    }

    val organizationId = requireShareWriteAccess(auction, actor)
    if (auction.shareResultsExported == false) {
        throw BidRoundException.InvalidShareAuction("Auction results have not been written back to share subscriptions")
    }
    val details = shareBidderDetails(auction, organizationId)
    if (details.isEmpty()) throw BidRoundException.InvalidShareAuction("No share subscription results to export")
    return getResults(auction, round, includeEarlierRounds = true, details = details)
}

private fun Transaction.requireShareWriteAccess(auction: AuctionEntity, actor: UUID): UUID {
    val organizationId = organizationOf(auction)
    val sharesContext = contextIdOf(organizationId, SHARE_MANAGEMENT_APPLICATION_NAME)
    if (!isGrantedOneOf(actor, sharesContext, listOf(
            "UPDATE_SHARE_SUBSCRIPTIONS", "MANAGE_SHARE_SUBSCRIPTIONS", "MANAGE_SHARES"
        ))
    ) throw PermissionException.AccessDenied
    return organizationId
}

internal fun Transaction.writeShareResults(auction: AuctionEntity, round: RoundEntity, actor: UUID): BidRoundResults {
    val organizationId = requireShareWriteAccess(auction, actor)
    val details = shareBidderDetails(auction, organizationId, lockSubscriptions = true)
    if (details.isEmpty()) throw BidRoundException.InvalidShareAuction("No share subscription results to export")
    val results = getResults(auction, round, includeEarlierRounds = true, details = details)
    val updatedAt = DateTime.now()
    val mappingAmounts = mutableMapOf<UUID, Double>()
    for (result in results.results) {
        val subscription = details.getValue(UUID.fromString(checkNotNull(result.bidderId))).requireSubscription()
        val matchesSubscription = subscription.status.isEqualTo(ShareStatus.ClearedForAuction) &&
            subscription.numberOfShares == result.numberOfShares
        val validPrice = result.amount.isFinite() && result.amount >= 0.0
        val mappingAmount = result.amount * result.numberOfShares
        if (!matchesSubscription || !validPrice || !mappingAmount.isFinite()) {
            throw BidRoundException.InvalidShareAuction("Subscription cannot accept this auction result")
        }

        next(
            shareSubscriptionId = subscription.id.value,
            nextState = ShareStatus.Subscribed,
            reason = ChangeReason.SUBSCRIPTION_APPROVED,
            changedBy = ChangedBy.PROVIDER,
            modifier = actor,
            comment = "Auction ${auction.id.value}, round ${round.id.value}",
            providerId = organizationId
        )
        subscription.pricePerShare = result.amount
        subscription.modifiedAt = updatedAt
        subscription.modifiedBy = actor
        mappingAmounts[subscription.id.value] = mappingAmount
    }
    updateSepaMandateDataMappingAmounts(actor, mappingAmounts)
    auction.shareResultsExported = true
    return results
}
