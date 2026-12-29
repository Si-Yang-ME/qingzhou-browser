package com.siyang.qingzhou;

import java.util.List;
import java.util.Locale;

/**
 * Builds the offline "about:home" start page in an iOS Safari-inspired style.
 * It contains no scripts and no external assets, so it loads instantly and works offline.
 */
public final class HomePage {

    private static final String[][] QUICK_LINKS = {
            {"必应", "https://www.bing.com", "#007AFF"},
            {"百度", "https://www.baidu.com", "#3264E8"},
            {"GitHub", "https://github.com", "#3C3C43"},
            {"知乎", "https://www.zhihu.com", "#0A84FF"},
            {"哔哩哔哩", "https://www.bilibili.com", "#FF6B9D"},
            {"维基百科", "https://zh.wikipedia.org", "#636366"},
            {"MDN", "https://developer.mozilla.org", "#5E5CE6"},
            {"滤镜", "qingzhou://privacy", "#34C759"}
    };

    private HomePage() {
    }

    public static String build(SearchEngine engine, List<Bookmark> bookmarks, boolean dark) {
        return build(engine, bookmarks, dark, 0L, 0L, 0);
    }

    public static String build(SearchEngine engine, List<Bookmark> bookmarks, boolean dark,
                               long blockedCount, long httpsUpgrades, int readingCount) {
        SearchEngine search = engine == null ? SearchEngine.BING : engine;
        StringBuilder quick = new StringBuilder();
        for (String[] link : QUICK_LINKS) {
            quick.append("<a class=\"quick\" href=\"").append(escape(link[1])).append("\">")
                    .append("<span class=\"avatar\" style=\"background:")
                    .append(escape(link[2])).append("\">")
                    .append(escape(firstChar(link[0]))).append("</span>")
                    .append("<span class=\"quick-name\">").append(escape(link[0])).append("</span></a>");
        }

        StringBuilder recent = new StringBuilder();
        if (bookmarks != null) {
            for (Bookmark bookmark : bookmarks) {
                if (bookmark == null || !UrlUtils.isWebUrl(bookmark.url)) {
                    continue;
                }
                String title = bookmark.title.trim().isEmpty()
                        ? UrlUtils.fallbackTitle(bookmark.url) : bookmark.title;
                recent.append("<a class=\"recent\" href=\"").append(escape(bookmark.url)).append("\">")
                        .append("<span class=\"recent-dot\"></span>")
                        .append("<span class=\"recent-text\"><span class=\"recent-title\">")
                        .append(escape(title)).append("</span><span class=\"recent-url\">")
                        .append(escape(UrlUtils.prettyUrl(bookmark.url)))
                        .append("</span></span><span class=\"recent-arrow\">›</span></a>");
            }
        }
        String recentSection = recent.length() == 0 ? ""
                : "<section class=\"section\"><div class=\"section-title\">最近书签</div>"
                + "<div class=\"recent-list\">" + recent + "</div></section>";

        String privacyCard = "<a class=\"privacy\" href=\"qingzhou://privacy\">"
                + "<span class=\"privacy-icon\">" + shieldSvg() + "</span>"
                + "<span class=\"privacy-copy\"><span class=\"privacy-title\">隐私报告</span>"
                + "<span class=\"privacy-desc\">已拦截 "
                + blockedCount + " 次追踪 · " + httpsUpgrades + " 次 HTTPS 升级</span></span>"
                + "<span class=\"recent-arrow\">›</span></a>";

        String readingCard = "<a class=\"privacy\" href=\"qingzhou://read_later\">"
                + "<span class=\"privacy-icon\" style=\"background:#E5F1FF\">" + bookSvg() + "</span>"
                + "<span class=\"privacy-copy\"><span class=\"privacy-title\">稍后阅读</span>"
                + "<span class=\"privacy-desc\">" + readingCount + " 篇已保存的网页</span></span>"
                + "<span class=\"recent-arrow\">›</span></a>";

        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,viewport-fit=cover\">"
                + "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; "
                + "style-src 'unsafe-inline'; img-src data:; form-action https:; base-uri 'none'\">"
                + "<title>轻舟浏览器</title><style>" + css(dark) + "</style></head>"
                + (dark ? "<body class=\"dark\">" : "<body>") + "<main class=\"wrap\">"
                + "<div class=\"eyebrow\">QINGZHOU BROWSER</div>"
                + "<h1>轻舟</h1><p class=\"tagline\">轻巧、干净，专注浏览本身</p>"
                + "<form class=\"search\" action=\"" + escape(search.searchAction())
                + "\" method=\"get\" accept-charset=\"utf-8\">"
                + "<span class=\"search-icon\">" + searchSvg() + "</span>"
                + "<input type=\"search\" name=\"" + search.queryParam()
                + "\" placeholder=\"搜索或输入网址\" aria-label=\"搜索网页\" "
                + "autocomplete=\"off\" autocapitalize=\"off\" enterkeyhint=\"search\">"
                + "<button type=\"submit\">搜索</button></form>"
                + "<section class=\"section\"><div class=\"section-title\">收藏夹</div>"
                + "<div class=\"quick-grid\">" + quick + "</div></section>"
                + "<section class=\"section\"><div class=\"cards\">" + privacyCard + readingCard
                + "</div></section>"
                + recentSection
                + "<footer>本地起始页 · 无脚本 · " + escape(search.name())
                + " 搜索 · 不上传任何浏览数据</footer>"
                + "</main></body></html>";
    }

