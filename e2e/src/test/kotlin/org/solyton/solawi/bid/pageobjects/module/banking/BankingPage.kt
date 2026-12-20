package org.solyton.solawi.bid.pageobjects.module.banking

import com.microsoft.playwright.Locator
import com.microsoft.playwright.Page
import com.microsoft.playwright.assertions.PlaywrightAssertions
import org.solyton.solawi.bid.*
import org.solyton.solawi.bid.application.api.solawiApi
import org.solyton.solawi.bid.module.banking.data.api.*

/**
 * Page object for the Banking application's organization page
 * (`/app/management/organizations/{organizationId}/banking`), covering legal-entity +
 * creditor-id setup and fiscal-year creation.
 */
class BankingPage(private val page: Page) {

    class LegalEntityManagement(override val locator: Locator): DefaultTestAccordion(locator) {

        companion object {
            const val BASE_ID = "banking.page.legal-entity"
        }

        override fun trigger(): Locator {
            return locator.getByDataId("${BASE_ID}.chevron")
        }
    }

    class CreditorBankAccountsManagement(override val locator: Locator): DefaultTestAccordion(locator) {

        companion object {
            const val BASE_ID = "banking.page.creditor-bank-accounts"
        }

        override fun trigger(): Locator {
            return locator.getByDataId("${BASE_ID}.chevron")
        }
    }

    class CustomerBankAccountsManagement(override val locator: Locator): DefaultTestAccordion(locator) {

        companion object {
            const val BASE_ID = "banking.page.customer-bank-accounts"
        }

        override fun trigger(): Locator {
            return locator.getByDataId("${BASE_ID}.chevron")
        }
    }

    class FiscalYearsManagement(override val locator: Locator): DefaultTestAccordion(locator) {

        companion object {
            const val BASE_ID = "banking.page.fiscal-years"
        }

        override fun trigger(): Locator {
            return locator.getByDataId("${BASE_ID}.chevron")
        }

    }

    class SepaManagement(override val locator: Locator): DefaultTestAccordion(locator) {

        companion object {
            const val BASE_ID = "banking.page.sepa-collections"
        }

        fun collectionKey(key: String): Locator =
            locator.getByText(key, Locator.GetByTextOptions().setExact(true))

        override fun trigger(): Locator {
            return locator.getByDataId("${BASE_ID}.chevron")
        }
    }

    //
    // API
    /////////////////////////////////////////////////////////////////////////////////////////////////////////////

    fun LegalEntityManagement(): LegalEntityManagement =
        LegalEntityManagement(page.getByDataId(LegalEntityManagement.BASE_ID))


    fun CreditorBankAccountsManagement(): CreditorBankAccountsManagement =
        CreditorBankAccountsManagement(page.getByDataId(CreditorBankAccountsManagement.BASE_ID))

    fun CustomerBankAccountsManagement(): CustomerBankAccountsManagement =
        CustomerBankAccountsManagement(page.getByDataId(CustomerBankAccountsManagement.BASE_ID))

    fun FiscalYearsManagement(): FiscalYearsManagement =
        FiscalYearsManagement(page.getByDataId(FiscalYearsManagement.BASE_ID))

    fun SepaManagement(): SepaManagement =
        SepaManagement(page.getByDataId(SepaManagement.BASE_ID))

