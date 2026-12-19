package org.solyton.solawi.bid
import com.microsoft.playwright.*
import com.microsoft.playwright.assertions.LocatorAssertions
import com.microsoft.playwright.assertions.PlaywrightAssertions.assertThat
import com.microsoft.playwright.options.WaitForSelectorState
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.evoleq.ktorx.api.Api
import org.evoleq.ktorx.result.Result
import org.evoleq.ktorx.result.serializers
import org.evoleq.language.Locale
import org.junit.jupiter.api.Assertions.assertTrue
import org.solyton.solawi.bid.TestConfig.SCREENSHOT_ROOT_DIR
import org.solyton.solawi.bid.application.pipeline.installSerializers
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions
import java.util.UUID
import java.util.concurrent.CancellationException
import java.util.function.Consumer
import kotlin.reflect.KClass

fun Page.log(message: String) = evaluate("(m)=>console.log(m)", message)

fun Page.warn(message: String) = evaluate("(m)=>console.warn(m)", message)

fun Page.debug(message: String) = evaluate("(m)=>console.debug(m)", message)

fun Page.info(message: String) = evaluate("(m)=>console.info(m)", message)

fun Page.error(message: String) = evaluate("(m)=>console.error(m)", message)

fun Page.getByDataId(testId: String): Locator {
    return locator("[data-id='$testId']")
}

fun Page.getByPartialDataId(testId: String): Locator {
    return locator("[data-id*='$testId']")
}

fun Locator.getByDataId(testId: String): Locator {
    return locator("[data-id='$testId']")
}

fun Locator.getByPartialDataId(testId: String): Locator {
    return locator("[data-id*='$testId']")
}

fun Page.put(testId: String, value: String) = getByDataId(testId).fill(value)

fun Locator.fillPassword(password: String) {
    try {
        fill(password)
    } catch (_: PlaywrightException) {
        throw AssertionError("Could not fill password field")
    }
}

fun Page.clickOn(testId: String) = getByDataId(testId).apply {
    assertThat(this).isVisible()
    click()
}
/**
 * Many pages render a full-page `Loading()` overlay (`div.loading-page`) while their data is
 * still being fetched asynchronously. Interacting with elements underneath it too early (e.g.
 * right after a navigation) leads to flaky `TimeoutError`s, since the overlay briefly covers the
 * whole page. Call this after navigating/clicking and before the next interaction to wait until
 * the overlay is gone, the same way a real user would wait for the page to finish loading.
 */
fun Page.waitForLoadingToFinish(timeoutMs: Double = 30_000.0) {
    val loadingSpinner = locator("div.loading-page")
    assertThat(loadingSpinner).not().isVisible(
        LocatorAssertions.IsVisibleOptions().setTimeout(timeoutMs)
    )
}

fun TestUserContext.waitForLoadingToFinish(timeoutMs: Double = 30_000.0) {
    page.waitForLoadingToFinish(timeoutMs)
}

fun Page.inputText(selector: String, value: String): Page = apply{
    locator(selector).fill(value)
}

/**
 * Navigating straight to one of these pages can briefly flash one or more unrelated
 * error dialogs on first mount (e.g. a "coroutine scope left the composition" error, or
 * the organization page's per-row application-context lookups transiently failing right
 * after a context was just created), which cover the whole page and can even stack on
 * top of each other. If any show up, dismiss all of them so the page below becomes
 * interactable again, just like a real user clicking them away one by one would.
 */
fun Page.dismissStrayErrorDialogIfPresent(dismiss: Boolean = true) {
    if (!dismiss) return
    val errorOk = getByDataId("null.modal.submit-button")
    while (true) {
        try {
            errorOk.first().waitFor(
                Locator.WaitForOptions().setTimeout(3000.0).setState(WaitForSelectorState.VISIBLE)
            )
            errorOk.first().click()
        } catch (e: TimeoutError) {
            // No (more) stray error dialogs - nothing left to dismiss.
            return
        }
    }
}

fun TestUserContext.dismissStrayErrorDialogIfPresent(dismiss: Boolean = true) {
    page.dismissStrayErrorDialogIfPresent(dismiss)
}

/**
 * Clicks [dataId] if (and only if) it is currently visible, within a short timeout.
 * Used to drive an application through whichever lifecycle steps it still needs
 * (available -> registered -> trialing -> active), without needing to know its
 * current state up front: steps that don't apply (already done, or not reached yet)
 * are simply skipped.
 */
