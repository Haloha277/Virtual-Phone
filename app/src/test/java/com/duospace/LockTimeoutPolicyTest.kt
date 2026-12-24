package com.duospace

import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LockTimeoutPolicyTest {
    @Test
    fun immediatePolicyAlwaysLocks() {
        assertTrue(LockTimeoutPolicy.shouldLock(LockTimeoutPolicy.IMMEDIATE, 1_000L, 1_000L))
    }

    @Test
    fun doesNotLockBeforeConfiguredTimeout() {
        assertFalse(LockTimeoutPolicy.shouldLock(LockTimeoutPolicy.ONE_MINUTE, 10_000L, 69_999L))
    }

    @Test
    fun locksAtTimeoutBoundary() {
        assertTrue(LockTimeoutPolicy.shouldLock(LockTimeoutPolicy.ONE_MINUTE, 10_000L, 70_000L))
    }

    @Test
    fun locksAfterTimeout() {
        assertTrue(LockTimeoutPolicy.shouldLock(LockTimeoutPolicy.THIRTY_SECONDS, 10_000L, 50_000L))
    }

    @Test
    fun missingBackgroundTimestampFailsClosed() {
        assertTrue(LockTimeoutPolicy.shouldLock(LockTimeoutPolicy.FIVE_MINUTES, null, 50_000L))
    }

    @Test
    fun rejectsNegativeTimeout() {
        assertThrows(IllegalArgumentException::class.java) {
            LockTimeoutPolicy.shouldLock(-1L, 10_000L, 20_000L)
        }
    }
}
