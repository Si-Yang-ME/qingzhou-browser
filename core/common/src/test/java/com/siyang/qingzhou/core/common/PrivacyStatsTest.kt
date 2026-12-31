// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 1.3.0: local-only tracker statistics. */
class PrivacyStatsTest {

    @Test
    fun countsAndRanksBlockedHosts() {
        val stats = PrivacyStats(capacity = 2)
        stats.record("https://doubleclick.net/a.js")
        stats.record("https://doubleclick.net/b.js")
        stats.record("https://google-analytics.com/collect")
        stats.record("https://bat.bing.com/action")
        stats.record(null)
        assertEquals(3, stats.distinctHosts())
        val top = stats.topHosts()
        assertEquals(2, top.size)
        assertEquals("doubleclick.net" to 2, top[0])
        stats.clear()
        assertTrue(stats.topHosts().isEmpty())
    }
}
