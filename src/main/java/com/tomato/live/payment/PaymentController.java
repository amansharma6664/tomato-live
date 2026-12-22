package com.tomato.live.payment;

import com.fasterxml.jackson.databind.*;
import com.tomato.live.common.ApiException;
import java.io.IOException;
import java.time.Instant;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
public class PaymentController {
    private final PaymentService service;
    private final ObjectMapper json;
    private final String secret;

    PaymentController(PaymentService service, ObjectMapper json,
                      @Value("${PAYMENT_WEBHOOK_SECRET:whsec_aiopen_r2_test}") String secret) {
        this.service = service;
        this.json = json;
        this.secret = secret;
    }

    @PostMapping("/api/payments/webhook")
    Map<String, String> webhook(@RequestHeader(value = "X-Signature", required = false) String signature,
                                @RequestBody byte[] body) throws IOException {
        // verify the raw bytes before parsing anything
        if (!SignatureVerifier.isValid(signature, body, secret, Instant.now().getEpochSecond())) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "BAD_SIGNATURE", "Invalid or expired signature");
        }
        JsonNode event;
        try {
            event = json.readTree(body);
        } catch (IOException e) {
            throw bad("Body is not valid JSON");
        }
        String id = event.path("id").asText("");
        JsonNode orderId = event.path("data").path("order_id");
        JsonNode amount = event.path("data").path("amount");
        if (id.isBlank() || !"payment.succeeded".equals(event.path("type").asText())
                || !orderId.asText().matches("\\d{1,18}") || !amount.isNumber()) {
            throw bad("Unexpected event format");
        }
        try {
            return Map.of("result", service.paymentSucceeded(id, orderId.asLong(), amount.decimalValue()));
        } catch (DataIntegrityViolationException e) {
            return Map.of("result", "duplicate"); // same event arrived twice in parallel
        }
    }

    private static ApiException bad(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "BAD_EVENT", message);
    }
}
