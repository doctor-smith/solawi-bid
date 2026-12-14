package org.solyton.solawi.bid.module.banking.component.list.sepa

import androidx.compose.runtime.mutableStateOf
import kotlinx.datetime.LocalDateTime
import org.evoleq.math.Source
import org.jetbrains.compose.web.testutils.ComposeWebExperimentalTestsApi
import org.solyton.solawi.bid.module.banking.data.*
import org.solyton.solawi.bid.module.banking.data.sepa.PaymentExecutionStatus
import org.solyton.solawi.bid.module.banking.data.sepa.SepaSequenceType
import org.solyton.solawi.bid.module.banking.data.sepa.SuccessorKind
import org.solyton.solawi.bid.module.banking.data.sepa.mandate.SepaMandate
import org.solyton.solawi.bid.module.banking.data.sepa.payment.SepaPayment
import org.solyton.solawi.bid.module.banking.data.sepa.payment.SepaPaymentLink
import org.solyton.solawi.bid.test.UUID_1
import org.solyton.solawi.bid.test.UUID_2
import org.solyton.solawi.bid.test.base.runComposeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ComposeWebExperimentalTestsApi::class)
class SepaPaymentHistoryListTest {
    @Test
    fun replacingCollectionRemovesOldDebtorEvenWithStaleLinks() = runComposeTest {
        val date = LocalDateTime(2026, 12, 1, 0, 0)
        fun mandate(id: String, name: String) = SepaMandate(
            SepaMandateId(id), BankAccountId(id), name, MandateReference("M-$name"),
            date, date, null, null
        )
        fun payment(id: String) = SepaPayment(
            SepaPaymentId(id), SepaMandateId(id), SepaCollectionId(id), 20.0,
            date.date, SepaSequenceType.FRST, PaymentExecutionStatus.CONFIRMED
        )
        val selected = mutableStateOf(UUID_1)
        val links = listOf(SepaPaymentLink(SepaPaymentId(UUID_2), SepaPaymentId(UUID_1), SuccessorKind.RETRY))
        val mandates = listOf(mandate(UUID_1, "Debtor Alpha"), mandate(UUID_2, "Debtor Beta"))
        composition {
            SepaPaymentHistoryList(
                Source { links },
                Source { listOf(payment(selected.value)) },
                Source { mandates }
            )
        }
        assertTrue(root.textContent.orEmpty().contains("Debtor Alpha"))
        assertFalse(root.textContent.orEmpty().contains("Debtor Beta"))
        selected.value = UUID_2
        waitForRecompositionComplete()
        assertTrue(root.textContent.orEmpty().contains("Debtor Beta"))
        assertFalse(root.textContent.orEmpty().contains("Debtor Alpha"))
    }
}
