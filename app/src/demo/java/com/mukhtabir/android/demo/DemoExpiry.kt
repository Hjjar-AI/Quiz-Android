package com.mukhtabir.android.demo

import java.time.LocalDate
import java.time.ZoneOffset

internal object DemoExpiry {
    // Update the last usable day when preparing a new demo release.
    val lastDay: LocalDate = LocalDate.of(2027, 1, 19)

    // Use the same Damascus cutoff even on devices with older time-zone rules.
    private val cutoffMillis = lastDay.plusDays(1).atStartOfDay()
        .toInstant(ZoneOffset.ofHours(3)).toEpochMilli()

    fun millisRemaining(nowMillis: Long = System.currentTimeMillis()): Long = cutoffMillis - nowMillis

    fun hasExpired(nowMillis: Long = System.currentTimeMillis()): Boolean = millisRemaining(nowMillis) <= 0L
}