    /**
     * Creates a legal entity (type HUMAN) for the organization and, once it exists,
     * attaches a creditor identifier (the "Gläubiger-ID") to it - a two-step UI flow,
     * since the "create" modal only sets up the legal entity itself, while the creditor
     * id can only be set afterward via "edit" (confirmed to be the only supported
     * production flow). Both the legal entity and a creditor id are required before
     * SEPA-related Banking operations (e.g. fiscal years) are permitted for the
     * organization.
     */
    fun createLegalEntityWithCreditorId(
        name: String,
        legalForm: String,
        creditorId: String
    ): ApiLegalEntity = with(LegalEntityManagement()){
        open()

        page.clickOn("banking.page.legal-entity.create-button")

        val modal = page.getByDataId("banking.modal.upsert-legal-entity.modal")
        PlaywrightAssertions.assertThat(modal).isVisible()
        // basic data
        page.locator("#name").fill(name)
        page.locator("#legal-form").fill(legalForm)
        page.clickOn("legal-entity-form.legal-entity-type-dropdown")
        // The dropdown's options are keyed by their displayed German label, not the enum
        // value (e.g. "Natürliche Person" -> LegalEntityType.HUMAN).
        page.clickOn("legal-entity-form.legal-entity-type-dropdown.option.Natürliche Person")

        // Deliberately NOT setting the creditor id here: the "create" dialog's onOk
        // handler only dispatches legal-entity creation, not creditor-identifier
        // creation (and doing so here would use a not-yet-known legal entity id). The
        // real app flow is to create the legal entity first, then set the creditor id
        // afterward via "edit", which is what the second step below does.

        // address
        page.locator("#recipientName").fill("Recipient-$name")
        page.locator("#organizationName").fill(name)
        page.locator("#addressLine1").fill("line 1")
        page.locator("#addressLine2").fill("line 2")
        page.locator("#postalCode").fill("12345")

        page.inputText("#city", "city")

        val created = page.waitForApi(
            api = solawiApi,
            keyOfEndpoint = CreateLegalEntity::class
        ) {
            page.clickOn("banking.modal.upsert-legal-entity.modal.submit-button")
        }.decodeBodyTo<ApiLegalEntity>()

        check(created.name == name) { "Unexpected legal entity created" }
        PlaywrightAssertions.assertThat(modal).not().isVisible()
        page.waitForLoadingToFinish()
        PlaywrightAssertions.assertThat(locator).containsText(name)

        // Step 2: now that the legal entity exists, re-open the form via the "edit"
        // button and set the creditor id there, matching the only supported production
        // flow.
        page.clickOn("banking.page.legal-entity.edit-button")

        PlaywrightAssertions.assertThat(modal).isVisible()
        modal.locator("#creditor-id").fill(creditorId)

        val legalEntity = page.waitForApi(
            api = solawiApi,
            keyOfEndpoint = UpdateLegalEntity::class
        ) {
            page.clickOn("banking.modal.upsert-legal-entity.modal.submit-button")
        }.decodeBodyTo<ApiLegalEntity>()

        check(legalEntity.legalEntityId == created.legalEntityId) { "Updated a different legal entity" }
        PlaywrightAssertions.assertThat(modal).not().isVisible()
        page.waitForLoadingToFinish()
        PlaywrightAssertions.assertThat(locator).containsText(creditorId)

        legalEntity
    }

    /**
     * Creates a bank account for the organization itself, used as the
     * target account for SEPA collections attached to share offers.
     */
    fun createCreditorBankAccount(
        accountHolder: String,
        iban: String,
        bic: String,
        description: String
    ): ApiBankAccount = with(CreditorBankAccountsManagement()){
        open()
        page.clickOn("banking.page.creditor-bank-accounts.create-button")

        val modal = page.getByDataId("banking.upsert-bank-account.modal")
        PlaywrightAssertions.assertThat(modal).isVisible()
        modal.locator("#account-holder").fill(accountHolder)
        modal.locator("#iban").fill(iban)
        modal.locator("#bic").fill(bic)
        modal.locator("#description").fill(description)

        // The organization card identifies creditor accounts by provider ID, even for DEBTOR.
        val account = submitBankAccount(modal, iban)
        check(account.accountHolder == accountHolder && account.description == description) {
            "Unexpected organization account holder or description"
        }
        PlaywrightAssertions.assertThat(locator.getByText(iban, Locator.GetByTextOptions().setExact(true))).isVisible()
        account
    }

