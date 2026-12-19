package org.solyton.solawi.bid.pageobjects.module.auction.modal

import com.microsoft.playwright.Locator
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import org.solyton.solawi.bid.TestModal
import org.solyton.solawi.bid.application.api.solawiApi
import org.solyton.solawi.bid.decodeBodyTo
import org.solyton.solawi.bid.getByDataId
import org.solyton.solawi.bid.module.bid.data.api.ApiAuction
import org.solyton.solawi.bid.module.bid.data.api.ImportBiddersFromOrganization
import org.solyton.solawi.bid.waitForApi

class ImportBiddersModal(locator: Locator, trigger: Locator) : TestModal(locator, trigger) {
    override fun submitButton(): Locator = locator.getByDataId("null.modal.submit-button")
    override fun cancelButton(): Locator = locator.getByDataId("null.modal.close-button")
    override fun closeButton(): Locator = locator.locator("button:has(.fa-xmark)")

    fun importCsv(csv: String) {
        open()
        val dropzone = locator.getByText("Drag and drop files here or click to upload")
        assertThat(dropzone).isVisible()
        dropzone.evaluate(
            """(element, csv) => {
                const dataTransfer = new DataTransfer();
                dataTransfer.items.add(new File([csv], "auction-bidders.csv", { type: "text/csv" }));
                element.dispatchEvent(new DragEvent("drop", { dataTransfer, bubbles: true, cancelable: true }));
            }""",
            csv
        )
        assertThat(submitButton()).isEnabled()
        submit()
        assertThat(locator).isHidden()
    }
    fun importOrganization(): ApiAuction {
        open()
        val exact = Locator.GetByTextOptions().setExact(true)
        locator.getByText("Organisation", exact).click()
        val import = locator.locator("button:has(.fa-upload)")
        assertThat(import).isEnabled()
        val auction = locator.page().waitForApi(solawiApi, ImportBiddersFromOrganization::class) {
            import.click()
        }.decodeBodyTo<ApiAuction>()
        cancel()
        assertThat(locator).isHidden()
        return auction
    }
}
