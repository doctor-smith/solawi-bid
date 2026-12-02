package org.solyton.solawi.bid.module.banking.service

import org.jetbrains.exposed.sql.Transaction
import org.solyton.solawi.bid.module.auditable.markModifiedBy
import org.solyton.solawi.bid.module.banking.repository.syncSepaPaymentTemplate
import org.solyton.solawi.bid.module.banking.schema.SepaMandateDataMapping
import org.solyton.solawi.bid.module.banking.schema.SepaMandateDataMappings
import java.util.UUID

/** Updates the reference's contribution to each linked payment template. */
fun Transaction.updateSepaReferenceAmount(modifier: UUID, referenceId: UUID, amount: Double) {
    val mappings = SepaMandateDataMapping.find {
        SepaMandateDataMappings.referenceId eq referenceId
    }.filter { it.amount != amount }

    mappings.forEach { mapping ->
        mapping.amount = amount
        mapping.markModifiedBy(modifier)
    }

    mappings.mapNotNull { mapping ->
        mapping.collection?.let { collection -> mapping.mandate to collection }
    }.distinct().forEach { (mandate, collection) ->
        syncSepaPaymentTemplate(modifier, mandate, collection)
    }
}
