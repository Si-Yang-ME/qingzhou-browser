package com.siyang.qingzhou;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.content.pm.SigningInfo;
import android.os.Build;

import java.io.File;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * Verifies that a downloaded APK is signed by the same certificate as the currently installed app.
 * Runtime verification uses PackageManager (supporting v1/v2/v3 APK signature schemes); the
 * JarFile helpers are pure-JVM utilities also covered by unit tests.
 */
public final class ApkSignature {

    private ApkSignature() {
    }

    /** True when the APK is signed (v1/v2/v3) by the same certificate as the running app. */
    public static boolean matchesInstalledApp(Context context, File apk) {
        if (context == null || apk == null || !apk.isFile()) {
            return false;
        }
        Set<String> installed = installedCertificates(context);
        if (installed.isEmpty()) {
            return false;
        }
        Set<String> downloaded = archiveCertificates(context, apk);
        for (String fingerprint : downloaded) {
            if (installed.contains(fingerprint)) {
                return true;
            }
        }
        return false;
    }

    /** Asks PackageManager to verify the APK's signature schemes and returns its certificates. */
    public static Set<String> archiveCertificates(Context context, File apk) {
        if (context == null || apk == null || !apk.isFile()) {
            return Collections.emptySet();
        }
        Set<String> result = new LinkedHashSet<>();
        try {
            PackageManager pm = context.getPackageManager();
            int flags = PackageManager.GET_SIGNATURES;
            if (Build.VERSION.SDK_INT >= 28) {
                flags |= PackageManager.GET_SIGNING_CERTIFICATES;
            }
            PackageInfo pkg = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            if (pkg == null) {
                return Collections.emptySet();
            }
            if (Build.VERSION.SDK_INT >= 28 && pkg.signingInfo != null) {
                for (Signature signature : pkg.signingInfo.getApkContentsSigners()) {
                    result.add(sha256Hex(signature.toByteArray()));
                }
            } else if (pkg.signatures != null) {
                for (Signature signature : pkg.signatures) {
                    result.add(sha256Hex(signature.toByteArray()));
                }
            }
        } catch (Exception ignored) {
            return Collections.emptySet();
        }
        return result;
    }

    /** Returns true when every entry in the APK passes JAR signature verification. */
    public static boolean verifyJarSignature(File apk) {
        if (apk == null || !apk.isFile()) {
            return false;
        }
        try (JarFile jar = new JarFile(apk, true)) {
            boolean hasSignature = false;
            Enumeration<JarEntry> entries = jar.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory()) {
                    continue;
                }
                String name = entry.getName().toUpperCase(Locale.ROOT);
                if (name.startsWith("META-INF/") && (name.endsWith(".SF")
                        || name.endsWith(".RSA") || name.endsWith(".DSA") || name.endsWith(".EC"))) {
                    hasSignature = true;
                }
                // Reading each entry forces JarFile to verify its digest and signature.
                try (InputStream in = jar.getInputStream(entry)) {
                    byte[] buffer = new byte[8192];
                    while (in.read(buffer) != -1) {
                        // consume
                    }
                }
            }
            return hasSignature;
        } catch (Exception e) {
            return false;
        }
    }

    /** Returns SHA-256 fingerprints (lower-case hex, no colons) of X.509 certs in META-INF/*.RSA etc. */
    public static Set<String> certificateFingerprints(File apk) {
        if (apk == null || !apk.isFile()) {
            return Collections.emptySet();
        }
        Set<String> result = new LinkedHashSet<>();
        try (JarFile jar = new JarFile(apk, false)) {
            Enumeration<JarEntry> entries = jar.entries();
            CertificateFactory factory = CertificateFactory.getInstance("X.509");
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                if (entry.isDirectory() || !isSignatureBlock(entry.getName())) {
                    continue;
                }
                try (InputStream in = jar.getInputStream(entry)) {
                    Collection<? extends Certificate> certs = factory.generateCertificates(in);
                    for (Certificate cert : certs) {
                        result.add(sha256Hex(cert.getEncoded()));
                    }
                } catch (Exception ignored) {
                    // Skip malformed block; other signers may still be present.
                }
            }
        } catch (Exception ignored) {
            return Collections.emptySet();
        }
        return result;
    }

    /** SHA-256 of the current app's signing certificate(s). */
    public static Set<String> installedCertificates(Context context) {
        if (context == null) {
            return Collections.emptySet();
        }
        Set<String> result = new LinkedHashSet<>();
        try {
            PackageManager pm = context.getPackageManager();
            if (Build.VERSION.SDK_INT >= 28) {
                PackageInfo pkg = pm.getPackageInfo(context.getPackageName(),
                        PackageManager.GET_SIGNING_CERTIFICATES);
                SigningInfo info = pkg == null ? null : pkg.signingInfo;
                if (info != null) {
                    for (Signature signature : info.getApkContentsSigners()) {
                        result.add(sha256Hex(signature.toByteArray()));
                    }
                }
            } else {
                PackageInfo pkg = pm.getPackageInfo(context.getPackageName(), PackageManager.GET_SIGNATURES);
                if (pkg != null && pkg.signatures != null) {
                    for (Signature signature : pkg.signatures) {
                        result.add(sha256Hex(signature.toByteArray()));
                    }
                }
            }
        } catch (Exception ignored) {
            return Collections.emptySet();
        }
        return result;
    }

    /** Lower-case hex SHA-256 without separators. */
    public static String sha256Hex(byte[] data) {
        if (data == null) {
            return "";
        }
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(data);
            StringBuilder sb = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                sb.append(Character.forDigit((b >> 4) & 0xf, 16));
                sb.append(Character.forDigit(b & 0xf, 16));
            }
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    private static boolean isSignatureBlock(String name) {
        String upper = name.toUpperCase(Locale.ROOT);
        if (!upper.startsWith("META-INF/") || upper.indexOf('/', 9) >= 0) {
            return false;
        }
        return upper.endsWith(".RSA") || upper.endsWith(".DSA") || upper.endsWith(".EC");
    }
}
