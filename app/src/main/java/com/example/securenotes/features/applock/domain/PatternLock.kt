package com.example.securenotes.features.applock.domain

import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * A pattern is the dots the finger went through, in order. The dots of the
 * 3 by 3 grid are numbered 0 to 8, row by row.
 */
typealias Pattern = List<Int>

/** Where the pattern's check value and the count of wrong tries are kept. */
interface PatternStore {
    val hasPattern: Boolean

    /** Keeps a check value of [pattern]; the pattern itself is never kept. */
    fun save(pattern: Pattern)

    fun matches(pattern: Pattern): Boolean

    fun clear()

    /** Wrong tries in a row since the last right entry. */
    var failures: Int

    /** Until this time (epoch millis) the pattern is not accepted; 0 when it is. */
    var lockedUntil: Long
}

/** What came of trying a pattern at the entrance. */
sealed class PatternTry {
    object Right : PatternTry()

    /** Too few dots: it is not counted as a try. */
    object TooShort : PatternTry()

    data class Wrong(val triesLeft: Int) : PatternTry()

    /** Too many wrong tries: the pattern is not accepted until [untilMs] (epoch millis). */
    data class MustWait(val untilMs: Long) : PatternTry()
}

/**
 * Entering the app with a pattern instead of the fingerprint.
 *
 * After [FREE_TRIES] wrong patterns in a row the pattern has to wait, longer
 * after each further wrong one. The count is kept on the phone, so closing the
 * app does not reset it. A right pattern or the fingerprint resets it.
 */
class PatternLock @Inject constructor(
    private val store: PatternStore,
    private val clock: Clock,
) {
    /** The time now, in epoch millis. */
    fun interface Clock {
        fun now(): Long
    }

    val hasPattern: Boolean get() = store.hasPattern

    /** Epoch millis until which the pattern is not accepted, or `null` when it can be tried. */
    val waitUntil: Long?
        get() {
            val until = store.lockedUntil
            val now = clock.now()
            if (until <= now) return null
            // The clock was moved back by more than the longest wait: the wait starts again from now.
            if (until - now > LONGEST_WAIT_MS) {
                store.lockedUntil = now + waitAfter(store.failures)
                return store.lockedUntil
            }
            return until
        }

    fun tryPattern(pattern: Pattern): PatternTry {
        waitUntil?.let { return PatternTry.MustWait(it) }
        if (!store.hasPattern) return PatternTry.Wrong(triesLeft = 0)
        if (pattern.size < MIN_DOTS) return PatternTry.TooShort
        if (store.matches(pattern)) {
            reset()
            return PatternTry.Right
        }
        val failures = store.failures + 1
        store.failures = failures
        val wait = waitAfter(failures)
        if (wait == 0L) return PatternTry.Wrong(triesLeft = FREE_TRIES - failures)
        val until = clock.now() + wait
        store.lockedUntil = until
        return PatternTry.MustWait(until)
    }

    /** The user got in another way (the fingerprint): the wrong tries are forgotten. */
    fun reset() {
        store.failures = 0
        store.lockedUntil = 0L
    }

    /** @return `false` if the pattern is too short or not a real one; nothing is saved then. */
    fun set(pattern: Pattern): Boolean {
        if (!isValid(pattern)) return false
        store.save(pattern)
        reset()
        return true
    }

    fun remove() {
        store.clear()
        reset()
    }

    companion object {
        const val MIN_DOTS = 4
        const val DOTS = 9

        /** Wrong tries before the first wait. */
        const val FREE_TRIES = 5

        private val LONGEST_WAIT_MS = TimeUnit.MINUTES.toMillis(30)

        /** At least [MIN_DOTS] dots of the grid, none of them twice. */
        fun isValid(pattern: Pattern): Boolean =
            pattern.size >= MIN_DOTS && pattern.all { it in 0 until DOTS } && pattern.toSet().size == pattern.size

        /** How long the pattern waits after this many wrong tries in a row, in millis. */
        fun waitAfter(failures: Int): Long = when {
            failures < FREE_TRIES -> 0L
            failures == FREE_TRIES -> TimeUnit.SECONDS.toMillis(30)
            failures == FREE_TRIES + 1 -> TimeUnit.MINUTES.toMillis(1)
            failures == FREE_TRIES + 2 -> TimeUnit.MINUTES.toMillis(5)
            failures == FREE_TRIES + 3 -> TimeUnit.MINUTES.toMillis(15)
            else -> LONGEST_WAIT_MS
        }
    }
}
