package org.solyton.solawi.bid.test.module.auction

import com.microsoft.playwright.Browser
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Playwright
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import kotlinx.datetime.atTime
import org.evoleq.csv.parseCsv
import org.evoleq.kotlinx.date.plusDays
import org.evoleq.kotlinx.date.today
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.*
import org.solyton.solawi.bid.module.authentication.service.generateSecurePassword
import org.solyton.solawi.bid.module.bid.data.api.ApiAuction
import org.solyton.solawi.bid.module.bid.data.api.AuctionDetails
import org.solyton.solawi.bid.module.shares.data.api.ShareStatus
import org.solyton.solawi.bid.module.shares.data.api.ShareSubscription
import org.solyton.solawi.bid.module.shares.data.api.ShareSubscriptionStatusHistoryEntry
import org.solyton.solawi.bid.module.values.Password
import org.solyton.solawi.bid.module.values.Username
import org.solyton.solawi.bid.pageobjects.application.dashboard.DashboardPage
import org.solyton.solawi.bid.pageobjects.module.auction.AuctionPage
import org.solyton.solawi.bid.pageobjects.module.auction.AuctionsPage
import org.solyton.solawi.bid.pageobjects.module.shares.ShareSubscriptionReads
import org.solyton.solawi.bid.pageobjects.module.shares.SharesPage
import org.solyton.solawi.bid.pageobjects.shared.NavBar
import org.solyton.solawi.bid.workflow.admin.CreateTestUserInput
import org.solyton.solawi.bid.workflow.admin.CreateTestUserWorkflow
import org.solyton.solawi.bid.workflow.auction.CreateAuctionInput
import org.solyton.solawi.bid.workflow.auction.CreateAuctionWorkflow
import org.solyton.solawi.bid.workflow.auction.UpdateAuctionFromAuctionsPageWorkflow
import org.solyton.solawi.bid.workflow.auction.UpdateAuctionInput
import org.solyton.solawi.bid.workflow.banking.FiscalYearPeriod
import org.solyton.solawi.bid.workflow.organization.AddMemberToOrganizationInput
import org.solyton.solawi.bid.workflow.organization.AddMemberToOrganizationWorkflow
import org.solyton.solawi.bid.workflow.organization.ApplicationBookingConfig
import org.solyton.solawi.bid.workflow.shares.BulkChangeSubscriptionStatusInput
import org.solyton.solawi.bid.workflow.shares.BulkChangeSubscriptionStatusWorkflow
import org.solyton.solawi.bid.workflow.shares.SetupShareEnvironmentInput
import org.solyton.solawi.bid.workflow.shares.SetupShareEnvironmentWorkflow
import org.solyton.solawi.bid.workflow.shares.ShareOfferConfig
import java.util.UUID

class IntegratedAuctionWritebackWorkflowTest {
    companion object {
        private const val STORAGE_PATH = "IntegratedAuctionWritebackWorkflowTest"
        private lateinit var playwright: Playwright
        private lateinit var browser: Browser

        @JvmStatic
        @BeforeAll
        fun beforeAll() {
            playwright = Playwright.create()
            browser = playwright.chromium().launch(
                BrowserType.LaunchOptions().setHeadless(TestConfig.HEADLESS).setSlowMo(TestConfig.SLOW_MO)
            )
            TestUtils().getCookie(browser, STORAGE_PATH)
        }

        @JvmStatic
        @AfterAll
        fun afterAll() {
            browser.close()
            playwright.close()
            TestUtils().deleteStorageStateFile(STORAGE_PATH)
        }
    }

