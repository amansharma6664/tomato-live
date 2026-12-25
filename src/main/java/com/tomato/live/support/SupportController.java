package com.tomato.live.support;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.tomato.live.common.ApiException;
import com.tomato.live.order.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/support")
public class SupportController {
    record Ask(@NotBlank @Size(max = 500) String question,
               @JsonProperty("order_id") Long orderId) {}
    record Answer(String answer, @JsonProperty("order_id") Long orderId, OrderStatus status,
                  @JsonProperty("delay_reason") DelayReason delayReason,
                  @JsonProperty("tools_used") Set<String> toolsUsed, String source) {}
    record Delay(@JsonProperty("order_id") Long orderId, OrderStatus status, DelayReason reason) {}

    private final SupportOrderRepository orders;
    private final LlmClient llm;

    SupportController(SupportOrderRepository orders, LlmClient llm) {
        this.orders = orders;
        this.llm = llm;
    }

    @PostMapping("/ask")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
    Answer ask(Authentication auth, @Valid @RequestBody Ask body) {
        Long user = (Long) auth.getPrincipal();
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        Order order = (body.orderId() == null
                ? orders.findFirstByCustomerIdOrderByCreatedAtDesc(user)
                : orders.findById(body.orderId()).filter(o -> admin || user.equals(o.getCustomerId())))
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "ORDER_NOT_FOUND", "Order not found"));
        DelayReason reason = reason(order);
        Set<String> used = new LinkedHashSet<>();

        // tools are bound to this one order, so the model cannot read anyone else's data
        var text = llm.ask(body.question(), name -> switch (name) {
            case "get_order_status" -> Map.of("order_id", order.getId(), "status", order.getStatus(),
                    "paid", order.isPaid(), "rider_assigned", order.getRiderId() != null, "total", order.getTotal());
            case "get_delay_reason" -> Map.of("delayed", reason != DelayReason.NONE, "reason", reason,
                    "explanation", reason.explanation);
            default -> Map.of("error", "unknown tool");
        }, used).filter(t -> !used.isEmpty() && !mentionsWrongStatus(t, order.getStatus()));

        String fallback = "Order #" + order.getId() + " is " + order.getStatus() + ". " + reason.explanation;
        return new Answer(text.orElse(fallback), order.getId(), order.getStatus(), reason, used,
                text.isPresent() ? "ai" : "rules");
    }

    @GetMapping("/delays")
    @PreAuthorize("hasRole('ADMIN')")
    List<Delay> delays() {
        return orders.findByStatusIn(List.of(OrderStatus.PLACED, OrderStatus.ACCEPTED, OrderStatus.READY,
                        OrderStatus.PICKED_UP)).stream()
                .map(o -> new Delay(o.getId(), o.getStatus(), reason(o)))
                .filter(d -> d.reason() != DelayReason.NONE).toList();
    }

    private static DelayReason reason(Order o) {
        return DelayReason.of(o.getStatus(), o.isPaid(), o.getRiderId() != null, o.getUpdatedAt(), Instant.now());
    }

    /** Safety net: reject a reply naming a status the order does not have. */
    static boolean mentionsWrongStatus(String text, OrderStatus actual) {
        return Arrays.stream(OrderStatus.values())
                .filter(s -> s != actual)
                .anyMatch(s -> text.matches("(?s).*\\b" + s.name() + "\\b.*"));
    }
}
