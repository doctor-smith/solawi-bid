package org.solyton.solawi.bid.workflow.admin

import org.solyton.solawi.bid.*
import org.solyton.solawi.bid.module.authentication.service.generateSecurePassword
import org.solyton.solawi.bid.module.user.data.api.userprofile.isComplete
import org.solyton.solawi.bid.module.values.Firstname
import org.solyton.solawi.bid.module.values.Lastname
import org.solyton.solawi.bid.module.values.Password
import org.solyton.solawi.bid.module.values.Username
import org.solyton.solawi.bid.pageobjects.module.user.PersonalDataPage
import org.solyton.solawi.bid.pageobjects.module.user.ProfileOnboardingPage
import org.solyton.solawi.bid.pageobjects.module.user.UserManagementPage
import org.solyton.solawi.bid.pageobjects.shared.NavBar

data class CreateTestUserInput(
    val username: Username,
    val password: Password = Password(generateSecurePassword()),
    val useSuffixInUserName: Boolean = true,
    val suffix: String,
    val reportDirectory: String,
)

class CreateTestUserWorkflow(
    override val context: TestUserContext
) : TestWorkflow<CreateTestUserInput, StdTestUser> {
    override fun TestUserContext.runWith(input: CreateTestUserInput): StdTestUser =
        withFailureDiagnostics(input.reportDirectory) {

            // Create a test user and log out
            val username = input.username
            val password = input.password
            val useTimestampInUserName = input.useSuffixInUserName

            val navbar = NavBar(page)
            val userManagementPage = UserManagementPage(page)
            val onboarding = ProfileOnboardingPage(page)
            onboarding.openDashboard()
            if (onboarding.isRequired()) {
                onboarding.assertRequired()
                onboarding.openProfile()
                val profile = PersonalDataPage(page).saveProfile(
                    title = null,
                    firstname = Firstname("E2E"),
                    lastname = Lastname("Administrator"),
                    phoneNumber = null,
                    mobileNumber = null,
                    recipientName = "E2E Administrator",
                    organizationName = null,
                    addressLine1 = "Test Street 1",
                    addressLine2 = null,
                    postalCode = "12345",
                    city = "Test City",
                    countryCode = "DE",
                    stateOrProvince = "DE-BW",
                    completeExisting = true
                )
                check(profile.isComplete()) { "Administrator profile is incomplete" }
                onboarding.openDashboard()
            }
            onboarding.assertNotRequired()

            // TODO Want to navigate to userManagementPage by clicking on the right link. But the link is missing!
            //     Fix: Add rights and roles to the db by migration, so that the test user gets owner rights
            //     Then: uncomment these lines
            //
            // val dashboardPage = DashboardPage(page)
            // dashboardPage.load()
            // dashboardPage.userManagementLink().click()

            userManagementPage.load()
            // Known bug on UsermanagementPage -> CoroutineScope left composition
            dismissStrayErrorDialogIfPresent(true)

            // Create user to perform the actions
            val testUser = userManagementPage.createUserViaAdminUi(
                username,
                password,
                useTimestampInUserName
            )
            recordLocalTestUser(input.reportDirectory, testUser)

            navbar.logout()

            page.waitForURL("**/login")
            // dismiss error message: 'Token is not valid or expired'
            dismissStrayErrorDialogIfPresent(true)

            testUser
        }
}
