package org.solyton.solawi.bid.pageobjects.module.user

import com.microsoft.playwright.Page
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import org.solyton.solawi.bid.TestConfig
import org.solyton.solawi.bid.TestPage
import org.solyton.solawi.bid.application.api.solawiApi
import org.solyton.solawi.bid.decodeBodyTo
import org.solyton.solawi.bid.getByDataId
import org.solyton.solawi.bid.module.user.data.api.userprofile.ApiUserProfiles
import org.solyton.solawi.bid.module.user.data.api.userprofile.ReadUserProfiles
import org.solyton.solawi.bid.waitForApi

class ProfileOnboardingPage(private val page: Page) : TestPage(page, "app/dashboard") {
    fun openDashboard() {
        page.navigate("${TestConfig.BASE_URL}/app/dashboard")
    }

    fun openDashboardAndReadProfile(): ApiUserProfiles = page.waitForApi(
        api = solawiApi,
        keyOfEndpoint = ReadUserProfiles::class
    ) {
        openDashboard()
    }.decodeBodyTo()

    fun assertRequired() {
        assertThat(page.getByDataId("profile-onboarding-dialog")).isVisible()
    }

    fun isRequired(): Boolean {
        val dialog = page.getByDataId("profile-onboarding-dialog")
        val dashboard = page.getByDataId("page.dashboard.card.personal-data")
        assertThat(dialog.or(dashboard).first()).isVisible()
        return dialog.isVisible
    }

    fun openProfile() {
        page.getByDataId("profile-onboarding-dialog").getByText("Profil ausfüllen").click()
        page.waitForURL("**/app/private/data")
    }

    fun assertNotRequired() {
        assertThat(page.getByDataId("page.dashboard.card.personal-data")).isVisible()
        assertThat(page.getByDataId("profile-onboarding-dialog")).not().isVisible()
    }
}
