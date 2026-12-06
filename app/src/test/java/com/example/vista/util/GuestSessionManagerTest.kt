package com.example.vista.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuestSessionManagerTest {

    @Test
    fun playbackAllowanceStartsAtFullSessionCap() {
        val manager = GuestSessionManager()

        assertEquals(45 * 60, manager.remainingSeconds)
        assertEquals(45, manager.remainingMinutes)
        assertFalse(manager.limitReached.value)
    }

    @Test
    fun nonPositivePlaybackDoesNotConsumeAllowance() {
        val manager = GuestSessionManager()

        assertFalse(manager.recordPlayback(0))
        assertFalse(manager.recordPlayback(-30))
        assertEquals(45 * 60, manager.remainingSeconds)
    }

    @Test
    fun reachingPlaybackCapLocksFurtherGuestPlayback() {
        val manager = GuestSessionManager()

        assertFalse(manager.recordPlayback(44 * 60))
        assertEquals(60, manager.remainingSeconds)
        assertTrue(manager.recordPlayback(60))
        assertTrue(manager.limitReached.value)
        assertEquals(0, manager.remainingSeconds)
        assertTrue(manager.recordPlayback(1))
        assertEquals(0, manager.remainingSeconds)
    }

    @Test
    fun oversizedPlaybackDurationSaturatesWithoutIntegerOverflow() {
        val manager = GuestSessionManager()

        assertTrue(manager.recordPlayback(Int.MAX_VALUE))
        assertEquals(0, manager.remainingSeconds)
        assertEquals(45 * 60, manager.watchedSeconds.value)
    }

    @Test
    fun guestAndMemberAdPoliciesRemainDistinct() {
        val manager = GuestSessionManager()

        assertEquals(2 * 60 * 1000L, manager.adIntervalMs(guest = true))
        assertEquals(5 * 60 * 1000L, manager.adIntervalMs(guest = false))
        assertEquals(8, manager.adSessionLimit(guest = true))
        assertEquals(5, manager.adSessionLimit(guest = false))
    }
}
