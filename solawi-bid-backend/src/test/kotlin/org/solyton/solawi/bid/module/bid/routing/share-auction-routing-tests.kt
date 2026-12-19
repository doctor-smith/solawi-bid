package org.solyton.solawi.bid.module.bid.routing

import com.typesafe.config.ConfigFactory
import io.ktor.client.HttpClient
import io.ktor.client.request.*
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.*
import io.ktor.server.config.HoconApplicationConfig
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.LocalDateTime
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.evoleq.ktorx.headers.Header
import org.evoleq.ktorx.result.Result
import org.evoleq.ktorx.result.ResultSerializer
import org.evoleq.uuid.UUID_ZERO
import org.jetbrains.exposed.sql.Database
import org.jetbrains.exposed.sql.SchemaUtils
import org.jetbrains.exposed.sql.Transaction
import org.jetbrains.exposed.sql.and
import org.jetbrains.exposed.sql.transactions.transaction
import org.joda.time.DateTime
import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.Api
import org.solyton.solawi.bid.module.application.repository.createApplication
import org.solyton.solawi.bid.module.application.repository.createLifecycleStage
import org.solyton.solawi.bid.module.application.repository.createUserRoleContext
import org.solyton.solawi.bid.module.application.routing.findUserId
import org.solyton.solawi.bid.module.application.schema.ApplicationEntity
import org.solyton.solawi.bid.module.application.schema.ApplicationsTable
import org.solyton.solawi.bid.module.application.schema.OrganizationApplicationContextEntity
import org.solyton.solawi.bid.module.banking.data.*
import org.solyton.solawi.bid.module.banking.repository.*
import org.solyton.solawi.bid.module.banking.schema.*
import org.solyton.solawi.bid.module.bid.action.db.addRound
import org.solyton.solawi.bid.module.bid.action.db.createAuction
import org.solyton.solawi.bid.module.bid.action.db.setAuctionDetails
import org.solyton.solawi.bid.module.bid.data.api.*
import org.solyton.solawi.bid.module.bid.data.values.AuctionId
import org.solyton.solawi.bid.module.bid.schema.AcceptedRoundEntity
import org.solyton.solawi.bid.module.bid.schema.AcceptedRoundsTable
import org.solyton.solawi.bid.module.bid.schema.AuctionBiddersTable
import org.solyton.solawi.bid.module.bid.schema.AuctionEntity
import org.solyton.solawi.bid.module.bid.schema.BidderDetailsSolawiTuebingenEntity
import org.solyton.solawi.bid.module.bid.schema.BidderDetailsSolawiTuebingenTable
import org.solyton.solawi.bid.module.bid.schema.RoundEntity
import org.solyton.solawi.bid.module.permission.action.db.isGranted
import org.solyton.solawi.bid.module.permission.repository.*
import org.solyton.solawi.bid.module.permission.schema.ContextEntity
import org.solyton.solawi.bid.module.permission.schema.RightEntity
import org.solyton.solawi.bid.module.permission.schema.RightsTable
import org.solyton.solawi.bid.module.shares.application.SHARE_MANAGEMENT_APPLICATION_NAME
import org.solyton.solawi.bid.module.shares.data.internal.ChangeReason
import org.solyton.solawi.bid.module.shares.data.internal.ChangedBy
import org.solyton.solawi.bid.module.shares.data.internal.ShareStatus
import org.solyton.solawi.bid.module.shares.repository.createShareOffer
import org.solyton.solawi.bid.module.shares.repository.createShareType
import org.solyton.solawi.bid.module.shares.repository.updateShareSubscription
import org.solyton.solawi.bid.module.shares.schema.*
import org.solyton.solawi.bid.module.testFramework.getTestToken
import org.solyton.solawi.bid.module.user.schema.OrganizationEntity
import org.solyton.solawi.bid.module.user.schema.UserEntity
import org.solyton.solawi.bid.module.user.schema.UserProfileEntity
import org.solyton.solawi.bid.module.user.data.api.userprofile.CreateAddress
import org.solyton.solawi.bid.module.user.data.api.userprofile.CreateUserProfile
import org.solyton.solawi.bid.module.user.repository.createUserProfile
import org.solyton.solawi.bid.module.values.Firstname
import org.solyton.solawi.bid.module.values.Lastname
import org.solyton.solawi.bid.module.values.PhoneNumber
import org.solyton.solawi.bid.module.values.ProviderId
import org.solyton.solawi.bid.module.values.UserId
import java.io.File
import java.util.UUID
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ShareAuctionRoutingTests : ShareAuctionFixture() {
    @Api @Test
    fun flexibleSubscriptionPriceUpdateWorksWithoutMandateMapping() = withAuction { _, db, fixture ->
        transaction(db) {
            val subscription = ShareSubscriptionEntity[fixture.ownSubscriptions[0]]
            updateShareSubscription(
                shareSubscriptionId = subscription.id.value,
                shareOfferId = subscription.shareOffer.id.value,
                userProfileId = subscription.userProfile.id.value,
                status = ShareStatus.ClearedForAuction,
                distributionPointId = subscription.distributionPoint?.id?.value,
                fiscalYearId = subscription.fiscalYear.id.value,
                numberOfShares = subscription.numberOfShares,
                pricePerShare = 42.0,
                ahcAuthorized = subscription.ahcAuthorized,
                coSubscribers = emptyList(),
                modifier = UUID_ZERO,
            )

            assertEquals(42.0, ShareSubscriptionEntity[subscription.id.value].pricePerShare)
            assertEquals(0L, SepaPaymentTemplateEntity.count())
        }
    }

    @Api @Test
    fun flexibleSubscriptionPriceUpdateSynchronizesSharedTemplateWithoutChangingPayments() = withAuction { _, db, fixture ->
        val banking = transaction(db) {
            val banking = createAuctionBankingFixture()
            attachSepaMandate(UUID_ZERO, banking.mandateId, fixture.ownSubscriptions[0], 10.0, banking.collectionId)
            attachSepaMandate(UUID_ZERO, banking.mandateId, fixture.ownSubscriptions[1], 20.0, banking.collectionId)
            attachSepaMandate(UUID_ZERO, banking.mandateId, banking.unrelatedReferenceId, 5.0, banking.collectionId)
            createPayment(UUID_ZERO, banking.mandateId, banking.collectionId, 99.0, org.joda.time.LocalDate.now())
            banking
        }

        transaction(db) {
            val subscription = ShareSubscriptionEntity[fixture.ownSubscriptions[0]]
            updateShareSubscription(
                shareSubscriptionId = subscription.id.value,
                shareOfferId = subscription.shareOffer.id.value,
                userProfileId = subscription.userProfile.id.value,
                status = ShareStatus.ClearedForAuction,
                distributionPointId = subscription.distributionPoint?.id?.value,
                fiscalYearId = subscription.fiscalYear.id.value,
                numberOfShares = subscription.numberOfShares,
                pricePerShare = 15.0,
                ahcAuthorized = subscription.ahcAuthorized,
                coSubscribers = emptyList(),
                modifier = UUID_ZERO,
            )

            assertEquals(15.0, ShareSubscriptionEntity[subscription.id.value].pricePerShare)
            assertEquals(listOf(15.0), mappingAmounts(fixture.ownSubscriptions[0]))
            assertEquals(listOf(20.0), mappingAmounts(fixture.ownSubscriptions[1]))
            assertEquals(listOf(5.0), mappingAmounts(banking.unrelatedReferenceId))
            assertEquals(40.0, paymentTemplateAmount(banking))
            assertEquals(listOf(99.0), paymentAmounts(banking))
        }
    }

    @Api @Test
    fun sameNamesKeepDistinctResultsAndImportAndExportCanBeRepeated() = withAuction { client, db, fixture ->
        val context = AuctionScenarioContext(client, db)
        val imported = importShareSubscriptions(context, fixture)
        val bids = placeDistinctBids(context, imported)
        val preview = previewBidResults(context, bids)
        val accepted = acceptAuctionRound(context, preview)
        val exported = exportAcceptedResults(context, accepted)
        verifyPersistedResults(context, exported)
    }

    @Api @Test
    fun acceptanceUpdatesMappingsAndSharedTemplateAtomicallyWithoutChangingPayments() = withAuction { client, db, fixture ->
        val banking = transaction(db) {
            val banking = createAuctionBankingFixture()
            attachSepaMandate(UUID_ZERO, banking.mandateId, fixture.ownSubscriptions[0], 10.0, banking.collectionId)
            attachSepaMandate(UUID_ZERO, banking.mandateId, fixture.ownSubscriptions[1], 20.0, banking.collectionId)
            attachSepaMandate(UUID_ZERO, banking.mandateId, banking.unrelatedReferenceId, 5.0, banking.collectionId)
            attachSepaMandate(UUID_ZERO, banking.mandateId, fixture.ownSubscriptions[1], 21.0)
            val payment = createPayment(
                UUID_ZERO, banking.mandateId, banking.collectionId, 99.0,
                org.joda.time.LocalDate.now()
            )
            assertEquals(99.0, payment.amount)
            banking
        }
        client.importShares(fixture).success<Auction>()
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(MANAGER, fixture.link, 12.5)))
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(OBSERVER, fixture.link, 23.75)))

        val invalidSubscriptionId = fixture.ownSubscriptions.last()
        transaction(db) { ShareSubscriptionEntity[invalidSubscriptionId].status = status(ShareStatus.PendingActivation) }
        val beforeRejectedAcceptance = transaction(db) {
            subscriptions() to bankingSnapshot(banking, fixture.ownSubscriptions)
        }
        val rejected = client.accept(fixture)
        assertEquals(HttpStatusCode.Conflict, rejected.status, rejected.bodyAsText())
        transaction(db) {
            assertEquals(beforeRejectedAcceptance.first, subscriptions())
            assertEquals(beforeRejectedAcceptance.second, bankingSnapshot(banking, fixture.ownSubscriptions))
            assertEquals(0L, ShareSubscriptionStatusHistoryEntry.count())
            assertEquals(0L, AcceptedRoundEntity.count())
        }

        transaction(db) { ShareSubscriptionEntity[invalidSubscriptionId].status = status(ShareStatus.ClearedForAuction) }
        client.accept(fixture).success<AcceptedRound>()
        transaction(db) {
            assertEquals(listOf(12.5), mappingAmounts(fixture.ownSubscriptions[0]))
            assertEquals(listOf(47.5, 47.5), mappingAmounts(fixture.ownSubscriptions[1]).sorted())
            assertEquals(listOf(5.0), mappingAmounts(banking.unrelatedReferenceId))
            assertEquals(65.0, paymentTemplateAmount(banking))
            assertEquals(listOf(99.0), paymentAmounts(banking))
            assertEquals(2L, ShareSubscriptionStatusHistoryEntry.count())
        }

        val repeatedAcceptance = client.accept(fixture)
        assertEquals(HttpStatusCode.Forbidden, repeatedAcceptance.status, repeatedAcceptance.bodyAsText())
        transaction(db) {
            assertEquals(listOf(12.5), mappingAmounts(fixture.ownSubscriptions[0]))
            assertEquals(listOf(47.5, 47.5), mappingAmounts(fixture.ownSubscriptions[1]).sorted())
            assertEquals(65.0, paymentTemplateAmount(banking))
            assertEquals(listOf(99.0), paymentAmounts(banking))
            assertEquals(2L, ShareSubscriptionStatusHistoryEntry.count())
        }
    }

    @Api @Test
    fun acceptanceCreatesMissingPaymentTemplateFromUpdatedMappings() = withAuction { client, db, fixture ->
        val banking = transaction(db) {
            val banking = createAuctionBankingFixture()
            SepaMandateDataMapping.new {
                createdBy = UUID_ZERO
                mandate = SepaMandateEntity[banking.mandateId]
                referenceId = fixture.ownSubscriptions[0]
                collection = SepaCollectionEntity[banking.collectionId]
                amount = 10.0
            }
            banking
        }
        client.importShares(fixture).success<Auction>()
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(MANAGER, fixture.link, 12.5)))
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(OBSERVER, fixture.link, 23.75)))

        transaction(db) { assertEquals(0L, SepaPaymentTemplateEntity.count()) }
        client.accept(fixture).success<AcceptedRound>()

        transaction(db) {
            assertEquals(12.5, paymentTemplateAmount(banking))
            assertEquals(listOf(12.5), mappingAmounts(fixture.ownSubscriptions[0]))
            assertEquals(emptyList(), mappingAmounts(fixture.ownSubscriptions[1]))
            val subscriptionWithoutMapping = ShareSubscriptionEntity[fixture.ownSubscriptions[1]]
            assertEquals(23.75, subscriptionWithoutMapping.pricePerShare)
            assertEquals(ShareStatus.Subscribed.value, subscriptionWithoutMapping.status.name)
        }
    }

    @Api @Test
    fun acceptanceUpdatesMappingWithoutCollectionWithoutCreatingTemplate() = withAuction { client, db, fixture ->
        val banking = transaction(db) {
            val banking = createAuctionBankingFixture()
            SepaMandateDataMapping.new {
                createdBy = UUID_ZERO
                mandate = SepaMandateEntity[banking.mandateId]
                referenceId = fixture.ownSubscriptions[0]
                collection = null
                amount = 10.0
            }
            banking
        }
        client.importShares(fixture).success<Auction>()
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(MANAGER, fixture.link, 12.5)))
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(OBSERVER, fixture.link, 23.75)))
        client.accept(fixture).success<AcceptedRound>()

        transaction(db) {
            assertEquals(listOf(12.5), mappingAmounts(fixture.ownSubscriptions[0]))
            assertEquals(0L, SepaPaymentTemplateEntity.count())
        }
    }

    @Api @Test
    fun bankingSynchronizationFailureRollsBackAcceptance() = withAuction { client, db, fixture ->
        val banking = transaction(db) {
            val banking = createAuctionBankingFixture()
            attachSepaMandate(UUID_ZERO, banking.mandateId, fixture.ownSubscriptions[0], 10.0, banking.collectionId)
            exec("ALTER TABLE sepa_payment_templates ADD CONSTRAINT test_template_limit CHECK (amount <= 10)")
            banking
        }
        client.importShares(fixture).success<Auction>()
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(MANAGER, fixture.link, 12.5)))
        val before = transaction(db) { subscriptions() to bankingSnapshot(banking, fixture.ownSubscriptions) }

        val response = client.accept(fixture)
        assertEquals(HttpStatusCode.InternalServerError, response.status, response.bodyAsText())
        transaction(db) {
            assertEquals(before.first, subscriptions())
            assertEquals(before.second, bankingSnapshot(banking, fixture.ownSubscriptions))
            assertEquals(0L, ShareSubscriptionStatusHistoryEntry.count())
            assertEquals(0L, AcceptedRoundEntity.count())
            assertEquals(false, AuctionEntity[UUID.fromString(fixture.auction)].shareResultsExported)
        }
    }

    private suspend fun importShareSubscriptions(
        context: AuctionScenarioContext,
        fixture: Fixture
    ): ImportedAuctionShares {
        val imported = context.client.importShares(fixture).success<Auction>().bidderInfo
        assertEquals(2, imported.size)
        val bySubscription = imported.associateBy { it.shareSubscriptionId?.value }
        assertEquals(fixture.ownSubscriptions.map(UUID::toString).toSet(), bySubscription.keys)
        coroutineScope {
            val repeated = List(2) { async { context.client.importShares(fixture).success<Auction>().bidderInfo.toSet() } }
            repeated.forEach { assertEquals(imported.toSet(), it.await()) }
        }
        transaction(context.database) {
            assertEquals(2L, AuctionBiddersTable.select(AuctionBiddersTable.id)
                .where { AuctionBiddersTable.auctionId eq UUID.fromString(fixture.auction) }.count())
        }
        return ImportedAuctionShares(fixture, bySubscription)
    }

    private suspend fun placeDistinctBids(
        context: AuctionScenarioContext,
        imported: ImportedAuctionShares
    ): BidsPlaced {
        val before = transaction(context.database) { subscriptions() }
        val fixture = imported.fixture
        val bids = listOf(Bid(MANAGER, fixture.link, 12.5), Bid(OBSERVER, fixture.link, 23.75))
        bids.forEach { bid -> assertIs<Result.Success<BidRound>>(context.client.sendBid(bid)) }
        return BidsPlaced(imported, before, bids)
    }

    private suspend fun previewBidResults(context: AuctionScenarioContext, bids: BidsPlaced): BidResultsPreviewed {
        val preview = context.client.export(bids.imported.fixture).success<BidRoundResults>()
        assertEquals(bids.before, transaction(context.database) { subscriptions() })
        return BidResultsPreviewed(bids, preview)
    }

    private suspend fun acceptAuctionRound(
        context: AuctionScenarioContext,
        preview: BidResultsPreviewed
    ): AcceptedAuctionRound {
        val accepted = context.client.accept(preview.bids.imported.fixture).success<AcceptedRound>()
        val bids = preview.bids
        val fixture = bids.imported.fixture
        val afterAcceptance = transaction(context.database) {
            assertEquals(2L, ShareSubscriptionStatusHistoryEntry.count())
            ShareSubscriptionStatusHistoryEntry.all().forEach {
                assertEquals(ShareStatus.ClearedForAuction.value, it.fromStatus?.name)
                assertEquals(ShareStatus.Subscribed.value, it.toStatus.name)
                assertEquals(ChangeReason.SUBSCRIPTION_APPROVED, it.reason)
                assertEquals(ChangedBy.PROVIDER, it.changedBy)
                assertEquals(findUserId(MANAGER), it.humanModifierId)
            }
            subscriptions()
        }
        assertEquals(bids.bids.map { it.amount }, fixture.ownSubscriptions.map { afterAcceptance.getValue(it).price })
        assertEquals(
            List(2) { ShareStatus.Subscribed.value },
            fixture.ownSubscriptions.map { afterAcceptance.getValue(it).status }
        )
        assertEquals(
            bids.before.getValue(fixture.foreignSubscription),
            afterAcceptance.getValue(fixture.foreignSubscription)
        )
        return AcceptedAuctionRound(preview, accepted, afterAcceptance)
    }

    private suspend fun exportAcceptedResults(
        context: AuctionScenarioContext,
        accepted: AcceptedAuctionRound
    ): ExportedAuctionResults {
        val bids = accepted.preview.bids
        val fixture = bids.imported.fixture
        val exported = coroutineScope {
            val first = async { context.client.export(fixture).success<BidRoundResults>() }
            val second = async { context.client.export(fixture).success<BidRoundResults>() }
            first.await().also { assertEquals(it, second.await()) }
        }
        assertEquals(accepted.preview.results, exported)
        assertEquals(
            bids.bids.map { it.amount },
            bids.bids.map { bid -> exported.results.single { it.username == bid.username }.amount }
        )
        for ((id, bid) in fixture.ownSubscriptions.zip(bids.bids)) {
            val bidder = bids.imported.biddersBySubscription.getValue(id.toString())
            val result = exported.results.single { it.bidderId == bidder.id }
            assertEquals(bid.amount, result.amount)
            assertEquals(id.toString(), result.shareSubscriptionId)
        }
        return ExportedAuctionResults(accepted, exported)
    }

    private suspend fun verifyPersistedResults(context: AuctionScenarioContext, exported: ExportedAuctionResults) {
        val bids = exported.accepted.preview.bids
        val fixture = bids.imported.fixture
        val after = transaction(context.database) {
            assertEquals(2L, ShareSubscriptionStatusHistoryEntry.count())
            assertEquals(2, ShareSubscriptionStatusHistoryEntry.all().map { it.shareSubscription.id }.toSet().size)
            subscriptions()
        }
        assertEquals(exported.accepted.afterAcceptance, after)
        assertEquals(bids.bids.map { it.amount }, fixture.ownSubscriptions.map { after.getValue(it).price })
        assertEquals(
            List(2) { ShareStatus.Subscribed.value },
            fixture.ownSubscriptions.map { after.getValue(it).status }
        )
        assertEquals(bids.before.getValue(fixture.foreignSubscription), after.getValue(fixture.foreignSubscription))
        assertEquals(exported.results, context.client.export(fixture).success<BidRoundResults>())
        transaction(context.database) {
            assertEquals(after, subscriptions())
            assertEquals(2L, ShareSubscriptionStatusHistoryEntry.count())
        }
    }

    @Api @Test
    fun twoSubscriptionsOfOneAccountRequireAnExplicitBidderId() = withAuction { client, db, fixture ->
        val (first, second) = fixture.ownSubscriptions
        transaction(db) { ShareSubscriptionEntity[second].userProfile = ShareSubscriptionEntity[first].userProfile }
        val bidders = client.importShares(fixture).success<Auction>().bidderInfo
        assertEquals(2, bidders.size)
        val ambiguous = client.post("bid/send") {
            contentType(ContentType.Application.Json)
            setBody(Json.encodeToString(Bid(MANAGER, fixture.link, 10.0)))
        }
        assertEquals(HttpStatusCode.Conflict, ambiguous.status)
        for ((bidder, amount) in bidders.zip(listOf(12.5, 23.75))) {
            assertIs<Result.Success<BidRound>>(client.sendBid(Bid(MANAGER, fixture.link, amount, bidder.id)))
        }
        client.accept(fixture).success<AcceptedRound>()
        val results = client.export(fixture).success<BidRoundResults>().results
        assertEquals(setOf(MANAGER), results.map { it.username }.toSet())
        assertEquals(
            bidders.map { it.id }.zip(listOf(12.5, 23.75)).toMap(),
            results.associate { requireNotNull(it.bidderId) to it.amount }
        )
        assertEquals(
            bidders.associate { it.id to it.shareSubscriptionId!!.value },
            results.associate { requireNotNull(it.bidderId) to it.shareSubscriptionId }
        )
    }

    @Api @Test
    fun invalidMappingsStatusesAndPermissionsLeaveEverySubscriptionUnchanged() = withAuction { client, db, fixture ->
        val bidders = client.importShares(fixture).success<Auction>().bidderInfo.associateBy { it.shareSubscriptionId?.value }
        val (first, second) = fixture.ownSubscriptions
        val secondBidder = UUID.fromString(bidders.getValue(second.toString()).id)
        fun mapSecondTo(id: UUID?) = transaction(db) {
            BidderDetailsSolawiTuebingenEntity.find { BidderDetailsSolawiTuebingenTable.bidderId eq secondBidder }
                .single().subscription = id?.let { ShareSubscriptionEntity[it] }
        }
        suspend fun assertRejected(status: HttpStatusCode, token: String = fixture.token) {
            val (before, historyBefore) = transaction(db) { subscriptions() to ShareSubscriptionStatusHistoryEntry.count() }
            val response = client.accept(fixture, token)
            assertEquals(status, response.status, response.bodyAsText())
            transaction(db) {
                assertEquals(before, subscriptions())
                assertEquals(historyBefore, ShareSubscriptionStatusHistoryEntry.count())
                assertEquals(false, AuctionEntity[UUID.fromString(fixture.auction)].shareResultsExported)
                assertEquals(0L, AcceptedRoundEntity.find {
                    AcceptedRoundsTable.auctionId eq UUID.fromString(fixture.auction)
                }.count())
            }
        }

        mapSecondTo(null)
        assertRejected(HttpStatusCode.Conflict)
        mapSecondTo(first)
        assertRejected(HttpStatusCode.Conflict)
        mapSecondTo(fixture.foreignSubscription)
        assertRejected(HttpStatusCode.Forbidden)
        mapSecondTo(second)
        val lastBidderId = client.export(fixture).success<BidRoundResults>().results.last().bidderId
        val lastSubscription = UUID.fromString(bidders.values.single { it.id == lastBidderId }.shareSubscriptionId!!.value)
        transaction(db) { ShareSubscriptionEntity[lastSubscription].status = status(ShareStatus.PendingActivation) }
        assertRejected(HttpStatusCode.Conflict)
        transaction(db) { ShareSubscriptionEntity[lastSubscription].status = status(ShareStatus.ClearedForAuction) }
        assertRejected(HttpStatusCode.Forbidden, fixture.observerToken)
        transaction(db) {
            val context = ContextEntity[UUID.fromString(fixture.context)]
            grantRights(context, findUserId(EXPORT_ONLY), "UPDATE_AUCTION")
            assertEquals(true, isGranted(findUserId(EXPORT_ONLY), context.id.value, "UPDATE_AUCTION"))
        }
        assertRejected(HttpStatusCode.Forbidden, fixture.exportOnlyToken)

        transaction(db) {
            val foreign = ShareSubscriptionEntity[fixture.foreignSubscription]
            foreign.status = status(ShareStatus.RollingOver)
            ShareSubscriptionStatusHistoryEntry.new {
                shareSubscription = ShareSubscriptionEntity[second]
                rollingOverFromShareSubscription = foreign
                toStatus = status(ShareStatus.ClearedForAuction)
                reason = ChangeReason.ROLLOVER
                changedBy = ChangedBy.SYSTEM
            }
        }
        assertRejected(HttpStatusCode.Forbidden)
    }

    @Api @Test
    fun acceptedLegacyAuctionExportFailsWithoutChangingSharesOrBanking() = withAuction { client, db, fixture ->
        val banking = transaction(db) {
            val banking = createAuctionBankingFixture()
            attachSepaMandate(UUID_ZERO, banking.mandateId, fixture.ownSubscriptions[0], 10.0, banking.collectionId)
            createPayment(UUID_ZERO, banking.mandateId, banking.collectionId, 99.0, org.joda.time.LocalDate.now())
            banking
        }
        client.importShares(fixture).success<Auction>()
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(MANAGER, fixture.link, 12.5)))
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(OBSERVER, fixture.link, 23.75)))
        transaction(db) {
            AcceptedRoundEntity.new {
                auction = AuctionEntity[UUID.fromString(fixture.auction)]
                round = RoundEntity[UUID.fromString(fixture.round)]
            }
        }
        val before = transaction(db) { subscriptions() to bankingSnapshot(banking, fixture.ownSubscriptions) }
        val denied = client.export(fixture, fixture.exportOnlyToken)
        assertEquals(HttpStatusCode.Forbidden, denied.status, denied.bodyAsText())
        repeat(2) {
            val response = client.export(fixture)
            val body = response.bodyAsText()
            assertEquals(HttpStatusCode.Conflict, response.status, body)
            assertContains(body, "Auction results have not been written back to share subscriptions")
            transaction(db) {
                assertEquals(before.first, subscriptions())
                assertEquals(before.second, bankingSnapshot(banking, fixture.ownSubscriptions))
                assertEquals(0L, ShareSubscriptionStatusHistoryEntry.count())
                assertEquals(1L, AcceptedRoundEntity.count())
                assertEquals(false, AuctionEntity[UUID.fromString(fixture.auction)].shareResultsExported)
            }
        }
    }

    @Api @Test
    fun acceptanceUsesLatestBidIncludingEarlierRounds() = withAuction { client, db, fixture ->
        client.importShares(fixture).success<Auction>()
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(MANAGER, fixture.link, 12.5)))
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(OBSERVER, fixture.link, 23.75)))
        val later = transaction(db) {
            RoundEntity[UUID.fromString(fixture.round)].state = RoundState.Stopped.toString()
            val round = addRound(CreateRound(fixture.auction))
            round.state = RoundState.Started.toString()
            fixture.copy(round = round.id.value.toString(), link = round.link)
        }
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(OBSERVER, later.link, 30.0)))
        client.accept(later).success<AcceptedRound>()
        transaction(db) {
            val after = subscriptions()
            assertEquals(listOf(12.5, 30.0), fixture.ownSubscriptions.map { after.getValue(it).price })
            assertEquals(List(2) { ShareStatus.Subscribed.value }, fixture.ownSubscriptions.map { after.getValue(it).status })
            assertEquals(2L, ShareSubscriptionStatusHistoryEntry.count())
        }
    }

    @Api @Test
    fun acceptanceWritesBenchmarkAndSolidarityForNonBidderBeforeExport() = withAuction { client, db, fixture ->
        transaction(db) {
            setAuctionDetails(AuctionEntity[UUID.fromString(fixture.auction)],
                AuctionDetails.SolawiTuebingen(10.0, 100.0, 1000.0, 25.0))
        }
        val bidders = client.importShares(fixture).success<Auction>().bidderInfo.associateBy { it.shareSubscriptionId?.value }
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid(MANAGER, fixture.link, 80.0)))
        val before = transaction(db) { subscriptions() }

        client.accept(fixture).success<AcceptedRound>()
        val after = transaction(db) {
            val snapshots = subscriptions()
            assertEquals(80.0, snapshots.getValue(fixture.ownSubscriptions[0]).price)
            assertEquals(125.0, snapshots.getValue(fixture.ownSubscriptions[1]).price)
            assertEquals(List(2) { ShareStatus.Subscribed.value }, fixture.ownSubscriptions.map { snapshots.getValue(it).status })
            assertEquals(before.getValue(fixture.foreignSubscription), snapshots.getValue(fixture.foreignSubscription))
            assertEquals(2L, ShareSubscriptionStatusHistoryEntry.count())
            snapshots
        }

        val results = client.export(fixture).success<BidRoundResults>()
        val nonBidder = bidders.getValue(fixture.ownSubscriptions[1].toString())
        val defaultResult = results.results.single { it.bidderId == nonBidder.id }
        assertEquals(125.0, defaultResult.amount)
        assertEquals(false, defaultResult.hasPlacedBid)
        assertEquals(fixture.ownSubscriptions[1].toString(), defaultResult.shareSubscriptionId)
        transaction(db) {
            assertEquals(after, subscriptions())
            assertEquals(2L, ShareSubscriptionStatusHistoryEntry.count())
        }
    }

    @Api @Test
    fun csvAuctionExportsAcceptedResultsWithAuctionRightsAlone() = withAuction { client, db, fixture ->
        val auction = transaction(db) {
            val context = createRootContext("Standalone CSV")
            grantRights(context, findUserId(EXPORT_ONLY), "IMPORT_BIDDERS", "UPDATE_AUCTION", "EXPORT_RESULTS")
            assertEquals(1L, RightEntity.find { RightsTable.name eq "EXPORT_RESULTS" }.count())
            assertEquals(0L, RightEntity.find { RightsTable.name eq "Export Results" }.count())
            assertEquals(true, isGranted(findUserId(EXPORT_ONLY), context.id.value, "EXPORT_RESULTS"))
            val auction = createAuction("Standalone CSV", DATE, contextId = context.id.value)
            val round = addRound(CreateRound(auction.id.value.toString()))
            round.state = RoundState.Started.toString()
            fixture.copy(
                auction = auction.id.value.toString(), round = round.id.value.toString(), link = round.link,
                context = context.id.value.toString(), token = fixture.exportOnlyToken
            )
        }
        val before = transaction(db) { subscriptions() }
        val import = ImportBidders(auction.auction, listOf(NewBidder("csv@example.test", 9, 3)))
        client.call(HttpMethod.Post, "auction/bidder/import", auction, import).success<Auction>()
        assertIs<Result.Success<BidRound>>(client.sendBid(Bid("csv@example.test", auction.link, 18.0)))
        client.accept(auction).success<AcceptedRound>()
        val result = client.export(auction).success<BidRoundResults>()
        assertEquals(BidResult("csv@example.test", 3, 18.0, true, 1), result.results.single())
        transaction(db) {
            assertEquals(before, subscriptions())
            assertEquals(0L, ShareSubscriptionStatusHistoryEntry.count())
            assertNull(AuctionEntity[UUID.fromString(auction.auction)].shareResultsExported)
        }
    }

}