    @Workflow
    @Test
    fun `accepted integrated auction writes distinct results back exactly once`() {
        val suffix = UUID.randomUUID().toString().take(8)
        val admin = AdminTestUser(
            Username(requireNotNull(System.getenv("TEST_USER"))),
            Password(requireNotNull(System.getenv("TEST_USER_PASSWORD"))),
            STORAGE_PATH
        )
        val provider = withUser(admin on browser) {
            run(CreateTestUserWorkflow(this)) withInput CreateTestUserInput(
                Username("e2e-integrated-provider-$suffix@solyton.org"),
                Password(generateSecurePassword()),
                false,
                suffix,
                "$STORAGE_PATH/admin-actions"
            )
        }

        withUser<Unit>(provider on browser) {
            withFailureDiagnostics("$STORAGE_PATH/$suffix") {
                val organizationName = "e2e-integrated-auction-$suffix"
                val shares = prepareSubscriptions(organizationName, suffix)
                val auction = createIntegratedAuction(organizationName)
                val bids = mapOf(user.username.value to 100.0, shares.secondUsername to 150.0)
                val auctionPage = AuctionPage(page)
                val firstImport = auctionPage.importBiddersModal().importOrganization().bidderInfo
                val importedAgain = auctionPage.importBiddersModal().importOrganization().bidderInfo
                assertEquals(2, firstImport.size)
                assertEquals(firstImport.toSet(), importedAgain.toSet())
                val bidderBySubscription = firstImport.associate { requireNotNull(it.shareSubscriptionId).value to it.id }
                assertEquals(shares.subscriptionByUsername.values.toSet(), bidderBySubscription.keys)
                assertEquals(2, bidderBySubscription.values.toSet().size)

                val round = auctionPage.createRound()
                round.start()
                bids.forEach { (email, amount) ->
                    round.openBidForm().use { form -> assertEquals(amount, form.bid(email, amount.toInt()).amount) }
                }
                round.finishAndAccept()

                // Accepting the round and the automatic preview are read-only for Shares.
                assertEquals(shares.before, shares.reads.subscriptions(shares.providerId))
                assertEquals(shares.historyBefore, shares.reads.history(bidderBySubscription.keys))

                val completed = auctionPage.completedRounds()
                fun export(fileName: String) = parseCsv(completed.downloadCsv(privateDiagnosticsDirectory?.resolve(fileName)))
                val results = export("integrated-results.csv")
                assertEquals(2, results.size)
                assertEquals(bids, results.associate { it.getValue("Email") to it.getValue("Gebot").toDouble() })
                assertEquals(
                    shares.subscriptionByUsername.mapValues { bidderBySubscription.getValue(it.value) },
                    results.associate { it.getValue("Email") to it.getValue("Bieter-ID") }
                )

                val persisted = shares.reads.subscriptions(shares.providerId)
                val history = shares.reads.history(bidderBySubscription.keys)
                for ((email, amount) in bids) {
                    val id = shares.subscriptionByUsername.getValue(email)
                    assertEquals(amount, persisted.getValue(id).pricePerShare)
                    assertEquals(ShareStatus.Subscribed, persisted.getValue(id).status)
                    val entries = history.getValue(id)
                    assertEquals(shares.historyBefore.getValue(id).size + 1, entries.size)
                    val transition = entries.single { it.toStatus == ShareStatus.Subscribed }
                    assertEquals(ShareStatus.ClearedForAuction, transition.fromStatus)
                    check(transition.comment?.contains(auction.id) == true) { "Missing auction reference for subscription $id" }
                }

                assertEquals(results.toSet(), export("integrated-results-repeat.csv").toSet())
                assertEquals(persisted, shares.reads.subscriptions(shares.providerId))
                assertEquals(history, shares.reads.history(bidderBySubscription.keys))
                println("Verified auction ${auction.id}, subscription-to-bidder mapping $bidderBySubscription and persisted prices $bids")
            }
        }
    }

    private fun TestUserContext.prepareSubscriptions(organizationName: String, suffix: String): SharesFixture {
        val fiscalYear = "3028"
        val shareType = "Integrated share $suffix"
        val distribution = "Integrated distribution $suffix"
        val setup = run(SetupShareEnvironmentWorkflow(this)) withInput SetupShareEnvironmentInput(
            organizationName = organizationName,
            fiscalYears = listOf(FiscalYearPeriod("$fiscalYear-01-01", "$fiscalYear-12-31")),
            distributionPointName = distribution,
            shareTypeName = shareType,
            shareTypeKey = "integrated-$suffix",
            offers = listOf(ShareOfferConfig(fiscalYearKey = fiscalYear, price = "20")),
            additionalApplications = ApplicationBookingConfig.from("AUCTIONS")
        )
        val sharesUrl = page.url()
        val secondUsername = "e2e-integrated-member-$suffix@solyton.org"
        val firstName = setup.userProfile.firstName
        val lastName = setup.userProfile.lastName
        run(AddMemberToOrganizationWorkflow(this)) withInput AddMemberToOrganizationInput(
            organizationName = organizationName,
            username = secondUsername,
            firstname = firstName,
            lastname = lastName
        )
        page.navigate(sharesUrl)
        waitForLoadingToFinish()
        val sharesPage = SharesPage(page)
        val subscriptions = listOf(user.username.value, secondUsername).associateWith { username ->
            sharesPage.createShareSubscription(
                username, "$firstName $lastName", fiscalYear, shareType, distribution, "20", "1", true
            ).id
        }
        val reads = ShareSubscriptionReads(page).afterStatusChange {
            run(BulkChangeSubscriptionStatusWorkflow(this)) withInput BulkChangeSubscriptionStatusInput(
                newStatus = "CLEARED_FOR_AUCTION"
            )
        }
        val providerId = setup.organization.id
        val before = reads.subscriptions(providerId)
        subscriptions.values.forEach { id ->
            assertEquals(ShareStatus.ClearedForAuction, before.getValue(id).status)
            assertEquals(20.0, before.getValue(id).pricePerShare)
        }
        return SharesFixture(
            secondUsername, providerId, subscriptions, reads, before, reads.history(subscriptions.values.toSet())
        )
    }

    private fun TestUserContext.createIntegratedAuction(organizationName: String): ApiAuction {
        NavBar(page).moveToDashboard()
        DashboardPage.AuctionsCard(page).click()
        val date = today().plusDays(10).atTime(0, 0)
        val name = "Integrated auction $organizationName"
        val auction = run(CreateAuctionWorkflow(this)) withInput CreateAuctionInput(name, date, organizationName)
        run(UpdateAuctionFromAuctionsPageWorkflow(this)) withInput UpdateAuctionInput(
            auction.id, name, date, organizationName, AuctionDetails.SolawiTuebingen(0.0, 80.0, 600.0, 20.0)
        )
        with(AuctionsPage(page).list()) {
            item(auction.id).runAuctionButton().click()
        }
        assertThat(AuctionPage(page).title()).hasText(name)
        return auction
    }

    private data class SharesFixture(
        val secondUsername: String,
        val providerId: String,
        val subscriptionByUsername: Map<String, String>,
        val reads: ShareSubscriptionReads.Session,
        val before: Map<String, ShareSubscription>,
        val historyBefore: Map<String, List<ShareSubscriptionStatusHistoryEntry>>
    )
}