fun Page.clickIfPresent(dataId: String, timeoutMs: Double = 3000.0): Boolean {
    val locator = getByDataId(dataId).first()

    try {
        locator.waitFor(
            Locator.WaitForOptions()
                .setTimeout(timeoutMs)
                .setState(WaitForSelectorState.VISIBLE)
        )
    } catch (_: TimeoutError) {
        return false
    }

    locator.click()
    return true
}

/**
 * Navigates to the organization-scoped page of a booked application by going through
 * its "organizations with <application>" list page and clicking the plain-text link
 * for [organizationName], rather than guessing the organization's id.
 */
fun Page.navigateToOrganizationApplicationPage(listSegment: String, organizationName: String, hasToNavigate: Boolean = false) {
    if (hasToNavigate) navigate("${TestConfig.BASE_URL}/app/management/organizations/with/$listSegment")
    dismissStrayErrorDialogIfPresent()
    waitForLoadingToFinish()

    // This list page renders each organization as a plain clickable `<span>` (the
    // shared `Link` composable, which does client-side routing via `onClick`, not a
    // real `<a>` tag) with the organization's name as its text (no `data-id`), so
    // locate it by text instead.
    locator("span", Page.LocatorOptions().setHasText(organizationName)).first().click()
    waitForLoadingToFinish()
    dismissStrayErrorDialogIfPresent()
}

private val diagnosticRoutes = setOf(
    "/auction/all",
    "/auction/create",
    "/banking/bank-accounts/all",
    "/banking/fiscal-years/all",
    "/banking/legal-entities/personal",
    "/distribution-points/all",
    "/organizations/all",
    "/users/by-organization",
    "/users/profiles/read-by-ids",
    "/users/query"
)

private val browserErrorTypes = listOf(
    "IllegalArgumentException",
    "IllegalStateException",
    "NoSuchElementException",
    "IndexOutOfBoundsException",
    "ReferenceError",
    "TypeError"
)

/** Record response statuses and static route labels. Browser data can contain credentials. */
fun <T> Page.withFailureDiagnostics(testCase: String? = null, privateDirectory: Path? = null, block: () -> T): T {
    val networkLog = StringBuilder()
    val browserErrors = mutableListOf<String>()
    val errorListener = Consumer<String> { error ->
        browserErrors += browserErrorTypes.firstOrNull { it in error } ?: "Unclassified error"
    }
    val listener = Consumer<Response> { response ->
        if (response.status() >= 400) {
            val path = runCatching { URI(response.url()).path }.getOrNull()
            val label = diagnosticRoutes.firstOrNull { route -> path?.endsWith(route) == true }
            networkLog.appendLine("HTTP ${response.status()}${label?.let { " " + it }.orEmpty()}")
        }
    }
    onResponse(listener)
    onPageError(errorListener)
    try {
        return block()
    } catch (failure: Throwable) {
        if (failure is CancellationException) throw failure
        try {
            val dir = Paths.get(SCREENSHOT_ROOT_DIR, testCase.orEmpty(), "run-${UUID.randomUUID()}")
            Files.createDirectories(dir)
            Files.writeString(dir.resolve("failure-network.log"), networkLog.toString())
            Files.writeString(dir.resolve("failure-browser-errors.log"), browserErrors.joinToString("\n"))
            privateDirectory?.let {
                writePrivateDiagnostic(it, "failure-network.log", networkLog.toString())
                writePrivateDiagnostic(it, "failure-browser-errors.log", browserErrors.joinToString("\n"))
            }
            val shareType = getByDataId("shares.page.share-type")
            val toggle = shareType.getByDataId("shares.page.share-type.chevron")
            val create = shareType.getByDataId("shares.page.share-type.create-button")
            val toggleCount = toggle.count()
            val opened = toggleCount == 1 && toggle.getAttribute("opened", Locator.GetAttributeOptions().setTimeout(500.0)) == "true"
            val profileCreate = getByDataId("private-data.page.profile.create").count()
            val profileEdit = getByDataId("private-data.page.profile.edit").count()
            val profileToggle = getByDataId("private-data.page.profile.chevron")
            val profileOpened = if (profileToggle.count() == 1) profileToggle.getAttribute("opened") else null
            Files.writeString(dir.resolve("failure-ui.log"), "Share Types: ${shareType.count()}, toggles: $toggleCount, opened: $opened, create: ${create.count()}\nProfile: opened=$profileOpened, create=$profileCreate, edit=$profileEdit\n")
        } catch (_: Exception) {
            // Diagnostics must preserve the original test failure.
        }
        throw failure
    } finally {
        offResponse(listener)
        offPageError(errorListener)
    }
}

