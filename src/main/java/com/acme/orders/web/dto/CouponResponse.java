package com.acme.orders.web.dto;

import com.acme.orders.domain.Coupon;

import java.time.LocalDate;

public record CouponResponse(
        Long id,
        String code,
        int percentOff,
        LocalDate expiresAt,
        Long productId,
        String productSku,
        Integer maxRedemptions,
        Integer maxPerCustomer
) {

    public static CouponResponse from(Coupon c) {
        return new CouponResponse(
                c.getId(),
                c.getCode(),
                c.getPercentOff(),
                c.getExpiresAt(),
                c.isProductScoped() ? c.getProduct().getId() : null,
                c.isProductScoped() ? c.getProduct().getSku() : null,
                c.getMaxRedemptions(),
                c.getMaxPerCustomer());
    }
}
