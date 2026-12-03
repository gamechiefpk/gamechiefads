package com.gcl.gamechiefads

/**
 * How many full-screen ads were shown in the last hour and the last day (wall clock, kept across app restarts). The random interstitial is skipped
 * when a limit is reached (config `maxAdsPerHour` / `maxAdsPerDay`, Firebase `maxInterstitialsPerHour` / `maxInterstitialsPerDay`). 0 = no limit.
 * Pure logic: the clock and the place where the times are kept are given.
 */
internal class AdCap(private val wall: () -> Long, private val store: Store? = null) {
    interface Store {
        fun load(): List<Long>
        fun save(times: List<Long>)
    }

    private val times = ArrayList<Long>()

    init { store?.let { times.addAll(runCatching { it.load() }.getOrDefault(emptyList())) } }

    @Synchronized
    fun record() {
        val now = wall()
        times.add(now)
        prune(now)
        runCatching { store?.save(times.toList()) }
    }

    @Synchronized
    fun lastHour(): Int = count(HOUR_MS)

    @Synchronized
    fun lastDay(): Int = count(DAY_MS)

    @Synchronized
    fun clear() {
        times.clear()
        runCatching { store?.save(emptyList()) }
    }

    private fun count(windowMs: Long): Int {
        val now = wall()
        return times.count { it in (now - windowMs)..now }
    }

    private fun prune(now: Long) {
        times.removeAll { it < now - DAY_MS || it > now + HOUR_MS } // old ones, and times from the future (the clock was changed)
        if (times.size > MAX_KEPT) times.subList(0, times.size - MAX_KEPT).clear()
    }

    companion object {
        const val HOUR_MS = 3_600_000L
        const val DAY_MS = 24 * HOUR_MS
        private const val MAX_KEPT = 200
    }
}
