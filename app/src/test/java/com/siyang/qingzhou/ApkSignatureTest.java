package com.siyang.qingzhou;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import org.junit.Test;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

/** Verifies the pure-JVM parts of APK signature checking used by the in-app updater. */
public class ApkSignatureTest {

    @Test
    public void sha256HexMatchesKnownDigest() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                ApkSignature.sha256Hex("abc".getBytes(StandardCharsets.UTF_8)));
        assertEquals("", ApkSignature.sha256Hex(null));
    }

    @Test
    public void rejectsMissingOrUnsignedFiles() throws Exception {
        File missing = new File(System.getProperty("java.io.tmpdir"), "qingzhou-nonexistent.apk");
        assertFalse(ApkSignature.verifyJarSignature(missing));
        assertTrue(ApkSignature.certificateFingerprints(missing).isEmpty());

        Path dir = Files.createTempDirectory("qz-unsigned-test");
        File unsigned = dir.resolve("plain.apk").toFile();
        Files.write(unsigned.toPath(), "not a signed apk".getBytes(StandardCharsets.UTF_8));
        assertFalse(ApkSignature.verifyJarSignature(unsigned));
        assertTrue(ApkSignature.certificateFingerprints(unsigned).isEmpty());
    }

    @Test
    public void extractsCertificateAndDetectsTampering() throws Exception {
        String bin = System.getProperty("java.home") + File.separator + "bin" + File.separator;
        File keytool = new File(bin + "keytool");
        File jarsigner = new File(bin + "jarsigner");
        File jarTool = new File(bin + "jar");
        assumeTrue("JDK signing tools are required", keytool.isFile() && jarsigner.isFile() && jarTool.isFile());

        Path dir = Files.createTempDirectory("qz-signed-test");
        Path keystore = dir.resolve("test.jks");
        Path payload = dir.resolve("payload.txt");
        Files.write(payload, "hello-qingzhou-signature".getBytes(StandardCharsets.UTF_8));
        Path unsigned = dir.resolve("unsigned.apk");
        Path signed = dir.resolve("signed.apk");

        run(keytool.getPath(), "-genkeypair", "-alias", "si-yang-me", "-keyalg", "RSA",
                "-keysize", "2048", "-validity", "1", "-storepass", "changeit",
                "-keypass", "changeit", "-dname", "CN=test", "-keystore", keystore.toString());
        run(jarTool.getPath(), "cf0", unsigned.toString(), "-C", dir.toString(), "payload.txt");
        run(jarsigner.getPath(), "-keystore", keystore.toString(), "-storepass", "changeit",
                "-signedjar", signed.toString(), unsigned.toString(), "si-yang-me");

        File apk = signed.toFile();
        assertTrue(ApkSignature.verifyJarSignature(apk));
        Set<String> fingerprints = ApkSignature.certificateFingerprints(apk);
        assertEquals(1, fingerprints.size());
        assertTrue(fingerprints.iterator().next().matches("[0-9a-f]{64}"));

        // Flip a byte inside the signed payload; digest verification must now fail.
        byte[] bytes = Files.readAllBytes(signed);
        String content = new String(bytes, StandardCharsets.ISO_8859_1);
        int at = content.indexOf("hello-qingzhou");
        assertTrue(at > 0);
        bytes[at] = (byte) 'X';
        Files.write(signed, bytes);
        assertFalse(ApkSignature.verifyJarSignature(apk));
    }

    private static void run(String... command) throws Exception {
        Process proc = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(proc.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        int code = proc.waitFor();
        assertEquals("Command failed: " + command[0] + "\n" + output, 0, code);
    }
}