open class ShareAuctionFixture {
    protected fun withAuction(test: suspend (HttpClient, Database, Fixture) -> Unit) = runBlocking {
        val url = "jdbc:h2:mem:share_auction_${UUID.randomUUID()};DB_CLOSE_DELAY=-1"
        testApplication {
            environment {
                config = HoconApplicationConfig(ConfigFactory.parseString("database.url = \"$url\"")
                    .withFallback(ConfigFactory.parseFile(File("src/test/resources/bid.api.test.conf"))).resolve())
            }
            val token = client.getTestToken(MANAGER)
            val observerToken = client.getTestToken(OBSERVER)
            val exportOnlyToken = client.getTestToken(EXPORT_ONLY)
            val db = Database.connect(url, driver = "org.h2.Driver", user = "root", password = "")
            val fixture = transaction(db) { seed(token, observerToken, exportOnlyToken) }
            test(client, db, fixture)
        }
    }

    private fun Transaction.seed(token: String, observerToken: String, exportOnlyToken: String): Fixture {
        SchemaUtils.create(ShareSubscriptionStatusHistory)
        SchemaUtils.createMissingTablesAndColumns(
            SepaMandateCollectionsTable, SepaMandateDataMappingsTable, SepaCollectionMappings,
            SepaPaymentStatusHistory, SepaPaymentLinksTable, BankAccountAccessorsTable, SepaPaymentTemplatesTable,
            CoSubscribersTable
        )
        val manager = findUserId(MANAGER)
        val observer = findUserId(OBSERVER)
        val exportOnly = findUserId(EXPORT_ONLY)
        val organization = organization("Own provider")
        val foreign = organization("Foreign provider")
        val context = createRootContext("Integrated auction")
        val sharesContext = createRootContext("Integrated shares")
        val auctionApp = ApplicationEntity.find { ApplicationsTable.name eq "AUCTIONS" }.single()
        val sharesApp = createApplication(
            SHARE_MANAGEMENT_APPLICATION_NAME, "Fixture", UUID_ZERO, defaultContextId = sharesContext.id.value
        )
        val lifecycle = createLifecycleStage("SHARE_AUCTION_FIXTURE", "Fixture", manager)
        for ((app, appContext) in listOf(auctionApp to context, sharesApp to sharesContext)) {
            OrganizationApplicationContextEntity.new {
                organizationId = organization.id.value
                this.context = appContext
                application = app
                lifecycleStage = lifecycle
                createdBy = manager
            }
        }
        grantRights(context, manager, "IMPORT_BIDDERS", "UPDATE_AUCTION", "EXPORT_RESULTS")
        grantRights(organization.context, manager, "READ_ORGANIZATION")
        grantRights(sharesContext, manager, "MANAGE_SHARES")
        grantRights(sharesContext, observer, "MANAGE_SHARES")
        grantRights(context, observer, "READ_AUCTION")
        grantRights(context, exportOnly, "EXPORT_RESULTS")
        for (status in listOf(
            ShareStatus.ClearedForAuction, ShareStatus.Subscribed, ShareStatus.PendingActivation, ShareStatus.RollingOver
        )) {
            ShareStatusEntity.new { name = status.value; description = name }
        }

        val auction = createAuction("Integrated", DATE, contextId = context.id.value)
        setAuctionDetails(auction, AuctionDetails.SolawiTuebingen(20.0, 3.0, 2.0, 1000.0))
        val round = addRound(CreateRound(auction.id.value.toString()))
        round.state = RoundState.Started.toString()
        val own = seedSubscriptions(organization.id.value, listOf(manager, observer))
        val outside = seedSubscriptions(foreign.id.value, listOf(manager)).single()
        return Fixture(
            auction.id.value.toString(), round.id.value.toString(), round.link, context.id.value.toString(),
            organization.id.value.toString(), own, outside, token, observerToken, exportOnlyToken
        )
    }

