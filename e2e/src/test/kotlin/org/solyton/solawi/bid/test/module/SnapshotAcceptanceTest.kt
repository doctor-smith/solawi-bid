package org.solyton.solawi.bid.test.module

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.*
import java.nio.file.Files
import java.nio.file.Path

class SnapshotAcceptanceTest {
    private fun verify(domain: String) {
        check(System.getenv("ACCEPTANCE_CLONE") == "isolated")
        val dir = Path.of(requireNotNull(System.getenv("RUNNER_TEMP")), "acceptance")
        fun snapshot(stage: String) = Files.readAllLines(dir.resolve("domains-$stage"))
            .map { it.split(" ") }.single { it.first() == domain }.also { check(it.size == 4) }
        val restored = snapshot("restored")
        val migrated = snapshot("migrated")
        if (System.getenv("DATA_SOURCE") == "synthetic") {
            check(snapshot("source") == restored) { "$domain changed during export or restore" }
        }
        check(restored[1] == migrated[1]) { "$domain data changed during startup" }
        assertEquals("0", migrated[2], "$domain contains broken references")
        assumeTrue(restored[3] == "1", "$domain requires populated snapshot data")
    }

    @ReleaseAcceptance("RA-003", ReleasePriority.P0, ["USER", "ORGANIZATION"])
    @Test
    fun existingMembersRetainOrganizationAndProfile() = verify("members")

    @ReleaseAcceptance("RA-004", ReleasePriority.P0, ["PERMISSION"])
    @Test
    fun roleAssignmentsAndRightsRetainContext() = verify("permissions")

    @ReleaseAcceptance("RA-005", ReleasePriority.P0, ["SHARES"])
    @Test
    fun sharesRetainOwnerQuantityPriceAndOffer() = verify("shares")

    @ReleaseAcceptance("RA-006", ReleasePriority.P0, ["AUCTION"])
    @Test
    fun bidsRetainRoundBidderAuctionAndAmount() = verify("auctions")

    @ReleaseAcceptance("RA-007", ReleasePriority.P0, ["SHARES", "SEPA"])
    @Test
    fun subscriptionsRetainStatusFiscalYearAndMandate() = verify("contracts")

    @ReleaseAcceptance("RA-008", ReleasePriority.P0, ["BANKING"])
    @Test
    fun mandatesRetainDebtorAccountsAndCreditorData() = verify("banking")

    @ReleaseAcceptance("RA-009", ReleasePriority.P0, ["BANKING", "SEPA"])
    @Test
    fun paymentsRetainAmountsDatesStatusesAndSuccessors() = verify("sepa")
}
