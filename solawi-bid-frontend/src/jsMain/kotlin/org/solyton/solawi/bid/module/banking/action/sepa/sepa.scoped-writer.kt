package org.solyton.solawi.bid.module.banking.action.sepa

import org.evoleq.math.Writer
import org.solyton.solawi.bid.module.banking.data.application.BankingApplication
import org.solyton.solawi.bid.module.banking.data.sepa.SepaModule
import org.solyton.solawi.bid.module.values.LegalEntityId

// A response can arrive after the user has selected another organization.
internal fun <T : Any> sepaWriter(
    requested: LegalEntityId,
    update: SepaModule.(T) -> SepaModule
): Writer<BankingApplication, T> = { response -> { app ->
    if (app.legalEntity.legalEntityId != requested) app
    else app.copy(sepaModule = app.sepaModule.update(response))
} }
