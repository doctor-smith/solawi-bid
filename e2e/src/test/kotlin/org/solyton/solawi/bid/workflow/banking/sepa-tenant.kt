package org.solyton.solawi.bid.workflow.banking

import com.microsoft.playwright.Page
import com.microsoft.playwright.Request
import com.microsoft.playwright.options.RequestOptions
import kotlinx.datetime.LocalDate
import kotlinx.serialization.serializer
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.evoleq.ktorx.result.Result
import org.solyton.solawi.bid.*
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import org.solyton.solawi.bid.module.banking.data.SepaPaymentId
import org.solyton.solawi.bid.module.banking.data.api.*
import org.solyton.solawi.bid.pageobjects.module.banking.BankingPage
import org.solyton.solawi.bid.pageobjects.shared.NavBar
import org.solyton.solawi.bid.workflow.shares.*

internal data class TenantInput(val suffix: String) {
    val organization = "sepa-org-$suffix"
    val key = "sepa-$suffix"
    val setup = SetupShareEnvironmentInput(
        organizationName = organization,
        fiscalYears = listOf(FiscalYearPeriod("3027-01-01", "3027-12-31")),
        distributionPointName = "depot-$suffix",
        shareTypeName = "share-$suffix",
        shareTypeKey = "key-$suffix",
        offers = listOf(ShareOfferConfig(
            "3027", ahcAuthorizationRequired = true,
            sepaCollectionConfig = SepaCollectionConfig(key, "E2E$suffix")
        ))
    )
}

internal data class TenantPayments(
    val input: TenantInput,
    val entity: String,
    val first: SepaPaymentId,
    val second: SepaPaymentId
)

internal data class PaymentPair(val a: TenantPayments, val b: TenantPayments)

private val json = Json { ignoreUnknownKeys = true }

private inline fun <reified T : Any> success(body: String): T {
    val result = try {
        json.decodeFromString(Result.serializer(serializer<T>()), body)
    } catch (_: kotlinx.serialization.SerializationException) {
        throw AssertionError("Unexpected SEPA response format")
    }
    check(result is Result.Success) { "Expected successful SEPA response" }
    return result.data
}

private fun Page.openCollection(input: TenantInput, entity: String): Pair<SepaCollection, Request> {
    val response = waitForResponse({ candidate ->
        candidate.request().method() == "GET" &&
            candidate.url().contains("/banking/sepa/collections/by-legal-entity") &&
            candidate.url().contains("legal_entity=$entity")
    }) {
        navigateToOrganizationApplicationPage("banking", input.organization, true)
    }
    check(response.status() == 200)
    val collection = success<SepaCollections>(response.text()).all.single { it.collectionKey.value == input.key }
    val card = BankingPage(this).SepaManagement()
    card.open()
    assertThat(card.collectionKey(input.key)).isVisible()
    return collection to response.request()
}

// Use the current test session only for the local SEPA API. No file generation or bank submission.
private fun Request.sepaBase() = url().substringBefore("/collections/by-legal-entity")

private fun Request.options(): RequestOptions =
    RequestOptions.create()
        .setHeader("Authorization", requireNotNull(headerValue("authorization")))
        .setHeader("CONTEXT", requireNotNull(headerValue("context")))
        .setHeader("Content-Type", "application/json")

private fun Page.seedPayments(input: TenantInput, entity: String): TenantPayments {
    val (collection, request) = openCollection(input, entity)
    val mandate = requireNotNull(collection.sepaMandates).all.single()
    fun create(day: Int, predecessor: SepaPaymentId?): SepaPaymentId {
        val payment = CreateAdHocSepaPayment(
            mandate.sepaMandateId, collection.sepaCollectionId, 17.0, LocalDate(3027, 2, day),
            PaymentExecutionStatus.CREATED, predecessor
        )
        val response = context().request().post(
            "${request.sepaBase()}/payments/create-ad-hoc",
            request.options().setData(Json.encodeToString(payment))
        )
        check(response.status() == 200) { "Creating a test payment returned ${response.status()}" }
        return success<SepaPayment>(response.text()).sepaPaymentId
    }
    val first = create(1, null)
    return TenantPayments(input, entity, first, create(2, first))
}

internal class SetupTenantPayments(override val context: TestUserContext) : TestWorkflow<String, PaymentPair> {
    override fun TestUserContext.runWith(input: String): PaymentPair {
        fun subscribe(tenant: TenantInput, setup: ShareEnvironmentSetupResult): TenantPayments {
            run(CreateShareSubscriptionWorkflow(this)) withInput CreateShareSubscriptionInput(
                memberName = "Jane Doe", fiscalYearKey = "3027", shareTypeName = tenant.setup.shareTypeName,
                distributionPointName = tenant.setup.distributionPointName, price = "100", quantity = "1",
                ahcAuthorized = true, attachSepaMandate = true
            )
            return page.seedPayments(tenant, setup.banking.legalEntity.legalEntityId.value)
        }
        val a = TenantInput("${input}a")
        val b = TenantInput("${input}b")
        val first = run(SetupShareEnvironmentWorkflow(this)) withInput a.setup
        val firstPayments = subscribe(a, first)
        NavBar(page).moveToDashboard()
        val second = setupShareOrganization(b.setup, first.userProfile)
        return PaymentPair(firstPayments, subscribe(b, second))
    }
}

internal fun Page.checkPaymentScope(own: TenantPayments, other: TenantPayments) {
    val (collection, request) = openCollection(own.input, own.entity)
    assertThat(BankingPage(this).SepaManagement().collectionKey(other.input.key)).hasCount(0)
    val expected = setOf(own.first, own.second)
    check(requireNotNull(collection.sepaPayments).all.map { it.sepaPaymentId }.toSet() == expected)
    val api = context().request()
    val base = request.sepaBase()
    val invalid = CreateAdHocSepaPayment(
        requireNotNull(collection.sepaMandates).all.single().sepaMandateId,
        collection.sepaCollectionId, 21.0, LocalDate(3027, 2, 3), PaymentExecutionStatus.CREATED, other.second
    )
    val denied = api.post("$base/payments/create-ad-hoc", request.options().setData(Json.encodeToString(invalid)))
    check(denied.status() == 403) { "Expected forbidden cross-organization link, got ${denied.status()}" }
    val links = api.get("$base/payment-links/by-legal-entity?legal_entity=${own.entity}", request.options())
    check(links.status() == 200)
    val link = success<SepaPaymentLinks>(links.text()).all.single()
    check(link.predecessorId == own.first && link.successorId == own.second && link.kind == SuccessorKind.AD_HOC)
    val refreshed = api.get("$base/collections/by-legal-entity?legal_entity=${own.entity}", request.options())
    check(refreshed.status() == 200)
    val payments = success<SepaCollections>(refreshed.text()).all.single().sepaPayments
    check(requireNotNull(payments).all.map { it.sepaPaymentId }.toSet() == expected)
}