    private fun Transaction.organization(name: String): OrganizationEntity {
        val orgContext = createRootContext(name)
        return OrganizationEntity.new { this.name = name; context = orgContext; createdBy = UUID_ZERO }
    }

    protected fun Transaction.grantRights(context: ContextEntity, actor: UUID, vararg names: String) {
        val role = createRole("share-auction-${UUID.randomUUID()}", "Fixture", UUID_ZERO)
        (role of context).grant(*names.map { createRightIfNotExists(it, "Fixture", UUID_ZERO) }.toTypedArray())
        createUserRoleContext(actor, role.name, context.id.value)
    }

    private fun Transaction.seedSubscriptions(providerId: UUID, users: List<UUID>): List<UUID> {
        val start = DateTime.parse("2026-01-01")
        val year = createFiscalYear(providerId, start, start.plusYears(1).minusDays(1), UUID_ZERO)
        val type = createShareType(providerId, "Fixture Shares", "fixture", "Fixture", UUID_ZERO)
        val offer = createShareOffer(type.id.value, year.id.value, null, PricingType.FLEXIBLE, false, UUID_ZERO)
        val cleared = status(ShareStatus.ClearedForAuction)
        return users.mapIndexed { index, userId ->
            val profile = UserProfileEntity.new {
                user = UserEntity[userId]
                firstName = "Alex"
                lastName = "Example"
                createdBy = UUID_ZERO
            }
            ShareSubscriptionEntity.new {
                shareOffer = offer
                fiscalYear = year
                userProfile = profile
                numberOfShares = index + 1
                status = cleared
                createdBy = UUID_ZERO
            }.id.value
        }
    }

