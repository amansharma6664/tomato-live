package com.tomato.live.payment;

import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** Checks X-Signature: t=<unix seconds>,v1=<hex HMAC-SHA256(secret, "t.rawBody")> */
final class SignatureVerifier {
    private static final long TOLERANCE_SECONDS = 300;

    static boolean isValid(String header, byte[] body, String secret, long now) {
        if (header == null) return false;
        String t = null, v1 = null;
        for (String part : header.split(",")) {
            String p = part.trim();
            if (p.startsWith("t=")) t = p.substring(2);
            if (p.startsWith("v1=")) v1 = p.substring(3);
        }
        if (t == null || v1 == null) return false;
        try {
            long sent = Long.parseLong(t);
            if (sent < now - TOLERANCE_SECONDS || sent > now + TOLERANCE_SECONDS) return false;
            // constant-time comparison
            return MessageDigest.isEqual(sign(t, body, secret), HexFormat.of().parseHex(v1));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    static byte[] sign(String t, byte[] body, String secret) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            mac.update((t + ".").getBytes(StandardCharsets.UTF_8));
            return mac.doFinal(body);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
