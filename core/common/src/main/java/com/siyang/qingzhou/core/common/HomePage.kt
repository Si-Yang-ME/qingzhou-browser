// SPDX-License-Identifier: GPL-3.0-only
package com.siyang.qingzhou.core.common

import com.siyang.qingzhou.core.common.model.Bookmark
import java.util.Locale

/**
 * Builds the offline "about:home" start page in an iOS Safari-inspired style.
 * It contains no scripts and no external assets, so it loads instantly and works offline.
 */
object HomePage {

    private val QUICK_LINKS = arrayOf(
        arrayOf("必应", "https://www.bing.com", "#007AFF"),
        arrayOf("百度", "https://www.baidu.com", "#3264E8"),
        arrayOf("GitHub", "https://github.com", "#3C3C43"),
        arrayOf("知乎", "https://www.zhihu.com", "#0A84FF"),
        arrayOf("哔哩哔哩", "https://www.bilibili.com", "#FF6B9D"),
        arrayOf("维基百科", "https://zh.wikipedia.org", "#636366"),
        arrayOf("MDN", "https://developer.mozilla.org", "#5E5CE6"),
        arrayOf("滤镜", "qingzhou://privacy", "#34C759")
    )

    @JvmStatic
    @JvmOverloads
    fun build(
        engine: SearchEngine?,
        bookmarks: List<Bookmark?>?,
        dark: Boolean,
        blockedCount: Long = 0L,
        httpsUpgrades: Long = 0L,
        readingCount: Int = 0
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
            "<div class=\"eyebrow\">QINGZHOU BROWSER</div>" +
            "<h1>轻舟</h1><p class=\"tagline\">轻巧、干净，专注浏览本身</p>" +
            "<form class=\"search\" action=\"${escape(search.searchAction())}\" " +
            "method=\"get\" accept-charset=\"utf-8\">" +
            "<span class=\"search-icon\">${searchSvg()}</span>" +
            "<input type=\"search\" name=\"${search.queryParam()}\" " +
            "placeholder=\"搜索或输入网址\" aria-label=\"搜索网页\" " +
            "autocomplete=\"off\" autocapitalize=\"off\" enterkeyhint=\"search\">" +
            "<button type=\"submit\">搜索</button></form>" +
            "<section class=\"section\"><div class=\"section-title\">收藏夹</div>" +
            "<div class=\"quick-grid\">$quick</div></section>" +
            "<section class=\"section\"><div class=\"cards\">$privacyCard$readingCard" +
            "</div></section>" +
            recentSection +
            "<footer>本地起始页 · 无脚本 · ${escape(search.name)} 搜索 · 不上传任何浏览数据</footer>" +
            "</main></body></html>"
    }

    private fun searchSvg(): String =
        "<svg viewBox=\"0 0 24 24\" width=\"16\" height=\"16\" fill=\"none\" " +
            "stroke=\"currentColor\" stroke-width=\"2.2\" stroke-linecap=\"round\">" +
            "<circle cx=\"11\" cy=\"11\" r=\"7\"/><path d=\"M20 20l-4-4\"/></svg>"

    private fun shieldSvg(): String =
        "<svg viewBox=\"0 0 24 24\" width=\"20\" height=\"20\" fill=\"#FFFFFF\">" +
            "<path d=\"M12 2L4 5v6c0 5 3.4 9.7 8 11 4.6-1.3 8-6 8-11V5z\"/></svg>"

    private fun bookSvg(): String =
        "<svg viewBox=\"0 0 24 24\" width=\"20\" height=\"20\" fill=\"currentColor\">" +
            "<path d=\"M12 5.5C10 4 7 3.5 3 4v14c4-.5 7 0 9 1.5 2-1.5 5-2 9-1.5V4c-4-.5-7 0-9 1.5z\"/></svg>"

