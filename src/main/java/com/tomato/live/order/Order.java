package com.tomato.live.order;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.*;

@Entity
@Table(name = "orders",
        uniqueConstraints = @UniqueConstraint(columnNames = {"customerId", "idempotencyKey"}))
public class Order {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Version
    private long version; // stops two parallel updates from both winning
    private Long customerId;
    private Long restaurantId;
    private Long riderId;
    @Enumerated(EnumType.STRING)
    private OrderStatus status = OrderStatus.PLACED;
    @Column(precision = 12, scale = 2)
    private BigDecimal total;
    private boolean paid;
    private Double dropLat;
    private Double dropLng;
    private String idempotencyKey;
    private String requestHash;
    private Instant createdAt = Instant.now();
    private Instant updatedAt = Instant.now();
    @ElementCollection(fetch = FetchType.EAGER)
    private List<Item> items = new ArrayList<>();

    protected Order() {}

    Order(Long customerId, Long restaurantId, List<Item> items, Double dropLat, Double dropLng,
          String idempotencyKey, String requestHash) {
        this.customerId = customerId;
        this.restaurantId = restaurantId;
        this.items = new ArrayList<>(items);
        this.total = items.stream().map(i -> i.price().multiply(BigDecimal.valueOf(i.qty())))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        this.dropLat = dropLat;
        this.dropLng = dropLng;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
    }

    public void markPaid() { paid = true; updatedAt = Instant.now(); }
    void moveTo(OrderStatus next) { status = next; updatedAt = Instant.now(); }
    public Long getId() { return id; }
    public Long getCustomerId() { return customerId; }
    public Long getRestaurantId() { return restaurantId; }
    public Long getRiderId() { return riderId; }
    public OrderStatus getStatus() { return status; }
    public BigDecimal getTotal() { return total; }
    public boolean isPaid() { return paid; }
    public Double getDropLat() { return dropLat; }
    public Double getDropLng() { return dropLng; }
    public String getRequestHash() { return requestHash; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public List<Item> getItems() { return items; }
}
