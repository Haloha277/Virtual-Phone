package com.duospace

/**
 * Lock-after-background policy. Uses elapsedRealtime timestamps supplied by
 * Android lifecycle callbacks so wall-clock changes cannot extend the timeout.
 */
internal object LockTimeoutPolicy {
    const val IMMEDIATE = 0L
    const val THIRTY_SECONDS = 30_000L
    const val ONE_MINUTE = 60_000L
    const val FIVE_MINUTES = 300_000L

    data class Option(val millis: Long, val label: String)

    val options = listOf(
        Option(IMMEDIATE, "Immediately"),
        Option(THIRTY_SECONDS, "After 30 seconds"),
        Option(ONE_MINUTE, "After 1 minute"),
        Option(FIVE_MINUTES, "After 5 minutes")
    )

    fun shouldLock(timeoutMillis: Long, backgroundedAtMillis: Long?, nowMillis: Long): Boolean {
        require(timeoutMillis >= 0) { "Lock timeout cannot be negative" }
        if (timeoutMillis == IMMEDIATE || backgroundedAtMillis == null) return true
        return nowMillis - backgroundedAtMillis >= timeoutMillis
    }
}
