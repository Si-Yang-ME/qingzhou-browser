package com.siyang.qingzhou;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Checks GitHub Releases for a newer stable APK.
 *
 * <p>Version tags follow Linux kernel style: {@code v<major>.<minor>[.<patch>]}, optionally
 * {@code -rcN} for release candidates. Pre-releases and drafts are never offered as updates.
 */
public final class UpdateChecker {

    public static final String LATEST_RELEASE_URL =
            "https://api.github.com/repos/Si-Yang-ME/qingzhou-browser/releases/latest";
    public static final String EXPECTED_ASSET_PREFIX =
            "https://github.com/Si-Yang-ME/qingzhou-browser/releases/download/";

    private static final int CONNECT_TIMEOUT_MS = 8000;
    private static final int READ_TIMEOUT_MS = 10000;
    private static final int MAX_RESPONSE_BYTES = 512 * 1024;

    public interface Callback {
        /** Called on the main thread; {@code info} is null if no update or on network error. */
        void onResult(UpdateInfo info, boolean networkError);
    }

    private UpdateChecker() {
    }

    /** Blocking network call; returns null when offline, rate-limited or no stable APK exists. */
    public static UpdateInfo fetchLatestRelease(String endpoint) {
        return fetch(endpoint).info;
    }

    private static FetchResult fetch(String endpoint) {
        HttpURLConnection connection = null;
        try {
            URL url = new URL(endpoint == null ? LATEST_RELEASE_URL : endpoint);
            connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
            connection.setReadTimeout(READ_TIMEOUT_MS);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "QingzhouBrowser/" + BuildConfig.VERSION_NAME);
            if (connection.getResponseCode() != HttpURLConnection.HTTP_OK) {
                return new FetchResult(null, false);
            }
            String body = readBody(connection.getInputStream());
            return new FetchResult(parseReleaseJson(body), true);
        } catch (Exception ignored) {
            // Update checks must never disrupt browsing.
            return new FetchResult(null, false);
        } finally {
            if (connection != null) {
                connection.disconnect();
            }
        }
    }

    private static final class FetchResult {
        final UpdateInfo info;
        final boolean ok;

        FetchResult(UpdateInfo info, boolean ok) {
            this.info = info;
            this.ok = ok;
        }
    }

    private static String readBody(InputStream stream) throws Exception {
        try (InputStream input = stream; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int count;
            while ((count = input.read(buffer)) != -1) {
                if (out.size() + count > MAX_RESPONSE_BYTES) {
                    break;
                }
                out.write(buffer, 0, count);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    /** Parses a GitHub Releases JSON object into an APK offer, or null when unsuitable. */
    public static UpdateInfo parseReleaseJson(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            JSONObject release = new JSONObject(json);
            if (release.optBoolean("draft", false) || release.optBoolean("prerelease", false)) {
                return null;
            }
            String tag = release.optString("tag_name", "");
            if (!isVersionTag(tag)) {
                return null;
            }
            String title = release.optString("name", "");
            String notes = release.optString("body", "");
            String publishedAt = release.optString("published_at", "");
            String apkUrl = findApkUrl(release.optJSONArray("assets"));
            if (apkUrl == null) {
                return null;
            }
            return new UpdateInfo(tag, title, notes, apkUrl, publishedAt);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String findApkUrl(JSONArray assets) {
        if (assets == null) {
            return null;
        }
        String fallback = null;
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.optJSONObject(i);
            if (asset == null) {
                continue;
            }
            String name = asset.optString("name", "");
            String url = asset.optString("browser_download_url", "");
            if (!name.toLowerCase(Locale.ROOT).endsWith(".apk")
                    || !url.toLowerCase(Locale.ROOT).startsWith("https://")) {
                continue;
            }
            String mime = asset.optString("content_type", "");
            if ("application/vnd.android.package-archive".equalsIgnoreCase(mime)) {
                return url;
            }
            if (fallback == null) {
                fallback = url;
            }
        }
        return fallback;
    }

    /** True only for HTTPS APK asset URLs belonging to this project's GitHub Releases. */
    public static boolean isTrustedAssetUrl(String url) {
        return url != null && url.toLowerCase(Locale.ROOT)
                .startsWith(EXPECTED_ASSET_PREFIX.toLowerCase(Locale.ROOT));
    }

    /** Checks whether a tag is a clean Linux-style version tag (ignoring any -rc suffix). */
    public static boolean isVersionTag(String tag) {
        return parseVersion(tag) != null;
    }

    /** True only when {@code candidate} is a strictly newer stable version than {@code current}. */
    public static boolean isNewerVersion(String current, String candidate) {
        if (candidate != null && candidate.contains("-")) {
            // Release candidates are explicitly excluded from stable auto-update prompts.
            return false;
        }
        int[] a = parseVersion(current);
        int[] b = parseVersion(candidate);
        if (a == null || b == null) {
            return false;
        }
        for (int i = 0; i < 3; i++) {
            if (b[i] != a[i]) {
                return b[i] > a[i];
            }
        }
        // A release candidate of the same version upgrades to the final stable release.
        return current != null && current.contains("-");
    }

    /** Extracts {@code major.minor[.patch]} from a tag such as {@code v1.1} or {@code v1.1.2}. */
    public static String displayVersion(String tag) {
        int[] parts = parseVersion(tag);
        if (parts == null) {
            return tag == null ? "" : tag;
        }
        if (parts[2] == 0) {
            return parts[0] + "." + parts[1];
        }
        return parts[0] + "." + parts[1] + "." + parts[2];
    }

    /** Returns {major, minor, patch} or null for malformed tags. */
    private static int[] parseVersion(String tag) {
        if (tag == null) {
            return null;
        }
        String value = tag.trim().toLowerCase(Locale.ROOT);
        if (value.startsWith("v")) {
            value = value.substring(1);
        }
        int dash = value.indexOf('-');
        if (dash >= 0) {
            value = value.substring(0, dash);
        }
        String[] parts = value.split("\\.", -1);
        if (parts.length < 2 || parts.length > 3) {
            return null;
        }
        int[] numbers = new int[3];
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];
            if (part.isEmpty() || part.length() > 6) {
                return null;
            }
            for (int j = 0; j < part.length(); j++) {
                char c = part.charAt(j);
                if (c < '0' || c > '9') {
                    return null;
                }
            }
            try {
                numbers[i] = Integer.parseInt(part);
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        return numbers;
    }

    /** Runs the network check on a background thread and delivers the result on the main thread. */
    public static void checkAsync(final Callback callback) {
        final Handler main = new Handler(Looper.getMainLooper());
        new Thread(() -> {
            FetchResult fetched = fetch(LATEST_RELEASE_URL);
            UpdateInfo info = fetched.info;
            if (info != null && !isNewerVersion(BuildConfig.VERSION_NAME, info.version)) {
                info = null;
            }
            final UpdateInfo result = info;
            final boolean failed = !fetched.ok;
            main.post(() -> {
                if (callback != null) {
                    callback.onResult(result, failed);
                }
            });
        }, "qingzhou-update-check").start();
    }
}
