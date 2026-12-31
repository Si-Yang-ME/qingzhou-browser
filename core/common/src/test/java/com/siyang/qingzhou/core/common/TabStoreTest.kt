// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TabStoreTest {

    @Test
    fun roundTripsTabsAndActiveIndex() {
        val tabs = listOf(
            TabStore.Snapshot(UrlUtils.HOME, "主页"),
            TabStore.Snapshot("https://example.com/搜索?q=轻舟&x=1", "标题 <\"测试\">")
        )
        val state = TabStore.deserialize(TabStore.serialize(tabs, 1))
        assertEquals(2, state.tabs.size)
        assertEquals(1, state.activeIndex)
        assertEquals(UrlUtils.HOME, state.tabs[0].url)
        assertEquals("主页", state.tabs[0].title)
        assertEquals("https://example.com/搜索?q=轻舟&x=1", state.tabs[1].url)
        assertEquals("标题 <\"测试\">", state.tabs[1].title)
    }

    @Test
    fun malformedOrEmptyJsonYieldsEmptyState() {
        assertTrue(TabStore.deserialize(null).tabs.isEmpty())
        assertEquals(0, TabStore.deserialize(null).activeIndex)
        assertTrue(TabStore.deserialize("").tabs.isEmpty())
        assertTrue(TabStore.deserialize("{not-json").tabs.isEmpty())
        assertTrue(TabStore.deserialize("{\"tabs\":\"nope\"}").tabs.isEmpty())
    }

    @Test
    fun activeIndexIsClampedAndSkipsInvalidEntries() {
        val json = "{\"active\":99,\"tabs\":[{\"url\":\"\",\"title\":\"x\"}," +
            "{\"url\":\"https://a.example\",\"title\":\"A\"},null]}"
        val state = TabStore.deserialize(json)
        assertEquals(1, state.tabs.size)
        assertEquals("https://a.example", state.tabs[0].url)
        assertEquals(0, state.activeIndex)
    }

    @Test
    fun serializationLimitsTabCountAndHandlesEmptyList() {
        val many = (0 until 30).map { TabStore.Snapshot("https://example.com/$it", "T$it") }
        val state = TabStore.deserialize(TabStore.serialize(many, 25))
        assertEquals(TabStore.MAX_TABS, state.tabs.size)
        assertEquals(TabStore.MAX_TABS - 1, state.activeIndex)
        assertEquals("https://example.com/0", state.tabs[0].url)

        val empty = TabStore.deserialize(TabStore.serialize(emptyList(), 5))
        assertTrue(empty.tabs.isEmpty())
        assertEquals(0, empty.activeIndex)
    }

    @Test
    fun nullTitleBecomesEmptyString() {
        val state = TabStore.deserialize(
            TabStore.serialize(listOf(TabStore.Snapshot("https://a.example", "")), 0)
        )
        assertEquals("", state.tabs[0].title)
    }
}