    /**
     * Creates a `DEBTOR` bank account for [username] (the subscribing member), via the
     * customer bank-account card's user-search modal.
     */
    fun createDebtorBankAccount(
        username: String,
        accountHolder: String,
        iban: String,
        bic: String
    ): ApiBankAccount = with(CustomerBankAccountsManagement()){
        open()
        page.waitForLoadingToFinish()

        page.clickOn("banking.page.customer-bank-accounts.create-button")

        val modal = page.getByDataId("banking.upsert-bank-account.modal")
        PlaywrightAssertions.assertThat(modal).isVisible()
        page.waitForLoadingToFinish()

        val form = "banking.bank-account.upsert-with-user-search.form"
        val search = modal.getByDataId("$form.search-input")
        search.fill(username)
        search.press("Enter")

        val result = modal.getByText(username, Locator.GetByTextOptions().setExact(true))
        val select = modal.locator("[data-id^='$form.search-list.select.']")
        PlaywrightAssertions.assertThat(select).hasCount(1)
        PlaywrightAssertions.assertThat(result).isVisible()
        val userId = requireNotNull(select.getAttribute("data-id")).removePrefix("$form.search-list.select.")
        select.click()
        PlaywrightAssertions.assertThat(modal.getByDataId("$form.search-list.deselect.$userId")).isVisible()

        modal.locator("#account-holder").fill(accountHolder)
        modal.locator("#iban").fill(iban)
        modal.locator("#bic").fill(bic)
        modal.getByDataId("bank-account-form.is-active-dropdown").click()
        modal.getByDataId("bank-account-form.is-active-dropdown.option.TRUE").click()

        val account = submitBankAccount(modal, iban)
        check(account.accountType == ApiAccountType.DEBTOR && account.userId.value == userId) {
            "Debtor account does not match the selected user"
        }
        PlaywrightAssertions.assertThat(locator.getByText(iban, Locator.GetByTextOptions().setExact(true))).isVisible()
        account
    }

    private fun submitBankAccount(modal: Locator, iban: String): ApiBankAccount {
        val submitButton = modal.getByDataId("banking.upsert-bank-account.modal.submit-button")
        PlaywrightAssertions.assertThat(submitButton).isEnabled()
        val bankAccount = page.waitForApi(
            api = solawiApi,
            keyOfEndpoint = CreateBankAccount::class
        ) {
            submitButton.click()
        }.decodeBodyTo<ApiBankAccount>()

        check(bankAccount.isActive && bankAccount.iban.value == iban) { "Expected the submitted active bank account" }
        PlaywrightAssertions.assertThat(modal).not().isVisible()
        return bankAccount
    }

    /** Creates a fiscal year running from [start] to [end] (format `YYYY-MM-DD`). */
    fun createFiscalYear(start: String, end: String): ApiFiscalYear =
        with(FiscalYearsManagement()) {
            open()


            // page.clickOn("banking.page.fiscal-years.chevron")
            page.clickOn("banking.page.fiscal-years.create-button")

            val modal = page.getByDataId("banking.upsert-fiscal-years.modal")
            PlaywrightAssertions.assertThat(modal).isVisible()

            val startDate = page.getByDataId("upsert-fiscal-year.form.input.date.start")
            val endDate = page.getByDataId("upsert-fiscal-year.form.input.date.end")
            val submitButton = page.getByDataId("banking.upsert-fiscal-years.modal.submit-button")

            startDate.apply {
                fill(start)
                PlaywrightAssertions.assertThat(this).hasValue(start)
            }

            endDate.apply {
                fill(end)
                PlaywrightAssertions.assertThat(this).hasValue(end)
            }

            PlaywrightAssertions.assertThat(submitButton).isEnabled()

            val fiscalYear = page.waitForApi(
                api = solawiApi,
                keyOfEndpoint = CreateFiscalYear::class
            ) {
                submitButton.click()
            }.decodeBodyTo<ApiFiscalYear>()

            PlaywrightAssertions.assertThat(modal).not().isVisible()

            fiscalYear
        }
}