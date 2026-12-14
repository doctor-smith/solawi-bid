package org.solyton.solawi.bid.test.module.banking

import com.microsoft.playwright.Browser
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Playwright
import kotlinx.coroutines.runBlocking
import org.evoleq.math.state.State
import org.evoleq.math.state.runOn
import org.evoleq.math.state.times
import org.junit.jupiter.api.AfterAll
import java.nio.file.Paths
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.*
import org.solyton.solawi.bid.module.values.Password
import org.solyton.solawi.bid.module.values.Username
import org.solyton.solawi.bid.state.*
import org.solyton.solawi.bid.workflow.admin.CreateTestUserInput
import org.solyton.solawi.bid.workflow.admin.CreateTestUserWorkflow
import org.solyton.solawi.bid.workflow.banking.*

class SepaTenantWorkflowTest {

    companion object {
        const val STORAGE_PATH = "SepaTenantWorkflowTest"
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

    @Security
    @Workflow
    @Test
    fun managerOfTwoOrganizationsSeesOnlyTheSelectedCreditorsPayments() {
        val admin = AdminTestUser(
            Username(requireNotNull(System.getenv("TEST_USER"))),
            Password(requireNotNull(System.getenv("TEST_USER_PASSWORD"))),
            STORAGE_PATH
        )
        val report = E2eReport("SEPA payment isolation across two organizations")
        val suffix = System.currentTimeMillis().toString()
        val account = CreateTestUserInput(
            Username("e2e-sepa@solyton.org"), suffix = suffix, reportDirectory = "$STORAGE_PATH/admin-actions"
        )
        try {
            E2eEnvironment(browser).use { environment ->
                val initial = E2eState(environment.open(admin), environment, report)
                val provision = workflow(::CreateTestUserWorkflow) reportedAs "Create the test manager"
                val setup = (workflow(::SetupTenantPayments) reportedAs "Create two mandates and payment pairs")
                    .retaining({ _: StdTestUser -> suffix }, { _, pair -> pair })
                runBlocking {
                    State<E2eState, CreateTestUserInput>(account) *
                        provision *
                        SwitchUser<StdTestUser> { it } *
                        setup *
                        verifyAll<PaymentPair>(
                            expect("Only A is visible and B cannot be linked") { pair ->
                                userContext.page.checkPaymentScope(pair.a, pair.b)
                            },
                            expect("Only B is visible and A cannot be linked") { pair ->
                                userContext.page.checkPaymentScope(pair.b, pair.a)
                            }
                        ) runOn initial
                }
            }
        } finally {
            report.writeTo(Paths.get("build/reports/tests/scenarios", "sepa-tenant.md"))
        }
    }
}
