package com.example.securenotes.features.applock

import com.example.securenotes.features.applock.domain.Pattern
import com.example.securenotes.features.applock.domain.PatternLock
import com.example.securenotes.features.applock.domain.PatternStore
import com.example.securenotes.features.applock.domain.PatternTry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternLockTest {

    private class FakeStore : PatternStore {
        var saved: Pattern? = null
        override val hasPattern get() = saved != null
        override fun save(pattern: Pattern) { saved = pattern }
        override fun matches(pattern: Pattern) = saved == pattern
        override fun clear() { saved = null }
        override var failures = 0
        override var lockedUntil = 0L
    }

    private val store = FakeStore()
    private var now = 1_000_000L
    private val lock = PatternLock(store) { now }

    private val right = listOf(0, 3, 6, 7, 8)
    private val wrong = listOf(0, 1, 2, 5)

    @Test
    fun aPatternNeedsFourDifferentDotsOfTheGrid() {
        assertFalse(lock.set(listOf(0, 1, 2)))
        assertFalse(lock.set(listOf(0, 1, 2, 2)))
        assertFalse(lock.set(listOf(0, 1, 2, 9)))
        assertFalse(lock.hasPattern)
        assertTrue(lock.set(right))
        assertTrue(lock.hasPattern)
    }

    @Test
    fun theRightPatternLetsIn_andForgetsTheWrongTries() {
        lock.set(right)
        lock.tryPattern(wrong)
        lock.tryPattern(wrong)

        assertEquals(PatternTry.Right, lock.tryPattern(right))
        assertEquals(0, store.failures)
    }

    @Test
    fun wrongPatternsCountDownTheTriesLeft() {
        lock.set(right)

        assertEquals(PatternTry.Wrong(triesLeft = 4), lock.tryPattern(wrong))
        assertEquals(PatternTry.Wrong(triesLeft = 3), lock.tryPattern(wrong))
    }

    @Test
    fun aPatternThatIsTooShortIsNotCountedAsATry() {
        lock.set(right)

        assertEquals(PatternTry.TooShort, lock.tryPattern(listOf(0, 1)))
        assertEquals(0, store.failures)
    }

    @Test
    fun theFifthWrongPatternStartsAWaitOfHalfAMinute_evenTheRightOneWaits() {
        lock.set(right)
        repeat(4) { lock.tryPattern(wrong) }

        assertEquals(PatternTry.MustWait(now + 30_000), lock.tryPattern(wrong))
        assertEquals(PatternTry.MustWait(now + 30_000), lock.tryPattern(right))

        now += 30_000
        assertNull(lock.waitUntil)
        assertEquals(PatternTry.Right, lock.tryPattern(right))
    }

    @Test
    fun eachWrongPatternAfterTheWaitMakesTheNextWaitLonger() {
        lock.set(right)
        repeat(5) { lock.tryPattern(wrong) }
        now += 30_000

        assertEquals(PatternTry.MustWait(now + 60_000), lock.tryPattern(wrong))
        now += 60_000
        assertEquals(PatternTry.MustWait(now + 5 * 60_000), lock.tryPattern(wrong))
    }

    @Test
    fun theFingerprintForgetsTheWrongTriesAndTheWait() {
        lock.set(right)
        repeat(5) { lock.tryPattern(wrong) }

        lock.reset()

        assertNull(lock.waitUntil)
        assertEquals(PatternTry.Wrong(triesLeft = 4), lock.tryPattern(wrong))
    }

    @Test
    fun movingTheClockFarBackDoesNotMakeTheWaitEndless() {
        lock.set(right)
        repeat(5) { lock.tryPattern(wrong) }

        now -= 10L * 24 * 60 * 60 * 1000

        assertEquals(now + 30_000, lock.waitUntil)
    }

    @Test
    fun withoutAPatternNothingLetsIn() {
        assertEquals(PatternTry.Wrong(triesLeft = 0), lock.tryPattern(right))
        lock.set(right)
        lock.remove()
        assertEquals(PatternTry.Wrong(triesLeft = 0), lock.tryPattern(right))
    }
}