    protected fun Transaction.createAuctionBankingFixture(): AuctionBankingFixture {
        val managerId = findUserId(MANAGER)
        val profile = createUserProfile(
            CreateUserProfile(
                UserId(managerId.toString()), Firstname("Auction"), Lastname("Manager"), null,
                phoneNumber = null, phoneNumber1 = PhoneNumber("123456"), CreateAddress.empty
            ),
            creatorId = UUID_ZERO
        )
        val legalEntity = createLegalEntity(
            managerId, "Auction Banking Fixture", "LF", LegalEntityType.HUMAN,
            profile.addresses.first().id.value, UUID_ZERO
        )
        val bankAccount = createBankAccount(
            managerId, IBAN("DE89370400440532013000"), BIC("COBADEFFXXX"),
            "Auction Fixture", true, AccountType.CREDITOR, emptyList(), "Auction fixture account", UUID_ZERO
        )
        val creditorIdentifier = CreditorIdentifier.new {
            createdBy = UUID_ZERO
            this.creditorId = "DE98ZZZ12345678901"
            this.legalEntity = legalEntity
            isActive = true
            validUntil = DateTime.now().plusYears(1)
            validFrom = DateTime.now().minusYears(1)
        }
        val collection = createSepaCollection(
            UUID_ZERO,
            CreditorIdentifierId(creditorIdentifier.id.value.toString()),
            BankAccountId(bankAccount.id.value.toString()),
            MandateReferencePrefix("AUCTION"),
            SepaCollectionKey("auction-${UUID.randomUUID().toString().take(8)}"),
            RemittanceInformation("Auction test"),
            SepaSequenceType.FRST,
            null
        )
        val mandate = createSepaMandateWithRetry(
            UUID_ZERO,
            creditorIdentifier.id.value,
            bankAccount.id.value,
            "Auction Fixture",
            DateTime.now(),
            DateTime.now(),
            null,
            collectionId = collection.id.value,
            mandateReferencePrefix = "AUCTION-${UUID.randomUUID().toString().take(8)}",
            reUseActiveMandate = false
        )
        return AuctionBankingFixture(mandate.id.value, collection.id.value, UUID.randomUUID())
    }

