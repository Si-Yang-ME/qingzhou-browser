package com.siyang.qingzhou;

import java.util.Locale;

/**
 * Pure URL/search input normalization and display helpers.
 */
public final class UrlUtils {

    public static final String HOME = "about:home";
    public static final String DESKTOP_USER_AGENT =
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) "
                    + "Chrome/124.0.0.0 Safari/537.36";

    private UrlUtils() {
    }

    /**
     * Converts address bar input into a loadable URL.
     *
     * <ul>
     *   <li>Explicit http/https URLs are kept as-is.</li>
     *   <li>Schemes other than http/https are treated as search queries (never executed).</li>
     *   <li>Host-like input such as {@code example.com/path} gets https:// (http:// for local hosts).</li>
     *   <li>Everything else becomes a search query.</li>
     * </ul>
     *
     * @return a URL, or {@code null} when the input is blank.
     */
    public static String normalizeInput(String raw, SearchEngine engine) {
        if (raw == null) {
            return null;
        }
        String input = raw.trim();
        if (input.isEmpty()) {
            return null;
        }
        SearchEngine search = engine == null ? SearchEngine.BING : engine;
        String lower = input.toLowerCase(Locale.ROOT);
        if (lower.equals(HOME) || lower.equals("about:blank") || lower.equals("qingzhou://home")) {
            return HOME;
        }
        if (lower.startsWith("http://") || lower.startsWith("https://")) {
            return input;
        }
        if (hasScheme(input)) {
            // ftp://, file://, content://, javascript: ... are never loaded from the address bar.
            return search.buildSearchUrl(input);
        }
        if (containsWhitespace(input)) {
            return search.buildSearchUrl(input);
        }
        if (looksLikeHost(input)) {
            String scheme = isLocalHost(input) ? "http://" : "https://";
            return scheme + input;
        }
        return search.buildSearchUrl(input);
    }

    public static boolean isWebUrl(String url) {
        if (url == null) {
            return false;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    public static boolean isHttps(String url) {
        return url != null && url.toLowerCase(Locale.ROOT).startsWith("https://");
    }

    public static boolean isHomeUrl(String url) {
        if (url == null) {
            return true;
        }
        String lower = url.toLowerCase(Locale.ROOT);
        return lower.equals(HOME) || lower.equals("about:blank") || lower.startsWith(HOME + "/")
                || lower.startsWith("about:home?") || lower.startsWith("about:home#");
    }

    /** URL text shown in the address bar when it is not focused. */
    public static String prettyUrl(String url) {
        if (url == null || isHomeUrl(url)) {
            return "";
        }
        String value = url.trim();
        if (value.startsWith("https://")) {
            value = value.substring("https://".length());
        } else if (value.startsWith("http://")) {
            value = value.substring("http://".length());
        }
        if (value.isEmpty()) {
            return url.trim();
        }
        if (value.startsWith("www.")) {
            value = value.substring(4);
        }
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        return value;
    }

    /** Lower-cased host without user info or port; empty string when not parseable. */
    public static String hostOf(String url) {
        if (!isWebUrl(url)) {
            return "";
        }
        int scheme = url.indexOf("://");
        String rest = url.substring(scheme + 3);
        int end = rest.length();
        for (char c : new char[]{'/', '?', '#'}) {
            int index = rest.indexOf(c);
            if (index >= 0 && index < end) {
                end = index;
            }
        }
        String authority = rest.substring(0, end);
        int at = authority.lastIndexOf('@');
        if (at >= 0) {
            authority = authority.substring(at + 1);
        }
        if (authority.startsWith("[")) {
            int bracket = authority.indexOf(']');
            if (bracket >= 0) {
                return authority.substring(0, bracket + 1).toLowerCase(Locale.ROOT);
            }
        }
        int colon = authority.lastIndexOf(':');
        if (colon >= 0) {
            authority = authority.substring(0, colon);
        }
        return authority.toLowerCase(Locale.ROOT);
    }

    /** Best-effort title for a page that does not expose one. */
    public static String fallbackTitle(String url) {
        if (isHomeUrl(url)) {
            return "";
        }
        String host = hostOf(url);
        return host.isEmpty() ? url : host;
    }

    public static String sanitizeFileName(String name) {
        if (name == null) {
            return "download.bin";
        }
        String cleaned = name.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        while (cleaned.startsWith(".")) {
            cleaned = cleaned.substring(1);
        }
        if (cleaned.isEmpty()) {
            return "download.bin";
        }
        if (cleaned.length() > 120) {
            cleaned = cleaned.substring(0, 120);
        }
        return cleaned;
    }

    static boolean hasScheme(String input) {
        int colon = input.indexOf(':');
        if (colon <= 0) {
            return false;
        }
        for (int i = 0; i < colon; i++) {
            char c = input.charAt(i);
            boolean alpha = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z');
            boolean digit = c >= '0' && c <= '9';
            if (i == 0 && !alpha) {
                return false;
            }
            if (!(alpha || digit || c == '+' || c == '-' || c == '.')) {
                return false;
            }
        }
        return input.startsWith("//", colon + 1);
    }

    static boolean containsWhitespace(String input) {
        for (int i = 0; i < input.length(); i++) {
            if (Character.isWhitespace(input.charAt(i))) {
                return true;
            }
        }
        return false;
    }

    /** Checks whether the input starts with a host authority (domain, localhost or IP literal). */
    static boolean looksLikeHost(String input) {
        String authority = authorityPart(input);
        if (authority.isEmpty()) {
            return false;
        }
        if (authority.startsWith("[")) {
            int end = authority.indexOf(']');
            if (end <= 1) {
                return false;
            }
            String tail = authority.substring(end + 1);
            return tail.isEmpty() || isValidPort(tail);
        }
        String host = authority;
        int colon = authority.lastIndexOf(':');
        if (colon >= 0) {
            if (!isValidPort(authority.substring(colon))) {
                return false;
            }
            host = authority.substring(0, colon);
        }
        if (host.isEmpty()) {
            return false;
        }
        if (host.equalsIgnoreCase("localhost")) {
            return true;
        }
        if (isIpv4(host)) {
            return true;
        }
        return isDomain(host);
    }

    static boolean isLocalHost(String input) {
        String authority = authorityPart(input);
        String host = authority;
        if (host.startsWith("[")) {
            return true;
        }
        int colon = host.lastIndexOf(':');
        if (colon >= 0) {
            host = host.substring(0, colon);
        }
        return host.equalsIgnoreCase("localhost") || isIpv4(host);
    }

    private static String authorityPart(String input) {
        int end = input.length();
        for (char c : new char[]{'/', '?', '#'}) {
            int index = input.indexOf(c);
            if (index >= 0 && index < end) {
                end = index;
            }
        }
        return input.substring(0, end);
    }

    private static boolean isValidPort(String portWithColon) {
        if (portWithColon.length() < 2 || portWithColon.length() > 6 || portWithColon.charAt(0) != ':') {
            return false;
        }
        for (int i = 1; i < portWithColon.length(); i++) {
            char c = portWithColon.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
        }
        int port = Integer.parseInt(portWithColon.substring(1));
        return port >= 1 && port <= 65535;
    }

    private static boolean isIpv4(String host) {
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) {
            return false;
        }
        for (String part : parts) {
            if (part.isEmpty() || part.length() > 3) {
                return false;
            }
            for (int i = 0; i < part.length(); i++) {
                if (part.charAt(i) < '0' || part.charAt(i) > '9') {
                    return false;
                }
            }
            if (Integer.parseInt(part) > 255) {
                return false;
            }
        }
        return true;
    }

    private static boolean isDomain(String host) {
        String[] labels = host.split("\\.", -1);
        if (labels.length < 2) {
            return false;
        }
        for (String label : labels) {
            if (label.isEmpty() || label.length() > 63) {
                return false;
            }
            if (label.charAt(0) == '-' || label.charAt(label.length() - 1) == '-') {
                return false;
            }
            for (int i = 0; i < label.length(); i++) {
                char c = label.charAt(i);
                if (!(Character.isLetterOrDigit(c) || c == '-' || c == '_')) {
                    return false;
                }
            }
        }
        String tld = labels[labels.length - 1];
        if (tld.length() < 2) {
            return false;
        }
        boolean allDigits = true;
        for (int i = 0; i < tld.length(); i++) {
            if (!Character.isDigit(tld.charAt(i))) {
                allDigits = false;
                break;
            }
        }
        return !allDigits;
    }
}
