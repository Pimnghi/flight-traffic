package com.flight.traffic.domain.model

object CachePolicy {
    const val DAYS = 7
    const val MAX_AGE_MS = DAYS * 24L * 60 * 60 * 1000

    fun stale(updatedAt: Long, now: Long = System.currentTimeMillis()) =
        updatedAt <= now - MAX_AGE_MS || updatedAt > now
}

data class CacheStats(val routes: Int, val stops: Int, val stale: Int)

enum class Cleanup { EXPIRED, ALL_UNUSED }
