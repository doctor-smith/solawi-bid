package org.solyton.solawi.bid.workflow.user

import org.solyton.solawi.bid.TestUserContext
import org.solyton.solawi.bid.TestWorkflow
import org.solyton.solawi.bid.module.user.data.api.userprofile.UserProfile
import org.solyton.solawi.bid.module.values.Firstname
import org.solyton.solawi.bid.module.values.Lastname
import org.solyton.solawi.bid.module.values.PhoneNumber
import org.solyton.solawi.bid.pageobjects.application.dashboard.DashboardPage
import org.solyton.solawi.bid.pageobjects.module.user.PersonalDataPage
import org.solyton.solawi.bid.pageobjects.module.user.ProfileOnboardingPage
import org.solyton.solawi.bid.pageobjects.shared.NavBar
import org.solyton.solawi.bid.recordLocalProfileName
import org.solyton.solawi.bid.waitForLoadingToFinish

data class CreateProfileInput(
    val title: String = "Dr.",
    val firstname: Firstname = Firstname("Jane"),
    val lastname: Lastname = Lastname("Doe"),
    val phoneNumber: PhoneNumber = PhoneNumber("0123456789"),
    val mobileNumber: PhoneNumber = PhoneNumber("0123456789"),
    val recipientName: String = "${firstname.value} ${lastname.value}",
    val organizationName: String,
    val addressLine1: String = "123 Main Street",
    val addressLine2: String = "Apt 2",
    val city: String = "Anytown",
    val postalCode: String = "12345",
    val stateOrProvince: String = "DE-BW",
    val countryCode: String = "DE"
)

class CreateProfileWorkflow(
    override val context: TestUserContext
) : TestWorkflow<CreateProfileInput, UserProfile> {
    override fun TestUserContext.runWith(input: CreateProfileInput): UserProfile {
        val navBar = NavBar(page)
        val dashboardPage = DashboardPage(page)
        val personalDataPage = PersonalDataPage(page)
        val onboarding = ProfileOnboardingPage(page)

        if (onboarding.isRequired()) {
            onboarding.openProfile()
        } else {
            dashboardPage.privateDataCard().click()
        }
        waitForLoadingToFinish()

        val profile = personalDataPage.createProfile(
            input.title,
            input.firstname,
            input.lastname,
            input.phoneNumber,
            input.mobileNumber,
            input.recipientName,
            input.organizationName,
            input.addressLine1,
            input.addressLine2,
            input.postalCode,
            input.city,
            input.countryCode,
            input.stateOrProvince
        )
        recordLocalProfileName(profile.firstName, profile.lastName)
        navBar.moveToDashboard()
        onboarding.assertNotRequired()
        return profile
    }
}
