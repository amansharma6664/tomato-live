package com.tomato.live.order;

import jakarta.persistence.Embeddable;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;

@Embeddable
public record Item(@NotBlank @Size(max = 100) String name,
                   @Min(1) @Max(50) int qty,
                   @NotNull @Positive @Digits(integer = 6, fraction = 2) BigDecimal price) {}
