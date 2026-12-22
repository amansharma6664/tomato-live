package com.tomato.live.payment;

import jakarta.persistence.*;
import java.time.Instant;
import org.springframework.data.domain.Persistable;

/** One row per processed event. The primary key blocks double processing. */
@Entity
public class PaymentEvent implements Persistable<String> {
    @Id
    private String id;
    private Long orderId;
    private Instant receivedAt = Instant.now();

    protected PaymentEvent() {}

    PaymentEvent(String id, Long orderId) {
        this.id = id;
        this.orderId = orderId;
    }

    @Override public String getId() { return id; }
    @Override public boolean isNew() { return true; } // always INSERT, never overwrite
}
