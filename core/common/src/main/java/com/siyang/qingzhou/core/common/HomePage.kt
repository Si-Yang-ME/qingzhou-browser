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
        arrayOf("Apple", "https://www.apple.com", "#007AFF"),
        arrayOf("GitHub", "https://github.com", "#3C3C43"),
        arrayOf("Wikipedia", "https://zh.wikipedia.org", "#5AC8C8"),
        arrayOf("阅读器", "qingzhou://reader", "#FF9500")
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
            "<div class=\"today-desc\">隐私优先，每次连接都由你决定。已拦截 $blockedCount 个追踪请求 · 无痕模式可用</div>" +
            "</a>"

        val privacyCard = "<a class=\"privacy\" href=\"qingzhou://privacy\">" +
            "<span class=\"privacy-icon\">${shieldSvg()}</span>" +
            "<span class=\"privacy-copy\"><span class=\"privacy-title\">隐私报告</span>" +
            "<span class=\"privacy-desc\">已拦截 $blockedCount 次追踪 · $httpsUpgrades 次 HTTPS 升级</span></span>" +
            "<span class=\"recent-arrow\">›</span></a>"

        val readingCard = "<a class=\"privacy\" href=\"qingzhou://read_later\">" +
            "<span class=\"privacy-icon reading-icon\">${bookSvg()}</span>" +
            "<span class=\"privacy-copy\"><span class=\"privacy-title\">稍后阅读</span>" +
            "<span class=\"privacy-desc\">$readingCount 篇已保存的网页</span></span>" +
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
            "<footer>本地起始页 · 无脚本 · ${escape(search.name)} 搜索 · 不上传任何浏览数据</footer>" +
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
        val light = ":root{--bg:#F2F2F7;--card:#FFFFFFD9;--text:#000000;--muted:#6C6C70;" +
            "--primary:#007AFF;--on-primary:#FFFFFF;--outline:#FFFFFFCC;--arrow:#B7CDE6;" +
            "--field:#FFFFFFEB;--green:#34C759;--reading-bg:#E5F1FF;--reading-fg:#007AFF;" +
            "--shadow:0 2px 12px rgba(0,0,0,.04);color-scheme:light}"
        val night = "body.dark{--bg:#000000;--card:#1C263ACC;--text:#FFFFFF;--muted:#98989D;" +
            "--primary:#0A84FF;--on-primary:#FFFFFF;--outline:#40FFFFFF;--arrow:#5C6B80;" +
            "--field:#1F2A3FE0;--green:#30D158;--reading-bg:#1C3A5E;--reading-fg:#0A84FF;" +
            "--shadow:none;color-scheme:dark}"
        val motion = "@keyframes qz-rise{from{opacity:0;transform:translateY(10px) scale(.985)}" +
            "to{opacity:1;transform:none}}" +
            ".quick,.privacy,.recent,.today{animation:qz-rise .34s cubic-bezier(.2,.85,.25,1) both}" +
            ".quick:hover,.privacy:hover,.recent:hover,.today:hover{transition:transform .2s ease,opacity .2s ease}" +
            ".quick:active,.privacy:active,.recent:active,.today:active{transform:scale(.97);opacity:.78}" +
            ".search button{transition:transform .18s cubic-bezier(.2,.9,.3,1.3),filter .18s ease}" +
            ".search button:active{transform:scale(.94);filter:brightness(.92)}"
        val base = "*{box-sizing:border-box}html,body{margin:0;padding:0;min-height:100%}" +
            "body{background:var(--bg);color:var(--text);" +
            "font-family:-apple-system,BlinkMacSystemFont,'SF Pro Text','Segoe UI','Noto Sans SC'," +
            "'PingFang SC','Microsoft YaHei',sans-serif;-webkit-font-smoothing:antialiased;}" +
            "body{background:radial-gradient(125% 72% at 50% 0%,#DCEBFF 0%,#EEF4FF 38%,#F7F9FC 100%)}" +
            "body.dark{background:radial-gradient(125% 75% at 50% 0%,#103055 0%,#0A1628 45%,#05080F 100%)}" +
            ".wrap{max-width:760px;margin:0 auto;padding:26px 20px 40px}" +
            ".hero{text-align:center;margin:8px 0 24px}" +
            ".greeting{font-size:14px;color:var(--muted);letter-spacing:.03em}" +
            ".clock{font-size:72px;line-height:1.06;font-weight:200;letter-spacing:-.035em;" +
            "margin-top:4px;font-variant-numeric:tabular-nums}" +
            ".search{display:flex;align-items:center;gap:8px;margin:0;height:56px;" +
            "background:var(--field);border:1px solid var(--outline);border-radius:28px;" +
            "padding:4px 5px 4px 18px;box-shadow:var(--shadow)}" +
            ".search-icon{display:flex;color:var(--muted);flex:none}" +
            ".search input{flex:1;min-width:0;border:0;outline:0;background:transparent;color:var(--text);" +
            "font-size:16px;height:44px;padding:0}" +
            ".search input::placeholder{color:var(--muted)}" +
            ".search button{border:0;border-radius:22px;height:44px;width:44px;background:transparent;" +
            "color:var(--muted);font-size:24px;line-height:1;cursor:pointer}" +
            ".section{margin-top:30px}" +
            ".section-title{font-size:13px;font-weight:600;color:var(--muted);margin:0 4px 14px;text-align:center}" +
            ".quick-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:12px}" +
            ".quick{display:flex;flex-direction:column;align-items:center;gap:8px;padding:6px 2px;" +
            "color:var(--text);text-decoration:none}" +
            ".avatar{width:58px;height:58px;border-radius:17px;color:#FFFFFF;" +
            "display:flex;align-items:center;justify-content:center;font-weight:700;font-size:24px;" +
            "box-shadow:0 6px 18px rgba(0,0,0,.12)}" +
            ".quick-name{font-size:12px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;" +
            "max-width:100%}" +
            ".cards{display:grid;gap:10px}" +
            ".today{display:block;padding:24px 20px;border-radius:24px;background:var(--card);" +
            "border:1px solid var(--outline);text-align:center;text-decoration:none;color:var(--text);" +
            "box-shadow:var(--shadow)}" +
            ".today-title{font-size:17px;font-weight:700;margin-bottom:10px}" +
            ".today-desc{font-size:14px;color:var(--muted);line-height:1.65}" +
            ".privacy{display:flex;align-items:center;gap:13px;padding:14px 16px;border-radius:16px;" +
            "background:var(--card);text-decoration:none;color:var(--text);box-shadow:var(--shadow);" +
            "border:1px solid var(--outline)}" +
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
            "border:1px solid var(--outline)}" +
            ".recent-dot{flex:none;width:8px;height:8px;border-radius:50%;background:var(--primary)}" +
            ".recent-text{min-width:0;flex:1;display:flex;flex-direction:column;gap:2px}" +
            ".recent-title{font-size:14px;font-weight:500;white-space:nowrap;overflow:hidden;" +
            "text-overflow:ellipsis}" +
            ".recent-url{font-size:12px;color:var(--muted);white-space:nowrap;overflow:hidden;" +
            "text-overflow:ellipsis}" +
            ".recent-arrow{font-size:22px;color:var(--arrow);line-height:1}" +
            "footer{margin-top:34px;color:var(--muted);font-size:12px;line-height:1.6;text-align:center}" +
            "@media (max-width:420px){.wrap{padding:22px 14px 32px}.clock{font-size:64px}" +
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