    protected fun Transaction.bankingSnapshot(
        banking: AuctionBankingFixture,
        subscriptionIds: List<UUID>
    ): BankingSnapshot = BankingSnapshot(
        mappingAmounts = (subscriptionIds + banking.unrelatedReferenceId).distinct()
            .associateWith { referenceId -> mappingAmounts(referenceId) },
        templateAmount = paymentTemplateAmount(banking),
        paymentAmounts = paymentAmounts(banking)
    )

    protected fun Transaction.mappingAmounts(referenceId: UUID): List<Double> = SepaMandateDataMapping.find {
        SepaMandateDataMappings.referenceId eq referenceId
    }.map { it.amount }.sorted()

    protected fun Transaction.paymentTemplateAmount(banking: AuctionBankingFixture): Double? =
        SepaPaymentTemplateEntity.find {
            (SepaPaymentTemplatesTable.mandateId eq banking.mandateId) and
                (SepaPaymentTemplatesTable.collectionId eq banking.collectionId)
        }.singleOrNull()?.amount

    protected fun Transaction.paymentAmounts(banking: AuctionBankingFixture): List<Double> =
        SepaPaymentEntity.find { SepaPaymentsTable.mandateId eq banking.mandateId }
            .map { it.amount }.sorted()

    protected fun status(status: ShareStatus) = ShareStatusEntity.find { ShareStatusTable.name eq status.value }.single()

