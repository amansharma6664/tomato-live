package com.tomato.live.order;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
    Optional<Order> findByCustomerIdAndIdempotencyKey(Long customerId, String idempotencyKey);
}
