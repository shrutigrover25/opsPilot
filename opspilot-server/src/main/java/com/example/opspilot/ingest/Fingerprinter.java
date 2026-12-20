package com.example.opspilot.ingest;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Groups errors: two events with the same service, root exception type and in-app call path
 * get the same fingerprint, even when line numbers or ids in the message differ.
 */
public final class Fingerprinter {

    private static final Pattern UUID = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern HEX = Pattern.compile("\\b0x[0-9a-fA-F]+\\b|\\b[0-9a-fA-F]{16,}\\b");
    private static final Pattern QUOTED = Pattern.compile("'[^']*'|\"[^\"]*\"");
    private static final Pattern NUMBER = Pattern.compile("(?<![A-Za-z_])-?\\d+(\\.\\d+)?");

    private Fingerprinter() {
    }

    public static String fingerprint(String service, ParsedStackTrace.ExceptionInfo root,
                                     List<StackFrame> inAppFrames, int frameCount) {
        StringBuilder key = new StringBuilder(service).append('|').append(root.type());
        List<StackFrame> path = inAppFrames.stream().limit(frameCount).toList();
        if (path.isEmpty()) {
            // Nothing from the app on the stack: fall back to the top library frames and the message shape.
            root.frames().stream().limit(frameCount).forEach(f -> key.append('|').append(f.className()).append('.').append(f.method()));
            key.append('|').append(normalizeMessage(root.message()));
        } else {
            // Line numbers are left out on purpose so unrelated edits don't split one bug into two incidents.
            path.forEach(f -> key.append('|').append(f.topLevelClass()).append('.').append(f.method()));
        }
        return sha256(key.toString());
    }

    /** Replaces ids, numbers, emails and quoted values with placeholders. */
    public static String normalizeMessage(String message) {
        if (message == null) {
            return "";
        }
        String s = UUID.matcher(message).replaceAll("<uuid>");
        s = EMAIL.matcher(s).replaceAll("<email>");
        s = HEX.matcher(s).replaceAll("<hex>");
        s = QUOTED.matcher(s).replaceAll("<str>");
        s = NUMBER.matcher(s).replaceAll("<n>");
        s = s.strip();
        return s.length() > 500 ? s.substring(0, 500) : s;
    }

    private static String sha256(String value) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
