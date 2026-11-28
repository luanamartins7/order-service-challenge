package com.acme.orders.service;

import com.acme.orders.domain.Coupon;
import com.acme.orders.domain.Order;
import com.acme.orders.domain.OrderItem;
import com.acme.orders.domain.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PricingServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 27);
    private static final LocalDate FUTURE = TODAY.plusYears(1);

    private PricingService pricing;

    private Product notebook;
    private Product mouse;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(TODAY.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC);
        pricing = new PricingService(clock);

        // Ids are normally assigned by the database; product coupons match on id.
        notebook = product(1L, "NB-001", "100.00");
        mouse = product(2L, "MS-002", "50.00");
    }

    // ---- whole-purchase coupons (existing behavior) ----

    @Test
    void wholePurchaseCouponDiscountsTheSubtotal() {
        Order order = order(item(mouse, 4)); // 200.00
        Coupon coupon = new Coupon("WELCOME10", 10, FUTURE);

        assertThat(pricing.appliesTo(order, coupon)).isTrue();
        assertThat(pricing.discountFor(order, coupon)).isEqualByComparingTo("20.00");
    }

    // ---- product-scoped coupons ----

    @Test
    void productCouponDiscountsOnlyThatProductsLines() {
        Order order = order(item(notebook, 2), item(mouse, 1)); // subtotal 250.00, mouse line 50.00
        Coupon coupon = new Coupon("MOUSE10", 10, FUTURE, mouse);

        assertThat(pricing.appliesTo(order, coupon)).isTrue();
        assertThat(pricing.discountFor(order, coupon)).isEqualByComparingTo("5.00");
    }

    @Test
    void productCouponSumsEveryLineOfThatProduct() {
        // The same product can appear on two lines of one order; both count toward the base.
        Order order = order(item(mouse, 1), item(notebook, 1), item(mouse, 3)); // mouse lines: 50 + 150 = 200
        Coupon coupon = new Coupon("MOUSE25", 25, FUTURE, mouse);

        assertThat(pricing.discountFor(order, coupon)).isEqualByComparingTo("50.00");
    }

    @Test
    void productCouponDoesNotApplyWhenProductIsNotInOrder() {
        Order order = order(item(notebook, 1));
        Coupon coupon = new Coupon("MOUSE10", 10, FUTURE, mouse);

        assertThat(pricing.appliesTo(order, coupon)).isFalse();
    }

    @Test
    void productCouponAtFullPercentEqualsTheProductLinesOnly() {
        Order order = order(item(notebook, 1), item(mouse, 2)); // mouse lines: 100.00
        Coupon coupon = new Coupon("MOUSEFREE", 100, FUTURE, mouse);

        assertThat(pricing.discountFor(order, coupon)).isEqualByComparingTo("100.00");
    }

    @Test
    void productCouponRoundsHalfEvenToCents() {
        // 10.05 * 1 at 50% = 5.025 -> HALF_EVEN -> 5.02
        Product cheap = product(3L, "CH-003", "10.05");
        Order order = order(item(cheap, 1));
        Coupon coupon = new Coupon("CHEAP50", 50, FUTURE, cheap);

        assertThat(pricing.discountFor(order, coupon)).isEqualByComparingTo("5.02");
    }

    @Test
    void productCouponIsNotAppliedToOtherProductsWithTheSameSku() {
        // Matching is by product identity (id), not by name or sku.
        Product lookalike = product(99L, "MS-002", "50.00");
        Order order = order(item(lookalike, 2));
        Coupon coupon = new Coupon("MOUSE10", 10, FUTURE, mouse);

        assertThat(pricing.appliesTo(order, coupon)).isFalse();
    }

    // ---- expiration (shared by both kinds of coupon) ----

    @Test
    void validateAcceptsProductCouponExpiringTomorrow() {
        Coupon coupon = new Coupon("MOUSE10", 10, TODAY.plusDays(1), mouse);

        pricing.validate(coupon); // no exception
    }

    @Test
    void validateRejectsExpiredProductCoupon() {
        Coupon coupon = new Coupon("MOUSEOLD", 10, TODAY.minusDays(1), mouse);

        assertThatThrownBy(() -> pricing.validate(coupon))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("MOUSEOLD is expired");
    }

    // ---- helpers ----

    private static Product product(Long id, String sku, String price) {
        Product p = new Product(sku, sku, new BigDecimal(price), 100);
        ReflectionTestUtils.setField(p, "id", id);
        return p;
    }

    private static OrderItem item(Product product, int quantity) {
        return new OrderItem(product, quantity);
    }

    private static Order order(OrderItem... items) {
        Order order = new Order(1L);
        for (OrderItem item : items) {
            order.addItem(item);
        }
        return order;
    }
}
