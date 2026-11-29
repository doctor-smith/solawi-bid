package org.solyton.solawi.bid

import com.microsoft.playwright.Browser
import com.microsoft.playwright.BrowserContext
import com.microsoft.playwright.Page
import org.solyton.solawi.bid.module.authentication.data.api.AccessToken
import org.solyton.solawi.bid.module.values.Password
import org.solyton.solawi.bid.module.values.Username
import java.nio.file.Files
import java.nio.file.Path

sealed interface TestUser {
    val username: Username
    val password: Password

    val accessToken: AccessToken?
    val refreshToken: String?

}

data class StdTestUser(
    override val username: Username,
    override val password: Password,
    override val accessToken: AccessToken? = null,
    override val refreshToken: String? = null,
) : TestUser

data class AdminTestUser(
    override val username: Username,
    override val password: Password,
    val storagePath: String,
    override val accessToken: AccessToken? = null,
    override val refreshToken: String? = null,
) : TestUser

data class TestUserContext(
    val user: TestUser,
    val page: Page,
    val context: BrowserContext
) : AutoCloseable {
    internal var privateDiagnosticsDirectory: Path? = null

    override fun close() {
        context.close()
    }

    fun switchUser(user: TestUser) = copy(user = user)

    // fun withUser
}

fun <T> withUser(userContext: TestUserContext, block: TestUserContext.() -> T): T {
    return userContext.use { _ ->
        userContext.block()
    }
}

infix fun AdminTestUser.on(browser: Browser): TestUserContext {
    val storedState = Files.readString(TestUtils().storageStatePath(storagePath))
    val context = browser.newContext(
        Browser.NewContextOptions().setStorageState(storedState)
    )
    return context.openPageFor(this)
}

infix fun StdTestUser.on(browser: Browser): TestUserContext {
    val context = browser.newContext()
    return context.openPageFor(this)
}

private fun BrowserContext.openPageFor(user: TestUser): TestUserContext =
    try {
        TestUserContext(user, newPage(), this)
    } catch (failure: Throwable) {
        try {
            close()
        } catch (cleanupFailure: Throwable) {
            failure.addSuppressed(cleanupFailure)
        }
        throw failure
    }
