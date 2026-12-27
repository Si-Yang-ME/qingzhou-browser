package com.siyang.qingzhou;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds the offline "about:home" start page. It contains no scripts and no external assets,
 * so it loads instantly and works without a network connection.
 */
public final class HomePage {

    private static final String[][] QUICK_LINKS = {
            {"必应", "https://www.bing.com"},
            {"百度", "https://www.baidu.com"},
            {"GitHub", "https://github.com"},
            {"知乎", "https://www.zhihu.com"},
            {"哔哩哔哩", "https://www.bilibili.com"},
    };

    private HomePage() {
    }

    public static String build(SearchEngine engine, List<Bookmark> bookmarks, boolean dark) {
        SearchEngine search = engine == null ? SearchEngine.BING : engine;
        StringBuilder quick = new StringBuilder();
        for (String[] link : QUICK_LINKS) {
            quick.append("<a class=\"quick\" href=\"").append(escape(link[1])).append("\">")
                    .append("<span class=\"avatar\">").append(escape(firstChar(link[0]))).append("</span>")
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
                        .append("</span></span></a>");
            }
        }
        String recentSection = recent.length() == 0 ? ""
                : "<section class=\"section\"><div class=\"section-title\">最近书签</div>"
                + "<div class=\"recent-list\">" + recent + "</div></section>";

        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,viewport-fit=cover\">"
                + "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; "
                + "style-src 'unsafe-inline'; img-src data:; form-action https:; base-uri 'none'\">"
                + "<title>轻舟浏览器</title><style>" + css(dark) + "</style></head>"
                + (dark ? "<body class=\"dark\">" : "<body>") + "<main class=\"wrap\">"
                + logo()
                + "<h1>轻舟浏览器</h1><p class=\"tagline\">轻巧、干净，专注浏览本身</p>"
                + "<form class=\"search\" action=\"" + escape(search.searchAction())
                + "\" method=\"get\" accept-charset=\"utf-8\">"
                + "<input type=\"search\" name=\"" + search.queryParam()
                + "\" placeholder=\"搜索网页\" aria-label=\"搜索网页\" "
                + "autocomplete=\"off\" autocapitalize=\"off\" enterkeyhint=\"search\">"
                + "<button type=\"submit\">搜索</button></form>"
                + "<p class=\"hint\">在顶部地址栏输入网址或搜索内容，按回车即可访问</p>"
                + "<section class=\"section\"><div class=\"section-title\">快捷入口</div>"
                + "<div class=\"quick-grid\">" + quick + "</div></section>"
                + recentSection
                + "<footer>本地主页 · " + escape(search.name()) + " 搜索 · 不上传任何浏览数据</footer>"
                + "</main></body></html>";
    }

    private static String logo() {
        return "<div class=\"logo\" aria-hidden=\"true\">"
                + "<svg viewBox=\"0 0 108 108\" width=\"64\" height=\"64\" xmlns=\"http://www.w3.org/2000/svg\">"
                + "<circle cx=\"54\" cy=\"54\" r=\"50\" style=\"fill:var(--logo-bg)\"/>"
                + "<path d=\"M52 31L52 56L34 56Z\" fill=\"#FFFFFF\"/>"
                + "<path d=\"M57 37L57 56L75 56Z\" fill=\"#D6EEFF\"/>"
                + "<path d=\"M29 60L79 60L67 73L41 73Z\" fill=\"#FFFFFF\"/>"
                + "<path d=\"M27 80C34 75 39 85 46 80C53 75 58 85 65 80C72 75 77 85 83 80\" "
                + "fill=\"none\" stroke=\"#9AD7FA\" stroke-width=\"4\" stroke-linecap=\"round\"/>"
                + "</svg></div>";
    }

    private static String css(boolean dark) {
        String light = ":root{--bg:#F7F9FC;--surface:#EDF1F5;--text:#181C1F;--muted:#58636B;"
                + "--primary:#00658F;--on-primary:#FFFFFF;--outline:#C1C7CE;--logo-bg:#00658F;"
                + "--shadow:0 10px 30px rgba(0,52,76,.10);}";
        String night = "body.dark{--bg:#101416;--surface:#1C2023;--text:#DFE3E7;--muted:#AAB4BC;"
                + "--primary:#8ACEF6;--on-primary:#00344C;--outline:#3D454B;--logo-bg:#004C6C;"
                + "--shadow:0 10px 30px rgba(0,0,0,.35);}";
        String base = "*{box-sizing:border-box}html,body{margin:0;padding:0}"
                + "body{background:var(--bg);color:var(--text);"
                + "font-family:-apple-system,BlinkMacSystemFont,'Segoe UI','Noto Sans SC','Microsoft YaHei',sans-serif;"
                + "-webkit-font-smoothing:antialiased;}"
                + ".wrap{max-width:720px;margin:0 auto;padding:44px 20px 32px;text-align:center}"
                + ".logo{display:inline-flex;margin-bottom:10px;filter:drop-shadow(var(--shadow))}"
                + "h1{font-size:28px;line-height:1.2;margin:0;letter-spacing:.02em;font-weight:700}"
                + ".tagline{margin:8px 0 0;color:var(--muted);font-size:14px}"
                + ".search{display:flex;align-items:center;gap:8px;margin:26px auto 0;max-width:600px;"
                + "background:var(--surface);border:1.5px solid var(--outline);border-radius:28px;padding:6px 6px 6px 18px;"
                + "transition:border-color .15s}"
                + ".search:focus-within{border-color:var(--primary)}"
                + ".search input{flex:1;min-width:0;border:0;outline:0;background:transparent;color:var(--text);"
                + "font-size:16px;height:42px;padding:0}"
                + ".search input::placeholder{color:var(--muted)}"
                + ".search button{border:0;border-radius:22px;height:42px;padding:0 20px;background:var(--primary);"
                + "color:var(--on-primary);font-size:15px;font-weight:600;cursor:pointer}"
                + ".hint{margin:10px 0 0;color:var(--muted);font-size:12px}"
                + ".section{margin-top:30px;text-align:left}"
                + ".section-title{font-size:13px;font-weight:700;letter-spacing:.06em;color:var(--primary);"
                + "margin:0 4px 10px}"
                + ".quick-grid{display:grid;grid-template-columns:repeat(auto-fit,minmax(104px,1fr));gap:10px}"
                + ".quick{display:flex;align-items:center;gap:10px;padding:12px;border-radius:16px;background:var(--surface);"
                + "color:var(--text);text-decoration:none;border:1px solid transparent}"
                + ".quick:active{border-color:var(--primary)}"
                + ".avatar{flex:none;width:32px;height:32px;border-radius:11px;background:var(--primary);color:var(--on-primary);"
                + "display:flex;align-items:center;justify-content:center;font-weight:700;font-size:14px}"
                + ".quick-name{font-size:14px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}"
                + ".recent-list{display:grid;gap:8px}"
                + ".recent{display:flex;align-items:center;gap:12px;padding:12px 14px;border-radius:14px;background:var(--surface);"
                + "text-decoration:none;color:var(--text)}"
                + ".recent-dot{flex:none;width:9px;height:9px;border-radius:50%;background:var(--primary)}"
                + ".recent-text{min-width:0;display:flex;flex-direction:column;gap:2px}"
                + ".recent-title{font-size:14px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis}"
                + ".recent-url{font-size:12px;color:var(--muted);white-space:nowrap;overflow:hidden;text-overflow:ellipsis}"
                + "footer{margin-top:36px;color:var(--muted);font-size:12px;line-height:1.6}"
                + "@media (max-width:420px){.wrap{padding:24px 14px 24px}h1{font-size:24px}"
                + ".search{margin-top:18px;padding-left:14px}.search button{padding:0 16px}"
                + ".section{margin-top:22px}.quick{padding:10px;gap:8px}.quick-grid{grid-template-columns:repeat(2,1fr)}}"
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
