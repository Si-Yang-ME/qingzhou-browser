// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import com.siyang.qingzhou.core.common.model.Bookmark
import java.util.Locale

/**
 * Builds the offline "about:home" start page in a unified 1.4.0 iOS style:
 * greeting + live clock, glass search capsule, four frequent sites and a
 * "Today at a Glance" privacy card. No scripts or external assets, so it
 * loads instantly offline and stays under a strict CSP.
 */
object HomePage {

    private val QUICK_LINKS = arrayOf(
        arrayOf("Apple", "https://www.apple.com", "rgba(10,132,255,0.92)"),
        arrayOf("GitHub", "https://github.com", "rgba(88,96,110,0.88)"),
        arrayOf("Wikipedia", "https://zh.wikipedia.org", "rgba(90,170,175,0.86)"),
        arrayOf("阅读器", "qingzhou://reader", "rgba(255,159,10,0.88)")
    )

    @JvmStatic
    @JvmOverloads
    fun build(
        engine: SearchEngine?,
        bookmarks: List<Bookmark?>?,
        dark: Boolean,
        blockedCount: Long = 0L,
        httpsUpgrades: Long = 0L,
        readingCount: Int = 0,
        timeText: String = "09:41",
        greeting: String = "上午好"
    ): String {
        val search = engine ?: SearchEngine.BING
        val quick = StringBuilder()
        for (link in QUICK_LINKS) {
            quick.append("<a class=\"quick\" href=\"").append(escape(link[1])).append("\">")
                .append("<span class=\"avatar\" style=\"background:")
                .append(escape(link[2])).append("\">")
                .append(escape(firstChar(link[0]))).append("</span>")
                .append("<span class=\"quick-name\">").append(escape(link[0])).append("</span></a>")
        }

        val recent = StringBuilder()
        bookmarks?.let { list ->
            for (bookmark in list) {
                if (bookmark == null || !UrlUtils.isWebUrl(bookmark.url)) continue
                val title = if (bookmark.title.trim().isEmpty())
                    UrlUtils.fallbackTitle(bookmark.url) else bookmark.title
                recent.append("<a class=\"recent\" href=\"").append(escape(bookmark.url)).append("\">")
                    .append("<span class=\"recent-dot\"></span>")
                    .append("<span class=\"recent-text\"><span class=\"recent-title\">")
                    .append(escape(title)).append("</span><span class=\"recent-url\">")
                    .append(escape(UrlUtils.prettyUrl(bookmark.url)))
                    .append("</span></span><span class=\"recent-arrow\">›</span></a>")
            }
        }
        val recentSection = if (recent.isEmpty()) "" else
            "<section class=\"section\"><div class=\"section-title\">最近书签</div>" +
                "<div class=\"recent-list\">$recent</div></section>"

        val todayCard = "<a class=\"today\" href=\"qingzhou://privacy\">" +
            "<div class=\"today-title\">今日一览</div>" +
            "<div class=\"today-desc\">你的隐私由你决定。已为你拦下 $blockedCount 次追踪请求，" +
            "所有统计只留在本机，可随时查看或清除。</div>" +
            "</a>"

        val privacyCard = "<a class=\"privacy\" href=\"qingzhou://privacy\">" +
            "<span class=\"privacy-icon\">${shieldSvg()}</span>" +
            "<span class=\"privacy-copy\"><span class=\"privacy-title\">隐私报告</span>" +
            "<span class=\"privacy-desc\">已拦下 $blockedCount 次追踪 · $httpsUpgrades 次自动升级为 HTTPS</span></span>" +
            "<span class=\"recent-arrow\">›</span></a>"

        val readingCard = "<a class=\"privacy\" href=\"qingzhou://read_later\">" +
            "<span class=\"privacy-icon reading-icon\">${bookSvg()}</span>" +
            "<span class=\"privacy-copy\"><span class=\"privacy-title\">稍后阅读</span>" +
            "<span class=\"privacy-desc\">$readingCount 篇已保存的网页，随时接着看</span></span>" +
            "<span class=\"recent-arrow\">›</span></a>"

        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">" +
            "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,viewport-fit=cover\">" +
            "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; " +
            "style-src 'unsafe-inline'; img-src data:; form-action https:; base-uri 'none'\">" +
            "<title>轻舟浏览器</title><style>${css(dark)}</style></head>" +
            (if (dark) "<body class=\"dark\">" else "<body>") + "<main class=\"wrap\">" +
            "<section class=\"hero\">" +
            "<div class=\"greeting\">${escape(greeting)}</div>" +
            "<div class=\"clock\">${escape(timeText)}</div></section>" +
            "<form class=\"search\" action=\"${escape(search.searchAction())}\" " +
            "method=\"get\" accept-charset=\"utf-8\">" +
            "<span class=\"search-icon\">${searchSvg()}</span>" +
            "<input type=\"search\" name=\"${search.queryParam()}\" " +
            "placeholder=\"搜索或输入网址\" aria-label=\"搜索网页\" " +
            "autocomplete=\"off\" autocapitalize=\"off\" enterkeyhint=\"search\">" +
            "<button type=\"submit\" aria-label=\"搜索\">›</button></form>" +
            "<section class=\"section\"><div class=\"section-title\">常访站点</div>" +
            "<div class=\"quick-grid\">$quick</div></section>" +
            "<section class=\"section\"><div class=\"cards\">$todayCard$privacyCard$readingCard" +
            "</div></section>" +
            recentSection +
            "<footer>本地起始页 · ${escape(search.name)} 搜索 · 不上传浏览数据<br>" +
            "在「设置」中可管理隐私同意、导出或删除个人资料</footer>" +
            "</main></body></html>"
    }