fun <T> TestUserContext.withFailureDiagnostics(testCase: String? = null, block: () -> T): T {
    val testUser = user as? StdTestUser
    val directory = if (testUser != null && testCase?.endsWith("/user-actions") == true) {
        recordLocalTestUser(testCase, testUser)
    } else null
    privateDiagnosticsDirectory = directory
    return try {
        page.withFailureDiagnostics(testCase, directory, block)
    } finally {
        privateDiagnosticsDirectory = null
    }
}

fun recordLocalTestUser(testCase: String, user: StdTestUser): Path? {
    val enabled = System.getenv("E2E_LOCAL_DIAGNOSTICS") == "true" && System.getenv("CI") == null && TestConfig.BASE_URL == "http://localhost:18080"
    return recordLocalTestUser(testCase, user, Paths.get("build", "private-e2e-runs"), enabled)
}

internal fun recordLocalTestUser(testCase: String, user: StdTestUser, root: Path, enabled: Boolean): Path? {
    if (!enabled) return null
    val parts = testCase.split('/').filter { it.isNotBlank() }
    require(parts.isNotEmpty() && parts.all { it.matches(Regex("[A-Za-z0-9._-]+")) && it != "." && it != ".." })
    val privateDirectory = root.resolve(parts.joinToString("/"))
    val directoryPermissions = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------"))
    val filePermissions = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------"))
    Files.createDirectories(privateDirectory, directoryPermissions)
    val runDirectory = Files.createTempDirectory(privateDirectory, "run-", directoryPermissions)
    val file = runDirectory.resolve("user.log")
    Files.createFile(file, filePermissions)
    Files.writeString(file, "username: ${user.username.value}\npassword: ${user.password.value}\n", StandardOpenOption.WRITE)
    println("Local test user credentials: $file")
    return runDirectory
}

private fun writePrivateDiagnostic(directory: Path, fileName: String, contents: String) {
    val file = directory.resolve(fileName)
    Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
    Files.writeString(file, contents, StandardOpenOption.WRITE)
}

fun TestUserContext.recordLocalProfileName(firstName: String, lastName: String) {
    val directory = privateDiagnosticsDirectory ?: return
    appendLocalProfileName(directory, firstName, lastName)
}

internal fun appendLocalProfileName(directory: Path, firstName: String, lastName: String) {
    val name = "$firstName $lastName".replace(Regex("[\\r\\n]+"), " ")
    Files.writeString(directory.resolve("user.log"), "full name: $name\n", StandardOpenOption.APPEND)
}

fun Page.waitForApi(
    api: Api,
    keyOfEndpoint: KClass<*>,
    expectedStatus: Int = 200,
    options: Page.WaitForResponseOptions = Page.WaitForResponseOptions(),
    action: () -> Unit
): Response {
    val endPoint = requireNotNull( api.getValue(keyOfEndpoint) ) {
        "Required endpoint not found: searched for ${keyOfEndpoint.simpleName}"
    }
    val response = this.waitForResponse(
         { r ->
        r.url().contains(endPoint.url) && r.request().method().equals(endPoint.method, ignoreCase = true)
        },
        options,
        action
    )
    assertTrue(response.status() == expectedStatus, "API Call to ${endPoint.url} failed with ${response.status()}")
    return response
}

fun serializers() : Map<KClass<*>, KSerializer<*>> {
    if (serializers.isEmpty()) installSerializers()
    return serializers
}

inline fun <reified T> Response.decodeBodyTo(
    json: Json = Json { ignoreUnknownKeys = true }
): T {
    val serializer = requireNotNull (serializers()[T::class]) {
        "Serializer not defined"
    }
    val result = try {
        json.decodeFromString(Result.serializer(serializer), text())
    } catch (_: SerializationException) {
        throw AssertionError("Could not decode ${T::class.simpleName} response")
    }
    assertTrue(result is Result.Success)
    require(result is Result.Success<*>)
    return result.data as T
}


fun kotlinx.datetime.LocalDateTime.format(locale: Locale): String = when(locale) {
    Locale.De -> "${dayOfMonth.toString().padStart(2, '0')}." +
            "${monthNumber.toString().padStart(2, '0')}.$year"

    Locale.En -> "$year/" +
            "${monthNumber.toString().padStart(2, '0')}/" +
            "${dayOfMonth.toString().padStart(2, '0')}"

    Locale.Iso -> "$year-" +
            "${monthNumber.toString().padStart(2, '0')}-" +
            "${dayOfMonth.toString().padStart(2, '0')}"
}

