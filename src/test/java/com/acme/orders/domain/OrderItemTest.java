package com.acme.orders.domain;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class OrderItemTest {

    @Test
    void lineTotalUsesThePriceAtPurchaseNotTheCurrentPrice() {
        Product product = new Product("KB-003", "Keyboard", new BigDecimal("350.00"), 5);
        OrderItem item = new OrderItem(product, 2);

        product.setPrice(new BigDecimal("999.00")); // price changed after the purchase

        assertThat(item.lineTotal()).isEqualByComparingTo("700.00");
    }
}
