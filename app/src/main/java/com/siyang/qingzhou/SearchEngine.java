package com.siyang.qingzhou;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.util.Locale;

/**
 * Supported search engines. Kept free of Android framework dependencies so the URL rules
 * can be covered by plain JVM unit tests.
 */
public enum SearchEngine {
    BING("bing", R.string.search_engine_bing, "https://www.bing.com/search?q=%s"),
    BAIDU("baidu", R.string.search_engine_baidu, "https://www.baidu.com/s?wd=%s"),
    GOOGLE("google", R.string.search_engine_google, "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("duckduckgo", R.string.search_engine_duckduckgo, "https://duckduckgo.com/?q=%s");

    private final String id;
    private final int labelRes;
    private final String template;

    SearchEngine(String id, int labelRes, String template) {
        this.id = id;
        this.labelRes = labelRes;
        this.template = template;
    }

    public String id() {
        return id;
    }

    public int labelRes() {
        return labelRes;
    }

    public String template() {
        return template;
    }

    /** Query parameter name expected by this engine's search form. */
    public String queryParam() {
        return this == BAIDU ? "wd" : "q";
    }

    /** The action URL used by the local home page search form. */
    public String searchAction() {
        int query = template.indexOf('?');
        return query < 0 ? template : template.substring(0, query);
    }

    public String buildSearchUrl(String query) {
        String q = query == null ? "" : query.trim();
        return String.format(Locale.ROOT, template, encode(q));
    }

    public static SearchEngine fromId(String id) {
        if (id != null) {
            for (SearchEngine engine : values()) {
                if (engine.id.equals(id)) {
                    return engine;
                }
            }
        }
        return BING;
    }

    static String encode(String value) {
        try {
            return URLEncoder.encode(value, "UTF-8").replace("+", "%20");
        } catch (UnsupportedEncodingException e) {
            throw new AssertionError("UTF-8 is always available", e);
        }
    }
}
