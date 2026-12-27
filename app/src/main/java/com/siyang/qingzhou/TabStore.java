package com.siyang.qingzhou;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Serializes the open tab list so it survives process death. Pure JSON logic, no Android imports.
 */
public final class TabStore {

    public static final int MAX_TABS = 12;
    private static final int FORMAT_VERSION = 1;

    private TabStore() {
    }

    public static final class Snapshot {
        public final String url;
        public final String title;

        public Snapshot(String url, String title) {
            this.url = url == null ? "" : url;
            this.title = title == null ? "" : title;
        }
    }

    public static final class State {
        public final List<Snapshot> tabs;
        public final int activeIndex;

        public State(List<Snapshot> tabs, int activeIndex) {
            this.tabs = Collections.unmodifiableList(new ArrayList<>(tabs));
            this.activeIndex = activeIndex;
        }
    }

    public static String serialize(List<Snapshot> tabs, int activeIndex) {
        JSONObject root = new JSONObject();
        JSONArray array = new JSONArray();
        try {
            root.put("version", FORMAT_VERSION);
            int limit = Math.min(tabs.size(), MAX_TABS);
            for (int i = 0; i < limit; i++) {
                Snapshot snapshot = tabs.get(i);
                if (snapshot == null || snapshot.url.trim().isEmpty()) {
                    continue;
                }
                JSONObject item = new JSONObject();
                item.put("url", snapshot.url);
                item.put("title", snapshot.title);
                array.put(item);
            }
            root.put("tabs", array);
            root.put("active", Math.max(0, Math.min(activeIndex, array.length() - 1)));
            return root.toString();
        } catch (JSONException e) {
            return "";
        }
    }

    public static State deserialize(String json) {
        List<Snapshot> tabs = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) {
            return new State(tabs, 0);
        }
        try {
            JSONObject root = new JSONObject(json);
            JSONArray array = root.optJSONArray("tabs");
            if (array != null) {
                for (int i = 0; i < array.length() && tabs.size() < MAX_TABS; i++) {
                    JSONObject item = array.optJSONObject(i);
                    if (item == null) {
                        continue;
                    }
                    String url = item.optString("url", "").trim();
                    if (url.isEmpty()) {
                        continue;
                    }
                    tabs.add(new Snapshot(url, item.optString("title", "")));
                }
            }
            int active = root.optInt("active", 0);
            if (tabs.isEmpty()) {
                active = 0;
            } else {
                active = Math.max(0, Math.min(active, tabs.size() - 1));
            }
            return new State(tabs, active);
        } catch (JSONException e) {
            return new State(tabs, 0);
        }
    }
}