    protected fun subscriptions() = ShareSubscriptionEntity.all().associate {
        it.id.value to Snapshot(it.pricePerShare, it.status.name, it.statusUpdatedAt, it.modifiedAt, it.modifiedBy)
    }

    protected suspend fun HttpClient.importShares(fixture: Fixture) = call(
        HttpMethod.Post, "auction/bidder/import-bidders-from-organization", fixture,
        ImportBiddersFromOrganization(ProviderId(fixture.organization), AuctionId(fixture.auction))
    )

    protected suspend fun HttpClient.accept(fixture: Fixture, token: String = fixture.token) = call(
        HttpMethod.Patch, "auction/accept-round", fixture, AcceptRound(fixture.auction, fixture.round), token
    )

    protected suspend fun HttpClient.export(fixture: Fixture, token: String = fixture.token) = call(
        HttpMethod.Patch, "round/export-results", fixture, ExportBidRound(fixture.round, fixture.auction), token
    )

    protected suspend inline fun <reified T> HttpClient.call(
        method: HttpMethod, path: String, fixture: Fixture, input: T, token: String = fixture.token
    ) = request(path) {
        this.method = method
        bearerAuth(token)
        header(Header.CONTEXT, fixture.context)
        contentType(ContentType.Application.Json)
        setBody(Json.encodeToString(input))
    }

