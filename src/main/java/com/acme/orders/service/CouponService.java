package com.acme.orders.service;

import com.acme.orders.domain.Coupon;
import com.acme.orders.domain.Product;
import com.acme.orders.repository.CouponRepository;
import com.acme.orders.repository.ProductRepository;
import com.acme.orders.web.dto.CreateCouponRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Service
public class CouponService {

    private final CouponRepository couponRepository;
    private final ProductRepository productRepository;
    private final Clock clock;

    public CouponService(CouponRepository couponRepository, ProductRepository productRepository, Clock clock) {
        this.couponRepository = couponRepository;
        this.productRepository = productRepository;
        this.clock = clock;
    }

    public List<Coupon> list() {
        return couponRepository.findAll();
    }

    @Transactional
    public Coupon create(CreateCouponRequest request) {
        String code = Coupon.normalizeCode(request.code());
        if (couponRepository.existsByCode(code)) {
            throw new BusinessException("Coupon code already exists: " + code);
        }
        // Same rule as PricingService.validate: a coupon is expired once its expiry date has passed.
        if (!request.expiresAt().isAfter(LocalDate.now(clock))) {
            throw new BusinessException("Coupon " + code + " must expire after today");
        }

        Product product = null;
        if (request.productId() != null) {
            product = productRepository.findById(request.productId())
                    .orElseThrow(() -> new NotFoundException("Product not found: " + request.productId()));
        }
        return couponRepository.save(new Coupon(code, request.percentOff(), request.expiresAt(), product,
                request.maxRedemptions(), request.maxPerCustomer()));
    }
}