    private fun searchSvg(): String =
        "<svg viewBox=\"0 0 24 24\" width=\"19\" height=\"19\" fill=\"none\" " +
            "stroke=\"currentColor\" stroke-width=\"2\" stroke-linecap=\"round\">" +
            "<circle cx=\"11\" cy=\"11\" r=\"7\"/><path d=\"M20 20l-4-4\"/></svg>"

    private fun shieldSvg(): String =
        "<svg viewBox=\"0 0 24 24\" width=\"20\" height=\"20\" fill=\"#FFFFFF\">" +
            "<path d=\"M12 2L4 5v6c0 5 3.4 9.7 8 11 4.6-1.3 8-6 8-11V5z\"/></svg>"

    private fun bookSvg(): String =
        "<svg viewBox=\"0 0 24 24\" width=\"20\" height=\"20\" fill=\"currentColor\">" +
            "<path d=\"M12 5.5C10 4 7 3.5 3 4v14c4-.5 7 0 9 1.5 2-1.5 5-2 9-1.5V4c-4-.5-7 0-9 1.5z\"/></svg>"

    private fun css(dark: Boolean): String {
        // All colours use rgba() / 6-digit hex: 8-digit hex is misparsed by some
        // WebView builds (e.g. #40FFFFFF became bright cyan #40FFFF).
        val light = ":root{--card:rgba(255,255,255,0.76);--text:#1C1C1E;--muted:#6C6C70;" +
            "--primary:#007AFF;--outline:rgba(28,72,128,0.10);--arrow:rgba(60,90,130,0.38);" +
            "--field:rgba(255,255,255,0.84);--green:#34C759;--reading-bg:#E5F1FF;--reading-fg:#007AFF;" +
            "--avatar-border:rgba(255,255,255,0.45);--shadow:0 2px 10px rgba(20,45,80,0.04);" +
            "color-scheme:light}"
        val night = "body.dark{--card:rgba(255,255,255,0.065);--text:#F5F7FA;--muted:#A8B3C4;" +
            "--primary:#0A84FF;--outline:rgba(255,255,255,0.12);--arrow:rgba(255,255,255,0.34);" +
            "--field:rgba(255,255,255,0.075);--green:#30D158;--reading-bg:rgba(10,132,255,0.22);" +
            "--reading-fg:#64B5FF;--avatar-border:rgba(255,255,255,0.16);--shadow:none;" +
            "color-scheme:dark}"
        val motion = "@keyframes qz-rise{from{opacity:0;transform:translateY(8px)}" +
            "to{opacity:1;transform:none}}" +
            ".quick,.privacy,.recent,.today{animation:qz-rise .28s cubic-bezier(.2,.85,.25,1) both}" +
            ".quick,.privacy,.recent,.today,.search button{transition:transform .16s ease,opacity .16s ease}" +
            ".quick:active,.privacy:active,.recent:active,.today:active{transform:scale(.985);opacity:.85}" +
            ".search button:active{transform:scale(.94);opacity:.8}"
        val base = "*{box-sizing:border-box}html,body{margin:0;padding:0;min-height:100%}" +
            "body{color:var(--text);background:linear-gradient(315deg,#DCEBFA 0%,#EAF3FC 50%,#CDE0F5 100%);" +
            "font-family:-apple-system,BlinkMacSystemFont,'SF Pro Text','Segoe UI','Noto Sans SC'," +
            "'PingFang SC','Microsoft YaHei',sans-serif;-webkit-font-smoothing:antialiased;}" +
            "body.dark{background:linear-gradient(315deg,#0D1626 0%,#111D30 50%,#080D18 100%)}" +
            ".wrap{max-width:720px;margin:0 auto;padding:22px 20px 40px}" +
            ".hero{text-align:center;margin:10px 0 26px}" +
            ".greeting{font-size:14px;color:var(--muted);letter-spacing:.02em}" +
            ".clock{font-size:60px;line-height:1.12;font-weight:300;letter-spacing:-.025em;" +
            "margin-top:6px;font-variant-numeric:tabular-nums;color:var(--text)}" +
            ".search{display:flex;align-items:center;gap:8px;margin:0;height:54px;" +
            "background:var(--field);border:1px solid var(--outline);border-radius:27px;" +
            "padding:4px 5px 4px 18px;box-shadow:var(--shadow)}" +
            ".search-icon{display:flex;color:var(--muted);flex:none}" +
            ".search input{flex:1;min-width:0;border:0;outline:0;background:transparent;color:var(--text);" +
            "font-size:16px;height:44px;padding:0}" +
            ".search input::placeholder{color:var(--muted)}" +
            ".search button{border:0;border-radius:22px;height:44px;width:44px;background:transparent;" +
            "color:var(--muted);font-size:24px;line-height:1;cursor:pointer}" +
            ".section{margin-top:28px}" +
            ".section-title{font-size:13px;font-weight:600;color:var(--muted);margin:0 4px 14px;text-align:center}" +
            ".quick-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:10px}" +
            ".quick{display:flex;flex-direction:column;align-items:center;gap:9px;padding:6px 2px;" +
            "color:var(--text);text-decoration:none;-webkit-tap-highlight-color:transparent}" +
            ".avatar{width:56px;height:56px;border-radius:16px;color:#FFFFFF;" +
            "display:flex;align-items:center;justify-content:center;font-weight:600;font-size:23px;" +
            "border:1px solid var(--avatar-border);box-shadow:0 4px 14px rgba(0,0,0,.08)}" +
            ".quick-name{font-size:12px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;max-width:100%}" +
            ".cards{display:grid;gap:10px}" +
            ".today{display:block;padding:22px 20px;border-radius:20px;background:var(--card);" +
            "border:1px solid var(--outline);text-align:center;text-decoration:none;color:var(--text);" +
            "box-shadow:var(--shadow);-webkit-tap-highlight-color:transparent}" +
            ".today-title{font-size:16px;font-weight:600;margin-bottom:8px}" +
            ".today-desc{font-size:13px;color:var(--muted);line-height:1.6}" +
            ".privacy{display:flex;align-items:center;gap:13px;padding:14px 16px;border-radius:18px;" +
            "background:var(--card);text-decoration:none;color:var(--text);box-shadow:var(--shadow);" +
            "border:1px solid var(--outline);-webkit-tap-highlight-color:transparent}" +
            ".privacy-icon{flex:none;width:38px;height:38px;border-radius:11px;background:var(--green);" +
            "display:flex;align-items:center;justify-content:center}" +
            ".reading-icon{background:var(--reading-bg);color:var(--reading-fg)}" +
            "input,button,textarea,select{color-scheme:light}" +
            "body.dark input,body.dark button,body.dark textarea,body.dark select{color-scheme:dark}" +
            ".privacy-copy{display:flex;flex-direction:column;gap:3px;min-width:0;flex:1}" +
            ".privacy-title{font-size:15px;font-weight:600}" +
            ".privacy-desc{font-size:12px;color:var(--muted)}" +
            ".recent-list{display:grid;gap:8px}" +
            ".recent{display:flex;align-items:center;gap:12px;padding:12px 14px;border-radius:16px;" +
            "background:var(--card);text-decoration:none;color:var(--text);box-shadow:var(--shadow);" +
            "border:1px solid var(--outline);-webkit-tap-highlight-color:transparent}" +
            ".recent-dot{flex:none;width:7px;height:7px;border-radius:50%;background:var(--primary)}" +
            ".recent-text{min-width:0;flex:1;display:flex;flex-direction:column;gap:2px}" +
            ".recent-title{font-size:14px;font-weight:500;white-space:nowrap;overflow:hidden;" +
            "text-overflow:ellipsis}" +
            ".recent-url{font-size:12px;color:var(--muted);white-space:nowrap;overflow:hidden;" +
            "text-overflow:ellipsis}" +
            ".recent-arrow{font-size:20px;color:var(--arrow);line-height:1}" +
            "footer{margin-top:30px;color:var(--muted);font-size:12px;line-height:1.6;text-align:center}" +
            "@media (max-width:420px){.wrap{padding:18px 14px 32px}.clock{font-size:54px}" +
            ".quick-grid{gap:8px}.avatar{width:52px;height:52px;font-size:21px}}" +
            "@media (prefers-reduced-motion:reduce){*{animation:none!important;transition:none!important}}"
        return light + (if (dark) night else "") + base + motion
    }

    @JvmStatic
    fun escape(value: String?): String {
        if (value == null) return ""
        val out = StringBuilder(value.length + 16)
        for (c in value) {
            when (c) {
                '&' -> out.append("&amp;")
                '<' -> out.append("&lt;")
                '>' -> out.append("&gt;")
                '"' -> out.append("&quot;")
                '\'' -> out.append("&#39;")
                else -> out.append(c)
            }
        }
        return out.toString()
    }

    private fun firstChar(value: String?): String {
        if (value.isNullOrEmpty()) return "?"
        return String(Character.toChars(value.codePointAt(0))).uppercase(Locale.ROOT)
    }
}
