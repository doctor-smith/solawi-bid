package org.solyton.solawi.bid

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.solyton.solawi.bid.module.values.Password
import org.solyton.solawi.bid.module.values.Username
import java.nio.file.Files
import java.nio.file.Paths
import java.nio.file.attribute.PosixFilePermissions
import java.util.Comparator

class LocalTestDiagnosticsTest {
    @Test
    fun `user action logs are private and separated per run`() {
        val build = Paths.get("build")
        Files.createDirectories(build)
        val root = Files.createTempDirectory(build, "local-diagnostics-test-")
        try {
            val user = StdTestUser(Username("test@example.invalid"), Password("test-password"))
            assertNull(recordLocalTestUser("Example/user-actions", user, root, false))
            assertFalse(Files.exists(root.resolve("Example")))
            assertThrows(IllegalArgumentException::class.java) {
                recordLocalTestUser("../escape/user-actions", user, root, true)
            }

            val first = requireNotNull(recordLocalTestUser("Example/user-actions", user, root, true))
            val second = requireNotNull(recordLocalTestUser("Example/user-actions", user, root, true))
            assertNotEquals(first, second)
            assertEquals(root.resolve("Example/user-actions"), first.parent)
            assertEquals("rwx------", PosixFilePermissions.toString(Files.getPosixFilePermissions(first)))
            val log = first.resolve("user.log")
            assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(log)))
            appendLocalProfileName(first, "Jane", "Roe")
            assertEquals("username: test@example.invalid\npassword: test-password\nfull name: Jane Roe\n", Files.readString(log))
            assertFalse(Files.readString(second.resolve("user.log")).contains("full name:"))
        } finally {
            Files.walk(root).use { paths -> paths.sorted(Comparator.reverseOrder()).forEach(Files::delete) }
        }
    }
}