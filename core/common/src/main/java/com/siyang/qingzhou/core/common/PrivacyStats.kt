// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

/**
 * 1.3.0: local, privacy-preserving tracker statistics. Only host names and counters are
 * kept in memory; nothing ever leaves the device.
 */
class PrivacyStats(private val capacity: Int = 6) {

    private val counts = LinkedHashMap<String, Int>()

    @Synchronized
    fun record(url: String?) {
        val host = UrlSafety.hostOf(url) ?: return
        counts[host] = (counts[host] ?: 0) + 1
    }

    @Synchronized
    fun topHosts(): List<Pair<String, Int>> =
        counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }
            .thenBy { it.key })
            .take(capacity)
            .map { it.key to it.value }

    @Synchronized
    fun distinctHosts(): Int = counts.size

    @Synchronized
    fun clear() = counts.clear()
}
