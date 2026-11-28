package com.acme.orders.repository;

import com.acme.orders.domain.Coupon;
import com.acme.orders.domain.Order;
import com.acme.orders.domain.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OrderRepository extends JpaRepository<Order, Long> {

    List<Order> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    long countByCouponAndStatusNot(Coupon coupon, OrderStatus status);

    long countByCouponAndCustomerIdAndStatusNot(Coupon coupon, Long customerId, OrderStatus status);
}
