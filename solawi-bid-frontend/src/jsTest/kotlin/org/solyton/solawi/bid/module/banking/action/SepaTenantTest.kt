package org.solyton.solawi.bid.module.banking.action

import org.solyton.solawi.bid.application.serialization.installSerializers
import org.solyton.solawi.bid.module.banking.action.sepa.readSepaPaymentLInksByLegalEntity
import org.solyton.solawi.bid.module.banking.data.SepaPaymentId
import org.solyton.solawi.bid.module.banking.data.api.ApiLegalEntity
import org.solyton.solawi.bid.module.banking.data.api.ApiLegalEntityType
import org.solyton.solawi.bid.module.banking.data.api.ApiSepaPaymentLink
import org.solyton.solawi.bid.module.banking.data.api.ApiSepaPaymentLinks
import org.solyton.solawi.bid.module.banking.data.api.ApiSuccessorKind
import org.solyton.solawi.bid.module.banking.data.sepa.SepaModule
import org.solyton.solawi.bid.module.banking.data.sepa.SuccessorKind
import org.solyton.solawi.bid.module.banking.data.sepa.payment.SepaPaymentHistories
import org.solyton.solawi.bid.module.banking.data.sepa.payment.SepaPaymentLink
import org.solyton.solawi.bid.module.banking.data.toDomainType
import org.solyton.solawi.bid.module.user.data.api.userprofile.Address
import org.solyton.solawi.bid.module.values.LegalEntityId
import org.solyton.solawi.bid.test.UUID_1
import org.solyton.solawi.bid.test.UUID_2
import org.solyton.solawi.bid.test.UUID_3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class SepaTenantTest {
    private val first = SepaPaymentId(UUID_1)
    private val second = SepaPaymentId(UUID_2)
    private val outside = SepaPaymentId(UUID_3)

    @Test
    fun onlyLinksWithTwoVisibleEndpointsContributeToHistory() {
        for (kind in SuccessorKind.values()) {
            val history = SepaPaymentHistories.build(
                listOf(first, second),
                listOf(
                    SepaPaymentLink(first, outside, kind),
                    SepaPaymentLink(second, first, kind),
                    SepaPaymentLink(outside, second, kind)
                )
            )
            assertEquals(listOf(first), history.all.map { it.id })
            assertEquals(kind, history.all.single().links.single().kind)
            assertEquals(first, history.predecessorOf(second)?.id)
            assertTrue(history.hasSuccessors(first))
            assertNull(history[outside])
            assertNull(history.predecessorOf(outside))
        }
    }

    @Test
    fun missingPredecessorDoesNotHideVisiblePayment() {
        val links = listOf(SepaPaymentLink(first, outside, SuccessorKind.RETRY))
        val history = SepaPaymentHistories.build(listOf(first), links)
        assertEquals(first, history.all.single().id)
        assertNull(history.predecessorOf(first))
        assertTrue(SepaPaymentHistories.build(emptyList(), links).all.isEmpty())
    }

    @Test
    fun switchingCreditorClearsLinksAndIgnoresLateResponses() {
        installSerializers()
        val a = LegalEntityId(UUID_1)
        val b = LegalEntityId(UUID_2)
        val app = testBankingApplication.copy(
            legalEntity = testBankingApplication.legalEntity.copy(legalEntityId = a)
        )
        val oldRequest = readSepaPaymentLInksByLegalEntity(a)
        val links = ApiSepaPaymentLinks(listOf(ApiSepaPaymentLink(second, first, ApiSuccessorKind.RETRY)))
        val loaded = oldRequest.writer(links)(app)
        assertEquals(links.toDomainType(), loaded.sepaModule.sepaPaymentLinks)

        val entity = ApiLegalEntity(
            b, b, "B", null, ApiLegalEntityType.ORGANIZATION,
            Address(UUID_3, "B", null, "Street", "", "City", "", "12345", "DE")
        )
        val switch = readPersonalLegalEntity(b.value)
        val switched = switch.writer(entity)(loaded)
        assertEquals(SepaModule(), switched.sepaModule)
        assertSame(switched, oldRequest.writer(links)(switched))

        val current = readSepaPaymentLInksByLegalEntity(b)
        val newLinks = ApiSepaPaymentLinks(listOf(ApiSepaPaymentLink(outside, second, ApiSuccessorKind.AD_HOC)))
        val refreshed = current.writer(newLinks)(switched)
        assertEquals(newLinks.toDomainType(), refreshed.sepaModule.sepaPaymentLinks)
        assertSame(refreshed, oldRequest.writer(ApiSepaPaymentLinks(emptyList()))(refreshed))
        assertEquals(refreshed.sepaModule, switch.writer(entity)(refreshed).sepaModule)
    }
}
