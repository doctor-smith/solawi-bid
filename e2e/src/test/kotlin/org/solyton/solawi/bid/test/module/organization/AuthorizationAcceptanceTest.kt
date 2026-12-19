package org.solyton.solawi.bid.test.module.organization

import com.microsoft.playwright.Browser
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Playwright
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.*
import org.solyton.solawi.bid.module.authentication.service.generateSecurePassword
import org.solyton.solawi.bid.module.values.Password
import org.solyton.solawi.bid.module.values.Username
import org.solyton.solawi.bid.pageobjects.module.user.OrganizationManagementPage
import org.solyton.solawi.bid.pageobjects.module.user.UserManagementPage
import org.solyton.solawi.bid.pageobjects.shared.NavBar
import org.solyton.solawi.bid.workflow.organization.AddMemberToOrganizationInput
import org.solyton.solawi.bid.workflow.organization.AddMemberToOrganizationWorkflow
import org.solyton.solawi.bid.workflow.organization.CreateOrganizationInput
import org.solyton.solawi.bid.workflow.organization.CreateOrganizationWorkflow
import org.solyton.solawi.bid.workflow.user.CreateProfileInput
import org.solyton.solawi.bid.workflow.user.CreateProfileWorkflow
import org.solyton.solawi.bid.workflow.user.UserLoginInput
import org.solyton.solawi.bid.workflow.user.UserLoginWorkflow

class AuthorizationAcceptanceTest {

    companion object {
        const val STORAGE_PATH = "AuthorizationAcceptanceTest"
        private lateinit var playwright: Playwright
        private lateinit var browser: Browser

        @JvmStatic
        @BeforeAll
        fun beforeAll() {
            require(System.getenv("ACCEPTANCE_CLONE") == "isolated")
            require(TestConfig.BASE_URL == "http://localhost:8080")
            require(TestConfig.BACKEND_URL == "http://localhost:8081")
            val headless = TestConfig.HEADLESS
            val slowMo = TestConfig.SLOW_MO
            playwright = Playwright.create()
            browser = playwright.chromium().launch(
                BrowserType.LaunchOptions()
                    .setHeadless(headless)
                    .setSlowMo(slowMo)
            )
        }

        @JvmStatic
        @AfterAll
        fun afterAll() {
            browser.close()
            playwright.close()
            TestUtils().deleteStorageStateFile(STORAGE_PATH)
        }
    }

    @ReleaseAcceptance("RA-001", ReleasePriority.P0, ["USER", "PERMISSION"])
    @Test
    fun isolatedOrganizations() {
        val token = System.currentTimeMillis()
        val first = "e2e-orga-member-${token}a@solyton.org"
        val second = "e2e-orga-member-${token}b@solyton.org"
        // Provision both tenants before checking the first provider again.
        val verifyFirst = provision("${token}a", second)
        val verifySecond = provision("${token}b", first)
        verifyFirst()
        verifySecond()
    }

    @ReleaseAcceptance("RA-002", ReleasePriority.P1, ["USER"])
    @Test
    fun newMemberPersists() {
        provision("${System.currentTimeMillis()}c", null).invoke()
    }

    private fun provision(suffix: String, foreign: String?): () -> Unit {
        val reportDirectory = "AuthorizationAcceptanceTest"


        val adminUsername = requireNotNull(System.getenv("TEST_USER")) { "TEST_USER must be set" }
        val adminPassword = requireNotNull(System.getenv("TEST_USER_PASSWORD")) { "TEST_USER_PASSWORD must be set" }
        // Each provision logs out the owner, invalidating the previous session.
        TestUtils().getCookie(browser, STORAGE_PATH)
        val adminUser = AdminTestUser(Username(adminUsername), Password(adminPassword), STORAGE_PATH)

        // 1. Admin creates Provider / Test-User
        val providerUser = withUser(adminUser on browser) {
            withFailureDiagnostics("$reportDirectory/admin-actions") {
                val userManagementPage = UserManagementPage(page)
                userManagementPage.load()
                dismissStrayErrorDialogIfPresent(true)

                val provider = userManagementPage.createUserViaAdminUi(
                    Username("e2e-orga-provider-$suffix@solyton.org"),
                    Password(generateSecurePassword()),
                    useTimestamp = false
                )

                NavBar(page).logout()
                page.waitForURL("**/login")
                dismissStrayErrorDialogIfPresent(true)

                provider
            }
        }

        val organizationName = "e2e-add-member-org-$suffix"
        val memberUsername = "e2e-orga-member-$suffix@solyton.org"
        // 2. Perform actions as Provider: Create organization and add member
        withUser(providerUser on browser) {
            withFailureDiagnostics("$reportDirectory/user-actions") {
                dismissStrayErrorDialogIfPresent(true)
                run(UserLoginWorkflow(this)) withInput UserLoginInput()


                run(CreateProfileWorkflow(this)) withInput CreateProfileInput(organizationName = organizationName)
                run(CreateOrganizationWorkflow(this)) withInput CreateOrganizationInput(
                    organizationName = organizationName
                )


                val memberFirstname = "John"
                val memberLastname = "Doe"

                run(AddMemberToOrganizationWorkflow(this)) withInput AddMemberToOrganizationInput(
                    organizationName = organizationName,
                    username = memberUsername,
                    firstname = memberFirstname,
                    lastname = memberLastname
                )

                // Verification: new member appears in member list
                val membersCard = OrganizationManagementPage(page).MembersCard()
                assertThat(membersCard.memberRow(memberUsername)).isVisible()
            }
        }
        return {
            withUser(providerUser on browser) {
                val organizations = OrganizationManagementPage(page)
                run(UserLoginWorkflow(this)) withInput UserLoginInput()
                page.navigate("${TestConfig.BASE_URL}/app/management/organizations")
                page.waitForLoadingToFinish()
                page.getByDataId("organization-management-page.organization-list.organization.$organizationName.details-button").click()
                val members = organizations.MembersCard()
                page.waitForLoadingToFinish()
                page.dismissStrayErrorDialogIfPresent()
                val chevron = page.getByDataId("organization.page.members.chevron")
                assertThat(chevron).isVisible()
                chevron.click()
                assertThat(members.memberRow(memberUsername)).isVisible()
                if (foreign != null) assertThat(members.memberRow(foreign)).hasCount(0)
            }
        }
    }
}
