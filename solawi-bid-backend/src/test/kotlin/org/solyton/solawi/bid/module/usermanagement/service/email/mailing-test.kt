package org.solyton.solawi.bid.module.usermanagement.service.email

import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.Unit
import org.solyton.solawi.bid.module.user.service.email.createRegistrationMail
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MailServiceTest {
    @Unit @Test
    fun createsRegistrationEmailForConfiguredRecipient() {
        val sender = "sender@example.test"
        val recipient = "recipient@example.test"
        val link = "https://example.test/registration/fixture"

        val mail = createRegistrationMail(sender, recipient, link)

        assertEquals(sender, mail.fromRecipient?.address)
        assertEquals(recipient, mail.recipients.single().address)
        assertTrue(mail.htmlText.orEmpty().contains("href=\"$link\""))
    }
}