    private fun css(dark: Boolean): String {
        val light = ":root{--bg:#F2F2F7;--card:#FFFFFF;--text:#000000;--muted:#6C6C70;" +
            "--primary:#007AFF;--on-primary:#FFFFFF;--outline:#E5E5EA;--field:#E9E9EE;" +
            "--green:#34C759;--reading-bg:#E5F1FF;--reading-fg:#007AFF;" +
            "--shadow:0 2px 12px rgba(0,0,0,.04);color-scheme:light}"
        val night = "body.dark{--bg:#000000;--card:#1C1C1E;--text:#FFFFFF;--muted:#98989D;" +
            "--primary:#0A84FF;--on-primary:#FFFFFF;--outline:#38383A;--field:#2C2C2E;" +
            "--green:#30D158;--reading-bg:#1C3A5E;--reading-fg:#0A84FF;" +
            "--shadow:none;color-scheme:dark}"
        // 1.3.0: subtle staggered entrance and spring-like press feedback, no scripts.
        val motion = "@keyframes qz-rise{from{opacity:0;transform:translateY(10px) scale(.985)}" +
            "to{opacity:1;transform:none}}" +
            ".quick,.privacy,.recent{animation:qz-rise .34s cubic-bezier(.2,.85,.25,1) both}" +
            ".quick:hover,.privacy:hover,.recent:hover{transition:transform .2s ease,opacity .2s ease}" +
            ".quick:active,.privacy:active,.recent:active{transform:scale(.97);opacity:.78}" +
            ".search button{transition:transform .18s cubic-bezier(.2,.9,.3,1.3),filter .18s ease}" +
            ".search button:active{transform:scale(.94);filter:brightness(.92)}"
        val base = "*{box-sizing:border-box}html,body{margin:0;padding:0}" +
            "body{background:var(--bg);color:var(--text);" +
            "font-family:-apple-system,BlinkMacSystemFont,'SF Pro Text','Segoe UI','Noto Sans SC'," +
            "'PingFang SC','Microsoft YaHei',sans-serif;-webkit-font-smoothing:antialiased;}" +
            ".wrap{max-width:760px;margin:0 auto;padding:40px 20px 36px}" +
            ".eyebrow{font-size:11px;font-weight:700;letter-spacing:.14em;color:var(--primary);" +
            "margin-bottom:6px}" +
            "h1{font-size:38px;line-height:1.1;margin:0;letter-spacing:-.02em;font-weight:700}" +
            ".tagline{margin:8px 0 0;color:var(--muted);font-size:15px}" +
            ".search{display:flex;align-items:center;gap:8px;margin:24px 0 0;height:48px;" +
            "background:var(--field);border-radius:14px;padding:4px 4px 4px 14px}" +
            ".search-icon{display:flex;color:var(--muted);flex:none}" +
            ".search input{flex:1;min-width:0;border:0;outline:0;background:transparent;color:var(--text);" +
            "font-size:16px;height:40px;padding:0}" +
            ".search input::placeholder{color:var(--muted)}" +
            ".search button{border:0;border-radius:11px;height:40px;padding:0 18px;background:var(--primary);" +
            "color:var(--on-primary);font-size:15px;font-weight:600;cursor:pointer}" +
            ".section{margin-top:28px}" +
            ".section-title{font-size:13px;font-weight:600;color:var(--muted);margin:0 4px 10px}" +
            ".quick-grid{display:grid;grid-template-columns:repeat(4,1fr);gap:12px}" +
            ".quick{display:flex;flex-direction:column;align-items:center;gap:7px;padding:10px 4px;" +
            "border-radius:14px;background:var(--card);color:var(--text);text-decoration:none;" +
            "box-shadow:var(--shadow)}" +
            ".avatar{width:46px;height:46px;border-radius:14px;color:#FFFFFF;" +
            "display:flex;align-items:center;justify-content:center;font-weight:700;font-size:18px}" +
            ".quick-name{font-size:12px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;" +
            "max-width:100%}" +
            ".cards{display:grid;gap:10px}" +
            ".privacy{display:flex;align-items:center;gap:13px;padding:14px 16px;border-radius:14px;" +
            "background:var(--card);text-decoration:none;color:var(--text);box-shadow:var(--shadow)}" +
            ".privacy-icon{flex:none;width:38px;height:38px;border-radius:11px;background:var(--green);" +
            "display:flex;align-items:center;justify-content:center}" +
            ".reading-icon{background:var(--reading-bg);color:var(--reading-fg)}" +
            "input,button,textarea,select{color-scheme:light}" +
            "body.dark input,body.dark button,body.dark textarea,body.dark select{color-scheme:dark}" +
            ".privacy-copy{display:flex;flex-direction:column;gap:3px;min-width:0;flex:1}" +
            ".privacy-title{font-size:15px;font-weight:600}" +
            ".privacy-desc{font-size:12px;color:var(--muted)}" +
            ".recent-list{display:grid;gap:8px}" +
            ".recent{display:flex;align-items:center;gap:12px;padding:12px 14px;border-radius:14px;" +
            "background:var(--card);text-decoration:none;color:var(--text);box-shadow:var(--shadow)}" +
            ".recent-dot{flex:none;width:8px;height:8px;border-radius:50%;background:var(--primary)}" +
            ".recent-text{min-width:0;flex:1;display:flex;flex-direction:column;gap:2px}" +
            ".recent-title{font-size:14px;font-weight:500;white-space:nowrap;overflow:hidden;" +
            "text-overflow:ellipsis}" +
            ".recent-url{font-size:12px;color:var(--muted);white-space:nowrap;overflow:hidden;" +
            "text-overflow:ellipsis}" +
            ".recent-arrow{font-size:22px;color:var(--outline);line-height:1}" +
            "footer{margin-top:34px;color:var(--muted);font-size:12px;line-height:1.6;text-align:center}" +
            "@media (max-width:420px){.wrap{padding:24px 14px 28px}h1{font-size:32px}" +
            ".search{margin-top:18px}.quick-grid{gap:8px}.avatar{width:42px;height:42px}}" +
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
