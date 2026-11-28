package com.acme.orders.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class CouponTest {

    @Test
    void normalizeCodeTrimsAndUpperCases() {
        assertThat(Coupon.normalizeCode("  mouse10 ")).isEqualTo("MOUSE10");
    }

    @Test
    void couponWithoutProductIsNotProductScoped() {
        Coupon coupon = new Coupon("WELCOME10", 10, LocalDate.of(2099, 12, 31));

        assertThat(coupon.isProductScoped()).isFalse();
        assertThat(coupon.getProduct()).isNull();
    }

    @Test
    void couponWithProductIsProductScoped() {
        Product mouse = new Product("MS-002", "Mouse", new BigDecimal("150.00"), 50);
        Coupon coupon = new Coupon("MOUSE10", 10, LocalDate.of(2099, 12, 31), mouse);

        assertThat(coupon.isProductScoped()).isTrue();
        assertThat(coupon.getProduct()).isSameAs(mouse);
    }

    @Test
    void couponWithoutLimitsHasNoLimits() {
        Coupon coupon = new Coupon("WELCOME10", 10, LocalDate.of(2099, 12, 31));

        assertThat(coupon.getMaxRedemptions()).isNull();
        assertThat(coupon.getMaxPerCustomer()).isNull();
    }

    @Test
    void couponKeepsItsLimits() {
        Coupon coupon = new Coupon("ONCE10", 10, LocalDate.of(2099, 12, 31), null, 100, 1);

        assertThat(coupon.getMaxRedemptions()).isEqualTo(100);
        assertThat(coupon.getMaxPerCustomer()).isEqualTo(1);
    }
}
