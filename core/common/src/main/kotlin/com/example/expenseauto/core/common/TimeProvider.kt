package com.example.expenseauto.core.common

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Interface abstracting clock and time zone access so temporal calculations
 * (e.g. month boundaries, deduplication windows, reminder cooldowns) can be tested deterministically.
 */
interface TimeProvider {
    fun nowMillis(): Long
    fun nowInstant(): Instant
    fun currentZoneId(): ZoneId
}

class SystemTimeProvider(
    private val clock: Clock = Clock.systemDefaultZone()
) : TimeProvider {
    override fun nowMillis(): Long = clock.millis()
    override fun nowInstant(): Instant = clock.instant()
    override fun currentZoneId(): ZoneId = clock.zone
}
