package dev.grogdunn.kwalksnailosd

class CrashLoopGuard(private val maxRecoveries: Int = 3, private val windowMillis: Long = 10_000) {
    private val recoveries = ArrayDeque<Long>()

    @Synchronized
    fun allowRecovery(nowMillis: Long): Boolean {
        while (recoveries.isNotEmpty() && nowMillis - recoveries.first() > windowMillis) recoveries.removeFirst()
        if (recoveries.size >= maxRecoveries) return false
        recoveries.addLast(nowMillis)
        return true
    }
}
