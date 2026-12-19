package org.solyton.solawi.bid.pageobjects.module.auction

import com.microsoft.playwright.Page
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import com.microsoft.playwright.options.AriaRole
import org.solyton.solawi.bid.TestPage
import org.solyton.solawi.bid.application.api.solawiApi
import org.solyton.solawi.bid.decodeBodyTo
import org.solyton.solawi.bid.module.bid.data.api.ApiBidRound
import org.solyton.solawi.bid.module.bid.data.api.Bid
import org.solyton.solawi.bid.waitForApi

class SendAuctionBidPage(private val page: Page) : TestPage(page, "/bid/send/:link"), AutoCloseable {
    fun bid(email: String, amount: Int): ApiBidRound {
        page.locator("#email").fill(email)
        page.locator("#amount").fill("$amount,00")
        val response = page.waitForApi(solawiApi, Bid::class) {
            page.getByRole(AriaRole.BUTTON, Page.GetByRoleOptions().setName("Gebot senden").setExact(true)).click()
        }
        assertThat(page.getByText("Ihr Gebot wurde erfolgreich gesendet")).isVisible()
        return response.decodeBodyTo<ApiBidRound>()
    }

    override fun close() = page.close()
}
