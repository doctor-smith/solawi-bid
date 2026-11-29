package org.solyton.solawi.bid.module.user.data.api.userprofile

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UserProfileCompletenessTest {
    @Test
    fun profileIsCompleteWhenRequiredNameAndAddressFieldsArePresent() {
        assertTrue(profile().isComplete())
    }

    @Test
    fun profileIsIncompleteWhenRequiredNameOrAddressFieldsAreMissing() {
        assertFalse(profile(firstName = " ").isComplete())
        assertFalse(profile(lastName = "").isComplete())
        assertFalse(profile(addresses = emptyList()).isComplete())
        assertFalse(profile(addressLine1 = " ").isComplete())
        assertFalse(profile(countryCode = "").isComplete())
    }

    private fun profile(
        firstName: String = "Ada",
        lastName: String = "Lovelace",
        addressLine1: String = "Main Street 1",
        countryCode: String = "DE",
        addresses: List<Address> = listOf(
            Address(
                id = "address-id",
                recipientName = "Ada Lovelace",
                organizationName = null,
                addressLine1 = addressLine1,
                addressLine2 = "",
                city = "London",
                stateOrProvince = "London",
                postalCode = "12345",
                countryCode = countryCode
            )
        )
    ) = UserProfile(
        id = "profile-id",
        userId = "user-id",
        firstName = firstName,
        lastName = lastName,
        title = null,
        phoneNumber = null,
        phoneNumber1 = null,
        addresses = addresses
    )
}
