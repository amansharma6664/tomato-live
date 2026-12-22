package com.tomato.live.payment;

import static org.junit.jupiter.api.Assertions.*;

import java.util.HexFormat;
import org.junit.jupiter.api.Test;

class SignatureVerifierTest {
    private final byte[] body = "{\"id\":\"evt_1\"}".getBytes();

    @Test
    void acceptsGoodRejectsForgedAndOld() {
        String header = "t=1000,v1=" + HexFormat.of().formatHex(SignatureVerifier.sign("1000", body, "s"));
        assertTrue(SignatureVerifier.isValid(header, body, "s", 1000));
        assertFalse(SignatureVerifier.isValid(header, body, "wrong", 1000));
        assertFalse(SignatureVerifier.isValid(header, "{}".getBytes(), "s", 1000));
        assertFalse(SignatureVerifier.isValid(header, body, "s", 2000));
    }
}
