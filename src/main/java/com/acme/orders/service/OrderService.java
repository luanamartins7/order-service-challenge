package com.acme.orders.service;

import com.acme.orders.domain.Coupon;
import com.acme.orders.domain.Order;
import com.acme.orders.domain.OrderItem;
import com.acme.orders.domain.OrderStatus;
import com.acme.orders.domain.Product;
import com.acme.orders.repository.CouponRepository;
import com.acme.orders.repository.OrderRepository;
import com.acme.orders.repository.ProductRepository;
import com.acme.orders.web.dto.CreateOrderRequest;
import com.acme.orders.web.dto.OrderItemRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final CouponRepository couponRepository;
    private final PricingService pricingService;

    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        CouponRepository couponRepository,
                        PricingService pricingService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.couponRepository = couponRepository;
        this.pricingService = pricingService;
    }

    @Transactional
    public Order create(CreateOrderRequest request) {
        Order order = new Order(request.customerId());

        for (OrderItemRequest itemRequest : request.items()) {
            Product product = productRepository.findById(itemRequest.productId()).orElseThrow();

            if (product.getStock() < itemRequest.quantity()) {
                throw new BusinessException("Insufficient stock for product " + product.getSku());
            }
            product.setStock(product.getStock() - itemRequest.quantity());

            order.addItem(new OrderItem(product, itemRequest.quantity()));
        }

        if (request.couponCode() != null && !request.couponCode().isBlank()) {
            String code = Coupon.normalizeCode(request.couponCode());
            Coupon coupon = couponRepository.findByCodeForUpdate(code)
                    .orElseThrow(() -> new NotFoundException("Coupon not found: " + code));
            pricingService.validate(coupon);
            if (!pricingService.appliesTo(order, coupon)) {
                throw new BusinessException("Coupon " + code + " does not apply to any product in this order");
            }
            checkUsageLimits(coupon, request.customerId());
            order.setCoupon(coupon);
            order.setDiscount(pricingService.discountFor(order, coupon));
        }

        Order saved = orderRepository.save(order);
        log.info("Order {} created for customer {}", saved.getId(), saved.getCustomerId());
        return saved;
    }

    /**
     * Rejects the coupon once it has reached its total or per-customer limit. Cancelled orders do not count,
     * so cancelling an order frees its redemption again. Called while the coupon row is locked.
     */
    private void checkUsageLimits(Coupon coupon, Long customerId) {
        if (coupon.getMaxRedemptions() != null
                && orderRepository.countByCouponAndStatusNot(coupon, OrderStatus.CANCELLED) >= coupon.getMaxRedemptions()) {
            throw new BusinessException("Coupon " + coupon.getCode() + " has reached its usage limit");
        }
        if (coupon.getMaxPerCustomer() != null
                && orderRepository.countByCouponAndCustomerIdAndStatusNot(coupon, customerId, OrderStatus.CANCELLED)
                >= coupon.getMaxPerCustomer()) {
            throw new BusinessException("Coupon " + coupon.getCode() + " has already been used the maximum number of times by this customer");
        }
    }

    public Order get(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Order not found: " + id));
    }

    public List<Order> listByCustomer(Long customerId) {
        return orderRepository.findByCustomerIdOrderByCreatedAtDesc(customerId);
    }

    public Order cancel(Long id) {
        Order order = get(id);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new BusinessException("Order " + id + " is already cancelled");
        }

        order.setStatus(OrderStatus.CANCELLED);
        orderRepository.save(order);

        restoreStock(order);

        log.info("Order {} cancelled", id);
        return order;
    }

    @Transactional
    public void restoreStock(Order order) {
        for (OrderItem item : order.getItems()) {
            Product product = item.getProduct();
            product.setStock(product.getStock() + item.getQuantity());
        }
    }
}
