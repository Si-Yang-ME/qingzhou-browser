package com.siyang.qingzhou;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * Pure URL safety helpers: external scheme whitelist, tracker blocking and HTTPS upgrade.
 * Kept free of Android dependencies so the rules can be unit tested on the JVM.
 */
public final class UrlSafety {

    /** Only these non-web schemes may be handed to external apps. */
    private static final Set<String> ALLOWED_EXTERNAL_SCHEMES =
            Collections.unmodifiableSet(new HashSet<>(Arrays.asList("tel", "mailto", "sms", "geo")));

    /** Suffix match list for common ad / analytics / tracking hosts. */
    private static final String[] TRACKER_DOMAINS = {
            "doubleclick.net",
            "googlesyndication.com",
            "google-analytics.com",
            "googletagmanager.com",
            "googleadservices.com",
            "adservice.google.com",
            "pagead2.googlesyndication.com",
            "connect.facebook.net",
            "facebook.net",
            "scorecardresearch.com",
            "quantserve.com",
            "hotjar.com",
            "mixpanel.com",
            "amplitude.com",
            "segment.io",
            "sentry.io",
            "crashlytics.com",
            "taboola.com",
            "outbrain.com",
            "ads.twitter.com",
            "static.ads-twitter.com",
            "analytics.tiktok.com",
            "bat.bing.com",
            "clarity.ms",
            "adnxs.com",
            "rubiconproject.com",
            "pubmatic.com",
            "openx.net",
            "casalemedia.com"
    };

    private UrlSafety() {
    }

    /** True when a non-http(s) scheme may be dispatched to an external application. */
    public static boolean isAllowedExternalScheme(String scheme) {
        if (scheme == null) {
            return false;
        }
        return ALLOWED_EXTERNAL_SCHEMES.contains(scheme.toLowerCase(Locale.ROOT));
    }

    /** True when the host belongs to a known advertising / tracking domain. */
    public static boolean isBlockedTracker(String url) {
        String host = hostOf(url);
        if (host == null) {
            return false;
        }
        for (String domain : TRACKER_DOMAINS) {
            if (host.equals(domain) || host.endsWith("." + domain)) {
                return true;
            }
        }
        return false;
    }

    /** Lowercased host without port, or null when the URL cannot be parsed. */
    public static String hostOf(String url) {
        if (url == null) {
            return null;
        }
        try {
            String value = url;
            int schemeEnd = value.indexOf("://");
            if (schemeEnd > 0) {
                value = value.substring(schemeEnd + 3);
            }
            int slash = value.indexOf('/');
            if (slash >= 0) {
                value = value.substring(0, slash);
            }
            int at = value.lastIndexOf('@');
            if (at >= 0) {
                value = value.substring(at + 1);
            }
            int colon = value.indexOf(':');
            if (colon >= 0) {
                value = value.substring(0, colon);
            }
            if (value.isEmpty()) {
                return null;
            }
            return value.toLowerCase(Locale.ROOT);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    /** True for loopback, RFC1918 private ranges and link-local addresses. */
    public static boolean isLocalHost(String host) {
        if (host == null) {
            return false;
        }
        String value = host.toLowerCase(Locale.ROOT);
        if (value.equals("localhost") || value.equals("::1") || value.endsWith(".local")) {
            return true;
        }
        if (value.startsWith("127.") || value.startsWith("10.") || value.startsWith("192.168.")
                || value.startsWith("169.254.")) {
            return true;
        }
        if (value.startsWith("172.")) {
            String[] parts = value.split("\\.");
            if (parts.length >= 2) {
                try {
                    int second = Integer.parseInt(parts[1]);
                    return second >= 16 && second <= 31;
                } catch (NumberFormatException ignored) {
                    return false;
                }
            }
        }
        return false;
    }

    /**
     * Upgrades a plain http:// URL to https:// for public hosts. Local hosts and any
     * non-http URL are returned unchanged.
     */
    public static String upgradeToHttps(String url) {
        if (url == null || !url.toLowerCase(Locale.ROOT).startsWith("http://")) {
            return url;
        }
        String host = hostOf(url);
        if (isLocalHost(host)) {
            return url;
        }
        return "https://" + url.substring("http://".length());
    }
}