    private static String searchSvg() {
        return "<svg viewBox=\"0 0 24 24\" width=\"16\" height=\"16\" fill=\"none\" "
                + "stroke=\"currentColor\" stroke-width=\"2.2\" stroke-linecap=\"round\">"
                + "<circle cx=\"11\" cy=\"11\" r=\"7\"/><path d=\"M20 20l-4-4\"/></svg>";
    }

    private static String shieldSvg() {
        return "<svg viewBox=\"0 0 24 24\" width=\"20\" height=\"20\" fill=\"#FFFFFF\">"
                + "<path d=\"M12 2L4 5v6c0 5 3.4 9.7 8 11 4.6-1.3 8-6 8-11V5z\"/></svg>";
    }

    private static String bookSvg() {
        return "<svg viewBox=\"0 0 24 24\" width=\"20\" height=\"20\" fill=\"#007AFF\">"
                + "<path d=\"M12 5.5C10 4 7 3.5 3 4v14c4-.5 7 0 9 1.5 2-1.5 5-2 9-1.5V4c-4-.5-7 0-9 1.5z\"/></svg>";
    }

    private static String css(boolean dark) {
        String light = ":root{--bg:#F2F2F7;--card:#FFFFFF;--text:#000000;--muted:#6C6C70;"
                + "--primary:#007AFF;--on-primary:#FFFFFF;--outline:#E5E5EA;--field:#E9E9EE;"
                + "--shadow:0 2px 12px rgba(0,0,0,.04);}";
        String night = "body.dark{--bg:#000000;--card:#1C1C1E;--text:#FFFFFF;--muted:#98989D;"
                + "--primary:#0A84FF;--on-primary:#FFFFFF;--outline:#38383A;--field:#2C2C2E;"
                + "--shadow:none;}";
        String base = "*{box-sizing:border-box}html,body{margin:0;padding:0}"
                + "body{background:var(--bg);color:var(--text);"
                + "font-family:-apple-system,BlinkMacSystemFont,'SF Pro Text','Segoe UI','Noto Sans SC',"
                + "'PingFang SC','Microsoft YaHei',sans-serif;-webkit-font-smoothing:antialiased;}"
                + ".wrap{max-width:760px;margin:0 auto;padding:40px 20px 36px}"
                + ".eyebrow{font-size:11px;font-weight:700;letter-spacing:.14em;color:var(--primary);"
                + "margin-bottom:6px}"
                + "h1{font-size:38px;line-height:1.1;margin:0;letter-spacing:-.02em;font-weight:700}"
                + ".tagline{margin:8px 0 0;color:var(--muted);font-size:15px}"
                + ".search{display:flex;align-items:center;gap:8px;margin:24px 0 0;height:48px;"
                + "background:var(--field);border-radius:14px;padding:4px 4px 4px 14px}"
                + ".search-icon{display:flex;color:var(--muted);flex:none}"
                + ".search input{flex:1;min-width:0;border:0;outline:0;background:transparent;color:var(--text);"
                + "font-size:16px;height:40px;padding:0}"
                + ".search input::placeholder{color:var(--muted)}"
                + ".search button{border:0;border-radius:11px;height:40px;padding:0 18px;background:var(--primary);"
                + "color:var(--on-primary);font-size:15px;font-weight:600;cursor:pointer}"
                + ".section{margin-top:28px}"
                + ".section-title{font-size:13px;font-weight:600;color:var(--muted);margin:0 4px 10px}"
                + ".quick-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:12px}"
                + ".quick{display:flex;flex-direction:column;align-items:center;gap:7px;padding:10px 4px;"
                + "border-radius:14px;background:var(--card);color:var(--text);text-decoration:none;"
                + "box-shadow:var(--shadow)}"
                + ".quick:active{opacity:.7}"
                + ".avatar{width:46px;height:46px;border-radius:14px;color:#FFFFFF;"
                + "display:flex;align-items:center;justify-content:center;font-weight:700;font-size:18px}"
                + ".quick-name{font-size:12px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;"
                + "max-width:100%}"
                + ".cards{display:grid;gap:10px}"
                + ".privacy{display:flex;align-items:center;gap:13px;padding:14px 16px;border-radius:14px;"
                + "background:var(--card);text-decoration:none;color:var(--text);box-shadow:var(--shadow)}"
                + ".privacy-icon{flex:none;width:38px;height:38px;border-radius:11px;background:#34C759;"
                + "display:flex;align-items:center;justify-content:center}"
                + ".privacy-copy{display:flex;flex-direction:column;gap:3px;min-width:0;flex:1}"
                + ".privacy-title{font-size:15px;font-weight:600}"
                + ".privacy-desc{font-size:12px;color:var(--muted)}"
                + ".recent-list{display:grid;gap:8px}"
                + ".recent{display:flex;align-items:center;gap:12px;padding:12px 14px;border-radius:14px;"
                + "background:var(--card);text-decoration:none;color:var(--text);box-shadow:var(--shadow)}"
                + ".recent-dot{flex:none;width:8px;height:8px;border-radius:50%;background:var(--primary)}"
                + ".recent-text{min-width:0;flex:1;display:flex;flex-direction:column;gap:2px}"
                + ".recent-title{font-size:14px;font-weight:500;white-space:nowrap;overflow:hidden;"
                + "text-overflow:ellipsis}"
                + ".recent-url{font-size:12px;color:var(--muted);white-space:nowrap;overflow:hidden;"
                + "text-overflow:ellipsis}"
                + ".recent-arrow{font-size:22px;color:var(--outline);line-height:1}"
                + "footer{margin-top:34px;color:var(--muted);font-size:12px;line-height:1.6;text-align:center}"
                + "@media (max-width:420px){.wrap{padding:24px 14px 28px}h1{font-size:32px}"
                + ".search{margin-top:18px}.quick-grid{gap:8px}.avatar{width:42px;height:42px}}"
                + "@media (prefers-reduced-motion:reduce){*{transition:none!important}}";
        return light + (dark ? night : "") + base;
    }

    static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length() + 16);
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '&':
                    out.append("&amp;");
                    break;
                case '<':
                    out.append("&lt;");
                    break;
                case '>':
                    out.append("&gt;");
                    break;
                case '"':
                    out.append("&quot;");
                    break;
                case '\'':
                    out.append("&#39;");
                    break;
                default:
                    out.append(c);
            }
        }
        return out.toString();
    }

    private static String firstChar(String value) {
        if (value == null || value.isEmpty()) {
            return "?";
        }
        return new String(Character.toChars(value.codePointAt(0))).toUpperCase(Locale.ROOT);
    }
}
