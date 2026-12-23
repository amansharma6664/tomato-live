package com.tomato.live.dispatch;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "offers")
public class Offer {
    public enum Status { PENDING, ACCEPTED, EXPIRED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    private Long orderId;
    private Long riderId;
    @Enumerated(EnumType.STRING)
    private Status status = Status.PENDING;
    private Instant expiresAt;

    protected Offer() {}

    Offer(Long orderId, Long riderId, Instant expiresAt) {
        this.orderId = orderId;
        this.riderId = riderId;
        this.expiresAt = expiresAt;
    }

    public Long getId() { return id; }
    public Long getOrderId() { return orderId; }
    public Long getRiderId() { return riderId; }
    public Instant getExpiresAt() { return expiresAt; }
}
