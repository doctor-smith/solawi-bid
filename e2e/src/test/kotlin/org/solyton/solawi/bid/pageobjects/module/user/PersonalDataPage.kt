package org.solyton.solawi.bid.pageobjects.module.user

import com.microsoft.playwright.Locator
import com.microsoft.playwright.Page
import com.microsoft.playwright.assertions.PlaywrightAssertions
import org.solyton.solawi.bid.*
import org.solyton.solawi.bid.application.api.solawiApi
import org.solyton.solawi.bid.module.user.data.api.userprofile.CreateUserProfile
import org.solyton.solawi.bid.module.user.data.api.userprofile.UpdateUserProfile
import org.solyton.solawi.bid.module.user.data.api.userprofile.UserProfile
import org.solyton.solawi.bid.module.user.data.api.userprofile.isComplete
import org.solyton.solawi.bid.module.values.Firstname
import org.solyton.solawi.bid.module.values.Lastname
import org.solyton.solawi.bid.module.values.PhoneNumber

/**
 * Page object for the current user's personal-data page (`/app/private/data`), covering
 * creation and completion of a personal user profile (name, contact data, address).
 */
class PersonalDataPage(private val page: Page) : TestPage(page, "app/private/data") {

    fun navigateTo(hasToNavigate: Boolean = false) {
        if (hasToNavigate) load()
        page.dismissStrayErrorDialogIfPresent()
        page.waitForLoadingToFinish()
    }

    private fun openProfileForm(completeExisting: Boolean): Boolean {
        val create = page.getByDataId("private-data.page.profile.create")
        val edit = page.getByDataId("private-data.page.profile.edit")
        PlaywrightAssertions.assertThat(create.or(edit).first()).isVisible()
        val editing = edit.isVisible
        check(!editing || completeExisting) { "Expected a new profile, but one already exists" }
        if (editing) edit.click() else create.click()
        return editing
    }

    @Suppress("LongParameterList")
    fun saveProfile(
        title: String?,
        firstname: Firstname,
        lastname: Lastname,
        phoneNumber: PhoneNumber?,
        mobileNumber: PhoneNumber?,
        recipientName: String,
        organizationName: String?,
        addressLine1: String,
        addressLine2: String?,
        postalCode: String,
        city: String,
        countryCode: String,
        stateOrProvince: String,
        completeExisting: Boolean = false
    ): UserProfile {
        val editing = openProfileForm(completeExisting)
        val modal = page.getByDataId("upsert-user-profile.modal")
        PlaywrightAssertions.assertThat(modal).isVisible()

        fun fillRequired(field: String, value: String) {
            val input = modal.getByDataId("user-profile.form.$field-input")
            if (!editing || input.inputValue().isBlank()) input.fill(value)
        }

        title?.let {
            modal.getByDataId("user-profile.form.title-input").fill(title)
        }
        fillRequired("firstname", firstname.value)
        fillRequired("lastname", lastname.value)
        phoneNumber?.value?.let {
            modal.getByDataId("user-profile.form.phone-number-input").fill(it)
        }
        mobileNumber?.value?.let {
            modal.getByDataId("user-profile.form.cell-phone-number-input").fill(it)
        }

        // address data
        fillRequired("address.recipient-name", recipientName)
        organizationName?.let { modal.getByDataId("user-profile.form.address.organization-name-input").fill(it) }
        fillRequired("address.address-line-1", addressLine1)
        addressLine2?.let {
            modal.getByDataId("user-profile.form.address.address-line-2-input").fill(it)
        }
        fillRequired("address.city", city)
        fillRequired("address.postal-code", postalCode)

        if (editing) completeAddressRegion(modal, countryCode, stateOrProvince)

        val submitButton = modal.getByDataId("upsert-user-profile.modal.submit-button")
        PlaywrightAssertions.assertThat(submitButton).isEnabled()

        val response = page.waitForApi(
            api = solawiApi,
            keyOfEndpoint = if (editing) UpdateUserProfile::class else CreateUserProfile::class
        ) {
            submitButton.click()
        }

        PlaywrightAssertions.assertThat(modal).not().isVisible()

        val userProfile = response.decodeBodyTo<UserProfile>()
        check(userProfile.isComplete()) { "Saved personal profile is incomplete" }
        PlaywrightAssertions.assertThat(page.getByDataId("private-data.page.profile.edit")).isVisible()
        return userProfile
    }

    private fun completeAddressRegion(modal: Locator, countryCode: String, stateOrProvince: String) {
        // Dropdown option IDs contain translated labels. Preserve existing selections.
        val countryId = "user-profile.form.address.country-code-input"
        val country = modal.getByDataId(countryId)
        if (country.innerText().contains("Select ...")) {
            check(countryCode == "DE") { "Unsupported fallback country: $countryCode" }
            country.click()
            modal.getByDataId("$countryId.option.Deutschland")
                .or(modal.getByDataId("$countryId.option.Germany")).click()
        }
        val stateId = "user-profile.form.address.state-or-province-input"
        val state = modal.getByDataId(stateId)
        if (state.innerText().contains("Select ...")) {
            check(stateOrProvince == "DE-BW") { "Unsupported fallback state: $stateOrProvince" }
            state.click()
            modal.getByDataId("$stateId.option.Baden-Württemberg").click()
        }
    }
}
