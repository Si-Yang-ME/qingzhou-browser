package com.siyang.qingzhou;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class TabStoreTest {

    @Test
    public void roundTripsTabsAndActiveIndex() {
        List<TabStore.Snapshot> tabs = new ArrayList<>();
        tabs.add(new TabStore.Snapshot(UrlUtils.HOME, "主页"));
        tabs.add(new TabStore.Snapshot("https://example.com/搜索?q=轻舟&x=1", "标题 <\"测试\">"));
        String json = TabStore.serialize(tabs, 1);
        TabStore.State state = TabStore.deserialize(json);
        assertEquals(2, state.tabs.size());
        assertEquals(1, state.activeIndex);
        assertEquals(UrlUtils.HOME, state.tabs.get(0).url);
        assertEquals("主页", state.tabs.get(0).title);
        assertEquals("https://example.com/搜索?q=轻舟&x=1", state.tabs.get(1).url);
        assertEquals("标题 <\"测试\">", state.tabs.get(1).title);
    }

    @Test
    public void malformedOrEmptyJsonYieldsEmptyState() {
        TabStore.State empty = TabStore.deserialize(null);
        assertTrue(empty.tabs.isEmpty());
        assertEquals(0, empty.activeIndex);
        assertTrue(TabStore.deserialize("").tabs.isEmpty());
        assertTrue(TabStore.deserialize("{not-json").tabs.isEmpty());
        assertTrue(TabStore.deserialize("{\"tabs\":\"nope\"}").tabs.isEmpty());
    }

    @Test
    public void activeIndexIsClampedAndSkipsInvalidEntries() {
        String json = "{\"active\":99,\"tabs\":[{\"url\":\"\",\"title\":\"x\"},"
                + "{\"url\":\"https://a.example\",\"title\":\"A\"},null]}";
        TabStore.State state = TabStore.deserialize(json);
        assertEquals(1, state.tabs.size());
        assertEquals("https://a.example", state.tabs.get(0).url);
        assertEquals(0, state.activeIndex);
    }

    @Test
    public void serializationLimitsTabCountAndHandlesEmptyList() {
        List<TabStore.Snapshot> many = new ArrayList<>();
        for (int i = 0; i < 30; i++) {
            many.add(new TabStore.Snapshot("https://example.com/" + i, "T" + i));
        }
        TabStore.State state = TabStore.deserialize(TabStore.serialize(many, 25));
        assertEquals(TabStore.MAX_TABS, state.tabs.size());
        assertEquals(TabStore.MAX_TABS - 1, state.activeIndex);
        assertEquals("https://example.com/0", state.tabs.get(0).url);

        TabStore.State empty = TabStore.deserialize(TabStore.serialize(Collections.emptyList(), 5));
        assertTrue(empty.tabs.isEmpty());
        assertEquals(0, empty.activeIndex);
    }

    @Test
    public void nullTitleBecomesEmptyString() {
        TabStore.State state = TabStore.deserialize(
                TabStore.serialize(Collections.singletonList(new TabStore.Snapshot("https://a.example", null)), 0));
        assertEquals("", state.tabs.get(0).title);
    }
}
