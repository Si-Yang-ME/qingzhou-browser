package com.siyang.qingzhou;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Builds a clean, script-free reader view from a page's HTML. All markup from the source
 * page is discarded and only escaped text blocks are re-emitted, so no scripts, forms or
 * remote resources can survive into the reader document.
 */
public final class ReaderMode {

    private static final int MAX_PARAGRAPHS = 160;
    private static final int MIN_CONTENT_CHARS = 50;

    private ReaderMode() {
    }

    /** Extracts the document title, or falls back to the host name. */
    public static String extractTitle(String html, String sourceUrl) {
        if (html != null) {
            int start = findIgnoreCase(html, "<title");
            if (start >= 0) {
                int openEnd = html.indexOf('>', start);
                int close = findIgnoreCase(html, "</title>", openEnd + 1);
                if (openEnd > start && close > openEnd) {
                    String title = decodeEntities(html.substring(openEnd + 1, close)).trim();
                    if (!title.isEmpty()) {
                        return HomePage.escape(title);
                    }
                }
            }
        }
        return HomePage.escape(UrlUtils.fallbackTitle(sourceUrl));
    }

    /**
     * Returns a reader HTML document, or null when the page has too little readable text.
     */
    public static String toReaderHtml(String html, String sourceUrl, boolean dark) {
        if (html == null || html.length() < MIN_CONTENT_CHARS) {
            return null;
        }
        String body = stripIgnoredBlocks(html);
        int bodyStart = findIgnoreCase(body, "<body");
        if (bodyStart >= 0) {
            int openEnd = body.indexOf('>', bodyStart);
            if (openEnd > bodyStart) {
                body = body.substring(openEnd + 1);
            }
        }
        int bodyEnd = findIgnoreCase(body, "</body>");
        if (bodyEnd > 0) {
            body = body.substring(0, bodyEnd);
        }
        List<String> paragraphs = extractParagraphs(body);
        int chars = 0;
        for (String paragraph : paragraphs) {
            chars += paragraph.length();
        }
        if (chars < MIN_CONTENT_CHARS || paragraphs.isEmpty()) {
            return null;
        }
        String host = UrlUtils.prettyUrl(sourceUrl == null ? "" : sourceUrl);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < paragraphs.size() && i < MAX_PARAGRAPHS; i++) {
            String paragraph = paragraphs.get(i);
            out.append("<p>").append(HomePage.escape(paragraph)).append("</p>");
        }
        String theme = dark ? "body.dark{--bg:#000000;--text:#F2F2F7;--muted:#98989D;--rule:#38383A;}"
                : "body{--bg:#FFFFFF;--text:#1C1C1E;--muted:#6C6C70;--rule:#E5E5EA;}";
        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1,viewport-fit=cover\">"
                + "<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; "
                + "style-src 'unsafe-inline'; img-src 'none'; form-action 'none'; base-uri 'none'\">"
                + "<title>" + extractTitle(html, sourceUrl) + "</title><style>"
                + "*{box-sizing:border-box}html,body{margin:0;padding:0}"
                + "body{background:var(--bg);color:var(--text);font-family:-apple-system,BlinkMacSystemFont,"
                + "'Segoe UI','Noto Sans SC','Microsoft YaHei',sans-serif;-webkit-font-smoothing:antialiased}"
                + theme
                + "main{max-width:680px;margin:0 auto;padding:32px 22px 64px}"
                + "h1{font-size:28px;line-height:1.3;letter-spacing:-.01em;margin:0 0 8px}"
                + ".source{font-size:13px;color:var(--muted);margin:0 0 22px;padding-bottom:18px;"
                + "border-bottom:1px solid var(--rule)}"
                + "p{font-size:17px;line-height:1.75;margin:0 0 18px;word-break:break-word}"
                + "footer{margin-top:32px;padding-top:16px;border-top:1px solid var(--rule);"
                + "font-size:12px;color:var(--muted)}"
                + "@media (max-width:420px){main{padding:24px 16px 48px}h1{font-size:23px}p{font-size:16px}}"
                + "</style></head>" + (dark ? "<body class=\"dark\">" : "<body>")
                + "<main><h1>" + extractTitle(html, sourceUrl) + "</h1>"
                + "<div class=\"source\">" + HomePage.escape(host) + "</div>"
                + out
                + "<footer>轻舟阅读器 · 已移除脚本、广告与追踪内容</footer></main></body></html>";
    }

    private static String stripIgnoredBlocks(String html) {
        String result = html;
        String[] tags = {"script", "style", "noscript", "svg", "iframe", "template", "nav", "header", "footer", "aside", "form"};
        for (String tag : tags) {
            result = removeTag(result, tag);
        }
        return result;
    }

    private static String removeTag(String input, String tag) {
        String lower = input.toLowerCase(Locale.ROOT);
        int guard = 0;
        while (guard++ < 200) {
            String openPattern = "<" + tag;
            int start = findIgnoreCase(lower, openPattern);
            if (start < 0) {
                break;
            }
            int afterName = start + openPattern.length();
            if (afterName < lower.length() && isNameChar(lower.charAt(afterName))) {
                // e.g. <header-nav> is not <header>
                int next = findIgnoreCase(lower, openPattern, afterName);
                if (next < 0) {
                    break;
                }
                start = next;
                afterName = start + openPattern.length();
            }
            int openEnd = lower.indexOf('>', afterName);
            if (openEnd < 0) {
                input = input.substring(0, start);
                lower = input.toLowerCase(Locale.ROOT);
                break;
            }
            // Self-closing tag
            if (openEnd > afterName && input.charAt(openEnd - 1) == '/') {
                input = input.substring(0, start) + input.substring(openEnd + 1);
                lower = input.toLowerCase(Locale.ROOT);
                continue;
            }
            String closePattern = "</" + tag + ">";
            int close = findIgnoreCase(lower, closePattern, openEnd + 1);
            if (close < 0) {
                input = input.substring(0, start) + input.substring(openEnd + 1);
            } else {
                input = input.substring(0, start) + input.substring(close + closePattern.length());
            }
            lower = input.toLowerCase(Locale.ROOT);
        }
        return input;
    }

    private static boolean isNameChar(char c) {
        return (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9') || c == '-' || c == '_';
    }

    private static List<String> extractParagraphs(String bodyText) {
        String text = bodyText.replaceAll("(?i)<br\\s*/?>", "\n");
        text = text.replaceAll("(?i)</(p|div|h[1-6]|li|tr|section|article|blockquote)>", "\n\n");
        text = text.replaceAll("(?i)<(p|div|h[1-6]|li|tr|section|article|blockquote)[^>]*>", "\n");
        text = text.replaceAll("<[^>]*>", " ");
        text = decodeEntities(text);
        String[] lines = text.replace('\r', ' ').split("\n");
        List<String> paragraphs = new ArrayList<>();
        StringBuilder chunk = new StringBuilder();
        for (String line : lines) {
            String clean = collapseSpaces(line);
            if (clean.isEmpty()) {
                flush(chunk, paragraphs);
                continue;
            }
            if (chunk.length() > 0) {
                chunk.append(' ');
            }
            chunk.append(clean);
            if (chunk.length() >= 1800) {
                flush(chunk, paragraphs);
            }
        }
        flush(chunk, paragraphs);
        return paragraphs;
    }

    private static void flush(StringBuilder chunk, List<String> paragraphs) {
        String value = chunk.toString().trim();
        chunk.setLength(0);
        if (value.length() >= 12) {
            paragraphs.add(value);
        }
    }

    private static String collapseSpaces(String line) {
        StringBuilder out = new StringBuilder(line.length());
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\t' || c == '\u00a0' || c == ' ' || c == '\f') {
                if (out.length() > 0 && out.charAt(out.length() - 1) != ' ') {
                    out.append(' ');
                }
            } else if (c >= 0x20 || c == '\n') {
                out.append(c);
            }
        }
        return out.toString().trim();
    }

    private static String decodeEntities(String value) {
        return value.replace("&nbsp;", " ")
                .replace("&amp;", "&")
                .replace("&lt;", "<")
                .replace("&gt;", ">")
                .replace("&quot;", "\"")
                .replace("&#39;", "'")
                .replace("&apos;", "'")
                .replace("&#8217;", "’")
                .replace("&#8216;", "‘")
                .replace("&#8220;", "“")
                .replace("&#8221;", "”")
                .replace("&#8212;", "—")
                .replace("&#8230;", "…");
    }

    private static int findIgnoreCase(String haystack, String needle) {
        return findIgnoreCase(haystack, needle, 0);
    }

    private static int findIgnoreCase(String haystack, String needle, int from) {
        if (haystack == null || needle == null || from < 0 || from > haystack.length() - needle.length()) {
            return -1;
        }
        return haystack.toLowerCase(Locale.ROOT).indexOf(needle.toLowerCase(Locale.ROOT), from);
    }
}
