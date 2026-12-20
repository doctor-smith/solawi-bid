package org.solyton.solawi.bid.test.module.shares

import com.microsoft.playwright.Browser
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Playwright
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.*
import org.solyton.solawi.bid.module.authentication.service.generateSecurePassword
import org.solyton.solawi.bid.module.values.Firstname
import org.solyton.solawi.bid.module.values.Lastname
import org.solyton.solawi.bid.module.values.Password
import org.solyton.solawi.bid.module.values.Username
import org.solyton.solawi.bid.pageobjects.module.shares.SharesPage
import org.solyton.solawi.bid.workflow.admin.CreateTestUserInput
import org.solyton.solawi.bid.workflow.admin.CreateTestUserWorkflow
import org.solyton.solawi.bid.workflow.banking.FiscalYearPeriod
import org.solyton.solawi.bid.workflow.shares.*

/**
 * Covers SEPA mandate creation and display for a newly created member on an
 * authorization-required offer. Provider approval and subsequent subscription
 * status transitions are outside the assertions in this scenario.
 */
class PaymentMandateAuthorizationWorkflowTest {

    companion object {
        const val STORAGE_PATH = "PaymentMandateAuthorizationWorkflowTest"

        private lateinit var playwright: Playwright
        private lateinit var browser: Browser

        @JvmStatic
        @BeforeAll
        fun beforeAll() {
            val headless = TestConfig.HEADLESS
            val slowMo = TestConfig.SLOW_MO
            playwright = Playwright.create()
            browser = playwright.chromium().launch(
                BrowserType.LaunchOptions()
                    .setHeadless(headless)
                    .setSlowMo(slowMo)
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
    fun `provider approves pending subscription with payment mandate authorization`() {
        val reportDirectory = "PaymentMandateAuthorizationWorkflowTest"
        val suffix = System.currentTimeMillis()

        val adminUsername = requireNotNull(System.getenv("TEST_USER")) { "TEST_USER must be set" }
        val adminPassword = requireNotNull(System.getenv("TEST_USER_PASSWORD")) { "TEST_USER_PASSWORD must be set" }
        val adminUser = AdminTestUser(Username(adminUsername), Password(adminPassword), STORAGE_PATH)

        // Create a test user and log out again
        val testUser = withUser(adminUser on browser) {
            run (CreateTestUserWorkflow(this)) withInput
                CreateTestUserInput(
                    Username("e2e-user@solyton.org"),
                    Password(generateSecurePassword()),
                    true,
                    "$suffix",
                    "$reportDirectory/admin-actions"
                )
        }

        // Run the test with the recently created test user
        withUser(testUser on browser) {
            withFailureDiagnostics("$reportDirectory/user-actions") {
                dismissStrayErrorDialogIfPresent(true)
                val organizationName = "e2e-shares-org-b2-$suffix"
                val shareTypeName = "e2e-share-type-b2-$suffix"
                val shareTypeKey = "key-b2-$suffix"
                val distributionPointName = "e2e-dp-b2-$suffix"
                val fiscalYearKey = "3027"
                val price = "100"
                val collectionKey = "e2e-collection-$suffix"
                val mandateReferencePrefix = "E2E$suffix"

                // Setup entire share environment
                val setup = run(SetupShareEnvironmentWorkflow(this)) withInput SetupShareEnvironmentInput(
                    organizationName = organizationName,
                    firstname = Firstname("Jane"),
                    lastname = Lastname("Roe"),
                    fiscalYears = listOf(FiscalYearPeriod("$fiscalYearKey-01-01", "$fiscalYearKey-12-31")),
                    distributionPointName = distributionPointName,
                    shareTypeName = shareTypeName,
                    shareTypeKey = shareTypeKey,
                    shareTypeDescription = "E2E fixture share type (B2)",
                    offers = listOf(
                        ShareOfferConfig(
                            fiscalYearKey = fiscalYearKey,
                            price = price,
                            ahcAuthorizationRequired = true,
                            sepaCollectionConfig = SepaCollectionConfig(
                                collectionKey = collectionKey,
                                mandateReferencePrefix = mandateReferencePrefix,
                                remittanceInformation = "E2E fixture collection"
                            )
                        )
                    )
                )

                val creditor = checkNotNull(setup.banking.creditorBankAccount)
                val debtor = checkNotNull(setup.banking.debtorBankAccount)
                check(creditor.userId.value == setup.organization.id) { "Creditor account belongs to another organization" }
                check(debtor.userId.value == setup.userProfile.userId) { "Debtor account belongs to another member" }
                val collection = setup.shares.collections.single()
                check(collection.creditorBankAccountId == creditor.id) { "Collection uses another creditor account" }

                val subscription = run(CreateShareSubscriptionWorkflow(this)) withInput CreateShareSubscriptionInput(
                    memberName = "Jane Roe",
                    fiscalYearKey = fiscalYearKey,
                    shareTypeName = shareTypeName,
                    distributionPointName = distributionPointName,
                    price = price,
                    quantity = "1",
                    ahcAuthorized = true,
                    attachSepaMandate = true
                )

                check(subscription.shareOfferId == setup.shares.offers.single().id) { "Subscription uses another offer" }
                check(subscription.userProfileId == setup.userProfile.id) { "Subscription belongs to another profile" }

                val sharesPage = SharesPage(page)
                val shareSubscriptionManagement = sharesPage.ShareSubscriptionManagement()
                shareSubscriptionManagement.open()

                val listOfSubscriptions = shareSubscriptionManagement.listOfSubscriptions()

                // We added just one mandate to the subscription
                val entry = listOfSubscriptions.mandateEntry(subscription.id, "$collectionKey / $mandateReferencePrefix")
                assertThat(entry).hasCount(1)
                assertThat(entry).isVisible()
            }
        }
    }
}