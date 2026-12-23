package org.solyton.solawi.bid.module.bid.component.button

import org.evoleq.compose.style.data.device.DeviceType
import org.jetbrains.compose.web.testutils.ComposeWebExperimentalTestsApi
import org.solyton.solawi.bid.module.permissions.data.Context
import org.solyton.solawi.bid.module.permissions.data.Permissions
import org.solyton.solawi.bid.module.permissions.data.Right
import org.solyton.solawi.bid.module.permissions.data.Role
import org.solyton.solawi.bid.module.user.data.user.User
import org.solyton.solawi.bid.test.base.runComposeTest
import org.solyton.solawi.bid.test.storage.SimpleTestStorage
import org.w3c.dom.HTMLButtonElement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ComposeWebExperimentalTestsApi::class)
class CompletedRoundExportButtonTest {
    @Test
    fun completedRoundButtonsShareAnExportNameAndRequireTheRightInTheAuctionContext() = runComposeTest {
        val exportRole = Role(rights = listOf(Right(rightName = "EXPORT_RESULTS", rightDescription = "")))
        val manager = User(
            username = "csv-manager@example.test",
            permissions = Permissions(contexts = listOf(Context(contextId = "own", roles = listOf(exportRole))))
        )
        val defaults = SimpleTestStorage().read()
        val managerStorage = SimpleTestStorage(defaults.copy(userData = manager))
        val noRightStorage = SimpleTestStorage(defaults.copy(userData = manager.copy(permissions = Permissions())))
        val exports = mutableListOf<String>()

        composition {
            CompletedRoundExportButton(managerStorage, "own", "allowed", { DeviceType.Desktop }) { exports.add("allowed") }
            CompletedRoundExportButton(managerStorage, "foreign", "foreign", { DeviceType.Desktop }) { exports.add("foreign") }
            CompletedRoundExportButton(noRightStorage, "own", "denied", { DeviceType.Desktop }) { exports.add("denied") }
        }

        fun button(roundId: String) = root.querySelector(
            "[data-id='auction:completed-round:$roundId:file-export-button']"
        ) as HTMLButtonElement

        assertFalse(button("allowed").disabled)
        assertTrue(button("foreign").disabled)
        assertTrue(button("denied").disabled)
        button("allowed").click()
        button("foreign").click()
        button("denied").click()
        assertEquals(listOf("allowed"), exports)

        for (roundId in listOf("allowed", "foreign", "denied")) {
            assertEquals(
                "CSV-Ergebnisse exportieren",
                button(roundId).getAttribute("aria-label"),
                "Completed-round export label for $roundId"
            )
        }
    }
}
