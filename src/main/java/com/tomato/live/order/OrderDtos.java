package com.tomato.live.order;

import com.fasterxml.jackson.annotation.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

final class OrderDtos {
    record Point(@NotNull @Min(-90) @Max(90) Double lat, @NotNull @Min(-180) @Max(180) Double lng) {}

    record Create(@JsonProperty("restaurant_id") @JsonAlias("restaurantId") @NotNull Long restaurantId,
                  @NotEmpty @Size(max = 50) List<@Valid @NotNull Item> items,
                  @Valid Point delivery) {}

    record StatusChange(@NotNull OrderStatus status) {}

    record View(Long id, OrderStatus status, BigDecimal total, boolean paid,
                @JsonProperty("customer_id") Long customerId,
                @JsonProperty("restaurant_id") Long restaurantId,
                @JsonProperty("rider_id") Long riderId,
                List<Item> items,
                @JsonProperty("created_at") Instant createdAt,
                @JsonProperty("updated_at") Instant updatedAt) {
        static View of(Order o) {
            return new View(o.getId(), o.getStatus(), o.getTotal(), o.isPaid(), o.getCustomerId(),
                    o.getRestaurantId(), o.getRiderId(), o.getItems(), o.getCreatedAt(), o.getUpdatedAt());
        }
    }
}
