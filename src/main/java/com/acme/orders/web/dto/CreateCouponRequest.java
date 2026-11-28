package com.acme.orders.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

/**
 * productId null creates a coupon for the whole purchase; otherwise it applies only to that product.
 * maxRedemptions and maxPerCustomer are optional; null (or omitted) means no limit.
 */
public record CreateCouponRequest(
        @NotBlank String code,
        @Min(1) @Max(100) int percentOff,
        @NotNull LocalDate expiresAt,
        Long productId,
        @Min(1) Integer maxRedemptions,
        @Min(1) Integer maxPerCustomer
) {
}
