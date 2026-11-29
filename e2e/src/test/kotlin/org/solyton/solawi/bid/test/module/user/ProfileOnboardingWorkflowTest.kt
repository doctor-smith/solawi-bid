package org.solyton.solawi.bid.test.module.user

import com.microsoft.playwright.Browser
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Playwright
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.*
import org.solyton.solawi.bid.module.values.Password
import org.solyton.solawi.bid.module.values.Username
import org.solyton.solawi.bid.pageobjects.module.user.ProfileOnboardingPage

class ProfileOnboardingWorkflowTest {
    companion object {
        private const val STORAGE_PATH = "ProfileOnboardingWorkflowTest"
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
    fun `platform owner may access dashboard without completing profile`() {
        val username = requireNotNull(System.getenv("TEST_USER"))
        val password = requireNotNull(System.getenv("TEST_USER_PASSWORD"))
        val admin = AdminTestUser(Username(username), Password(password), STORAGE_PATH)

        withUser(admin on browser) {
            withFailureDiagnostics("ProfileOnboardingWorkflowTest") {
                val onboarding = ProfileOnboardingPage(page)
                val profileResponse = onboarding.openDashboardAndReadProfile()
                assertTrue(profileResponse.all.isEmpty(), "The platform owner must not have a personal profile")
                assertFalse(profileResponse.personalProfileRequired, "The platform owner must be exempt from profile onboarding")
                onboarding.assertNotRequired()
            }
        }
    }
}
