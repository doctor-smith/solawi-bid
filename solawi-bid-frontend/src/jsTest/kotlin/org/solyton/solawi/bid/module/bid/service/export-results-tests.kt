package org.solyton.solawi.bid.module.bid.service

import org.solyton.solawi.bid.module.bid.data.api.ApiBidResult
import org.solyton.solawi.bid.module.bid.data.bidround.BidRoundResults
import org.solyton.solawi.bid.module.bid.data.toDomainType
import kotlin.test.Test
import kotlin.test.assertEquals

class ExportResultsTests {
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
        val first = ApiBidResult("shared@example.test", 1, 12.5, true, bidderId = "bidder-1").toDomainType()
        val second = ApiBidResult("shared@example.test", 2, 23.75, true, bidderId = "bidder-2").toDomainType()
        assertEquals(
            "Email;Anteile;Gebot;HatGeboten;Bieter-ID\nshared@example.test;1;12.5;true;bidder-1\n" +
                "shared@example.test;2;23.75;true;bidder-2",
            BidRoundResults(listOf(first, second)).toCsvContent()
        )
    }
}