    protected suspend inline fun <reified T : Any> HttpResponse.success(): T {
        val body = bodyAsText()
        assertEquals(HttpStatusCode.OK, status, body)
        return assertIs<Result.Success<T>>(Json.decodeFromString(ResultSerializer<T>(), body)).data
    }

    protected data class AuctionScenarioContext(val client: HttpClient, val database: Database)

    protected data class ImportedAuctionShares(
        val fixture: Fixture,
        val biddersBySubscription: Map<String?, BidderInfo>
    )

    protected data class BidsPlaced(
        val imported: ImportedAuctionShares,
        val before: Map<UUID, Snapshot>,
        val bids: List<Bid>
    )

    protected data class BidResultsPreviewed(val bids: BidsPlaced, val results: BidRoundResults)

    protected data class AcceptedAuctionRound(
        val preview: BidResultsPreviewed, val acceptance: AcceptedRound, val afterAcceptance: Map<UUID, Snapshot>
    )

    protected data class ExportedAuctionResults(val accepted: AcceptedAuctionRound, val results: BidRoundResults)

    protected data class Snapshot(
        val price: Double?, val status: String, val statusUpdated: DateTime, val modifiedAt: DateTime?, val modifiedBy: UUID?
    )

    protected data class AuctionBankingFixture(
        val mandateId: UUID,
        val collectionId: UUID,
        val unrelatedReferenceId: UUID
    )

    protected data class BankingSnapshot(
        val mappingAmounts: Map<UUID, List<Double>>,
        val templateAmount: Double?,
        val paymentAmounts: List<Double>
    )

    protected data class Fixture(
        val auction: String, val round: String, val link: String, val context: String, val organization: String,
        val ownSubscriptions: List<UUID>, val foreignSubscription: UUID,
        val token: String, val observerToken: String, val exportOnlyToken: String
    )

    protected companion object {
        const val MANAGER = "auction.manager@solyton.org"
        const val OBSERVER = "owner@solyton.org"
        const val EXPORT_ONLY = "user@solyton.org"
        val DATE = LocalDateTime(2026, 11, 27, 9, 0)
    }
}
