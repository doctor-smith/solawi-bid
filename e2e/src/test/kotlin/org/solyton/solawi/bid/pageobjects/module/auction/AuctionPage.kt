package org.solyton.solawi.bid.pageobjects.module.auction

import com.microsoft.playwright.Locator
import com.microsoft.playwright.Page
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import com.microsoft.playwright.options.AriaRole
import java.nio.file.Files
import java.nio.file.Path
import java.util.regex.Pattern
import org.solyton.solawi.bid.pageobjects.module.auction.modal.ImportBiddersModal
import org.solyton.solawi.bid.TestComponent
import org.solyton.solawi.bid.TestPage
import org.solyton.solawi.bid.application.api.solawiApi
import org.solyton.solawi.bid.getByDataId
import org.solyton.solawi.bid.module.bid.data.api.ExportBidRound
import org.solyton.solawi.bid.waitForApi

class AuctionPage(private val page: Page): TestPage(page, "/app/auctions/:auctionId") {
    companion object {
        const val BASE_ID = "auction-page"
    }

    class Menu(override val locator: Locator) : TestComponent(locator)

    fun title(): Locator = page.locator("h1")

    fun importBiddersButton(): Locator = page.getByDataId("$BASE_ID.button.import-bidders")

    fun createRoundButton(): Locator = page.getByDataId("$BASE_ID.button.create-round")

    fun importBiddersModal(): ImportBiddersModal = ImportBiddersModal(
        page.getByText("Teilnehmer importieren", Page.GetByTextOptions().setExact(true))
            .locator("xpath=ancestor::div[.//*[@data-id='null.modal.submit-button']][1]"),
        importBiddersButton()
    )

    fun createRound(): AuctionRound {
        assertThat(createRoundButton()).isEnabled()
        createRoundButton().click()
        return AuctionRound(page)
    }

    fun completedRounds(): CompletedAuctionRounds = CompletedAuctionRounds(page)
}

class AuctionRound(private val page: Page) : TestComponent(
    page.getByRole(AriaRole.HEADING, Page.GetByRoleOptions().setName("Runde 1").setExact(true))
) {
    private fun stateButton(label: String): Locator =
        page.getByRole(AriaRole.BUTTON, Page.GetByRoleOptions().setName(Pattern.compile(label)))

    fun start() {
        assertThat(locator).isVisible()
        stateButton("^(Opened|Eröffnet)$").click()
        assertThat(stateButton("^(Started|Gestartet)$")).isEnabled()
    }

    fun openBidForm(): SendAuctionBidPage {
        val bidPage = page.waitForPopup {
            page.locator("button:has(.fa-chalkboard-user)").click()
        }
        return SendAuctionBidPage(bidPage)
    }

    fun finishAndAccept() {
        stateButton("^(Started|Gestartet)$").click()
        stateButton("^(Stopped|Beendet)$").click()
        stateButton("^(Evaluated|Ausgewertet)$").click()
        val accept = stateButton("^(Accept|Annehmen)$")
        accept.click()
        assertThat(accept).isHidden()
    }
}

class CompletedAuctionRounds(private val page: Page) : TestComponent(
    page.getByRole(AriaRole.HEADING, Page.GetByRoleOptions().setName("Abgeschlossene Runden").setExact(true))
) {
    fun downloadCsv(evidenceFile: Path?): String {
        assertThat(locator).isVisible()
        val export = locator.locator("xpath=ancestor::*[.//button[.//*[contains(@class, 'fa-download')]]][1]")
            .locator("button:has(.fa-download)")
        assertThat(export).isEnabled()
        val download = page.waitForDownload {
            val response = page.waitForApi(solawiApi, ExportBidRound::class) { export.click() }
            println("Completed-round CSV export: HTTP ${response.status()}")
        }
        evidenceFile?.let {
            download.saveAs(it)
            println("Downloaded CSV evidence: $it")
        }
        return Files.readString(download.path())
    }
}
