package com.aroli.storybox.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParentCodeTest {

    @Test
    fun acceptsSetCodeAndBackupCode() {
        assertTrue(codeAccepted("123456", "123456"))
        assertTrue(codeAccepted(BACKUP_PARENT_CODE, "123456"))
    }

    @Test
    fun refusesWrongPartialAndEmptyCodes() {
        assertFalse(codeAccepted("654321", "123456"))
        assertFalse(codeAccepted("12345", "123456"))
        assertFalse(codeAccepted("", "123456"))
        // Un code réglé vide ne doit pas ouvrir le menu sur une saisie vide.
        assertFalse(codeAccepted("", ""))
    }

    @Test
    fun lockoutStartsAfterThreeFailuresAndDoubles() {
        (0..3).forEach { assertEquals(0L, lockoutMillis(it)) }
        assertEquals(30_000L, lockoutMillis(4))
        assertEquals(60_000L, lockoutMillis(5))
        assertEquals(120_000L, lockoutMillis(6))
        assertEquals(240_000L, lockoutMillis(7))
        assertEquals(300_000L, lockoutMillis(8))
        assertEquals(300_000L, lockoutMillis(50))
        assertEquals(300_000L, lockoutMillis(Int.MAX_VALUE))
    }

    @Test
    fun failureCountsAndSetsLockout() {
        var attempts = CodeAttempts()
        repeat(3) { attempts = attempts.afterFailure(1_000L) }
        assertEquals(3, attempts.failures)
        assertEquals(0L, attempts.remainingMs(1_000L))
        attempts = attempts.afterFailure(1_000L)
        assertEquals(4, attempts.failures)
        assertEquals(31_000L, attempts.lockedUntil)
    }

    @Test
    fun failureNeverShortensLockout() {
        // Le 4e échec fixerait la fin à 30 s : l'attente en cours, plus longue, est gardée.
        val after = CodeAttempts(failures = 3, lockedUntil = 500_000L).afterFailure(0L)
        assertEquals(500_000L, after.lockedUntil)
    }

    @Test
    fun remainingIsClampedBetweenZeroAndCap() {
        val attempts = CodeAttempts(failures = 4, lockedUntil = 31_000L)
        assertEquals(30_000L, attempts.remainingMs(1_000L))
        assertEquals(10_000L, attempts.remainingMs(21_000L))
        assertEquals(0L, attempts.remainingMs(31_000L))
        assertEquals(0L, attempts.remainingMs(99_000L))
        assertEquals(300_000L, CodeAttempts(8, 300_000L).remainingMs(0L))
        // État restauré après un redémarrage : l'horloge est repartie de zéro, l'état est périmé.
        assertEquals(0L, CodeAttempts(8, 9_000_000L).remainingMs(0L))
    }

    @Test
    fun checkRefusesEvenRightCodesWhileLocked() {
        val locked = CodeAttempts(failures = 4, lockedUntil = 31_000L)
        assertEquals(CodeResult.Locked, locked.check("123456", "123456", 10_000L))
        assertEquals(CodeResult.Locked, locked.check(BACKUP_PARENT_CODE, "123456", 10_000L))
        assertEquals(CodeResult.Accepted, locked.check("123456", "123456", 31_000L))
        assertEquals(CodeResult.Rejected, locked.check("000001", "123456", 31_000L))
    }
}
