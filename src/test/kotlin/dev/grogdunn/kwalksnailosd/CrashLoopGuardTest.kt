package dev.grogdunn.kwalksnailosd

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CrashLoopGuardTest {
    @Test
    fun recoversUntilTheLimitThenAgainOnceTheWindowHasPassed() {
        val guard = CrashLoopGuard(maxRecoveries = 2, windowMillis = 1_000)
        assertTrue(guard.allowRecovery(0))
        assertTrue(guard.allowRecovery(100))
        assertFalse(guard.allowRecovery(200))
        assertTrue(guard.allowRecovery(1_150))
    }
}
