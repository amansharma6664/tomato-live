package com.tomato.live.support;

import com.tomato.live.order.*;
import java.util.*;
import org.springframework.data.repository.Repository;

public interface SupportOrderRepository extends Repository<Order, Long> {
    Optional<Order> findById(Long id);
    Optional<Order> findFirstByCustomerIdOrderByCreatedAtDesc(Long customerId);
    List<Order> findByStatusIn(List<OrderStatus> statuses);
}
