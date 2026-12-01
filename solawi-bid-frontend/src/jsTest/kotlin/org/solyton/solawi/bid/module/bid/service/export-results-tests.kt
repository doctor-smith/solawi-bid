package org.solyton.solawi.bid.module.bid.service

import org.evoleq.kotlinx.date.todayWithTime
import org.evoleq.ktorx.result.on
import org.evoleq.math.write
import org.evoleq.optics.lens.FirstBy
import org.evoleq.optics.lens.times
import org.evoleq.optics.transform.times
import org.jetbrains.compose.web.testutils.ComposeWebExperimentalTestsApi
import org.solyton.solawi.bid.application.data.transform.bid.bidApplicationIso
import org.solyton.solawi.bid.application.serialization.installSerializers
import org.solyton.solawi.bid.module.bid.action.createRound
import org.solyton.solawi.bid.module.bid.action.exportBidRoundResults
import org.solyton.solawi.bid.module.bid.data.auction.Auction
import org.solyton.solawi.bid.module.bid.data.auction.rounds
import org.solyton.solawi.bid.module.bid.data.api.ApiBidResult
import org.solyton.solawi.bid.module.bid.data.api.ApiBidRoundResults
import org.solyton.solawi.bid.module.bid.data.api.ApiRoundComments
import org.solyton.solawi.bid.module.bid.data.api.Round as ApiRound
import org.solyton.solawi.bid.module.bid.data.auctions
import org.solyton.solawi.bid.module.bid.data.bidround.BidRoundResults
import org.solyton.solawi.bid.module.bid.data.bidround.rawResults
import org.solyton.solawi.bid.module.bid.data.toDomainType
import org.solyton.solawi.bid.test.base.runComposeTest
import org.solyton.solawi.bid.test.storage.TestStorage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExportResultsTests {
    @OptIn(ComposeWebExperimentalTestsApi::class)
    @Test
    fun exportActionPreservesSubscriptionIdsAndStandaloneCsvFormat() = runComposeTest {
        installSerializers()
        val auction = Auction("auction-id", "auction", todayWithTime())
        val auctionLens = auctions * FirstBy<Auction> { it.auctionId == auction.auctionId }
        val roundLens = auctionLens * rounds * FirstBy { it.roundId == "round-id" }
        val createRoundAction = createRound(auctionLens)
        val exportAction = exportBidRoundResults("auction-id", roundLens)
        val round = ApiRound("round-id", "link", "opened", 0, ApiRoundComments(emptyList()))

        composition {
            val storage = TestStorage() * bidApplicationIso
            (storage * auctions).write(listOf(auction))
            (storage * createRoundAction.writer).write(round) on Unit

            val integratedResults = ApiBidRoundResults(
                "round-id",
                listOf(
                    ApiBidResult("shared@example.test", 1, 12.5, true, bidderId = "bidder-1", shareSubscriptionId = "subscription-1"),
                    ApiBidResult("shared@example.test", 2, 23.75, true, bidderId = "bidder-2", shareSubscriptionId = "subscription-2"),
                    ApiBidResult("nonbidder@example.test", 1, 10.0, false, bidderId = "bidder-3", shareSubscriptionId = "subscription-3")
                )
            )
            (storage * exportAction.writer).write(integratedResults) on Unit

            val integrated = (storage * roundLens * rawResults).read()
            assertTrue(integrated.startDownloadOfBidRoundResults)
            assertEquals(
                "Email;Anteile;Gebot;HatGeboten;Subscription-ID\n" +
                    "shared@example.test;1;12.5;true;subscription-1\n" +
                    "shared@example.test;2;23.75;true;subscription-2\n" +
                    "nonbidder@example.test;1;10;false;subscription-3",
                integrated.toCsvContent()
            )

            val standaloneResults = ApiBidRoundResults(
                "round-id",
                listOf(ApiBidResult("csv@example.test", 3, 18.5, true))
            )
            (storage * exportAction.writer).write(standaloneResults) on Unit

            val standalone = (storage * roundLens * rawResults).read()
            assertTrue(standalone.startDownloadOfBidRoundResults)
            assertEquals(
                "Email;Anteile;Gebot;HatGeboten\ncsv@example.test;3;18.5;true",
                standalone.toCsvContent()
            )
        }
    }

    @Test
    fun standaloneCsvKeepsItsExistingColumns() {
        val result = ApiBidResult("csv@example.test", 3, 18.5, true).toDomainType()
        assertEquals(
            "Email;Anteile;Gebot;HatGeboten\ncsv@example.test;3;18.5;true",
            BidRoundResults(listOf(result)).toCsvContent()
        )
    }

    @Test
    fun integratedCsvIdentifiesResultsWithMatchingUsernames() {
        val first = ApiBidResult("shared@example.test", 1, 12.5, true, bidderId = "bidder-1", shareSubscriptionId = "subscription-1").toDomainType()
        val second = ApiBidResult("shared@example.test", 2, 23.75, true, bidderId = "bidder-2", shareSubscriptionId = "subscription-2").toDomainType()
        assertEquals(
            "Email;Anteile;Gebot;HatGeboten;Subscription-ID\nshared@example.test;1;12.5;true;subscription-1\n" +
                "shared@example.test;2;23.75;true;subscription-2",
            BidRoundResults(listOf(first, second)).toCsvContent()
        )
    }
}
