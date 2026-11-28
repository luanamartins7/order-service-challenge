package com.acme.orders;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CouponLimitApiTest {

    @Autowired
    MockMvc mvc;

    @Test
    void createsCouponWithLimits() throws Exception {
        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "LIMITS5", "percentOff": 5, "expiresAt": "2099-12-31",
                                 "maxRedemptions": 5, "maxPerCustomer": 2}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.maxRedemptions").value(5))
                .andExpect(jsonPath("$.maxPerCustomer").value(2));
    }

    @Test
    void rejectsZeroLimit() throws Exception {
        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"code": "BADLIMIT", "percentOff": 5, "expiresAt": "2099-12-31", "maxRedemptions": 0}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsOrdersOnceTotalRedemptionLimitIsReached() throws Exception {
        createCoupon("TOTAL1", "\"maxRedemptions\": 1");

        placeOrder(901, "TOTAL1").andExpect(status().isCreated());
        placeOrder(902, "TOTAL1").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void rejectsSecondOrderFromSameCustomerWhenPerCustomerLimitIsReached() throws Exception {
        createCoupon("PERCUST1", "\"maxPerCustomer\": 1");

        placeOrder(903, "PERCUST1").andExpect(status().isCreated());
        placeOrder(903, "PERCUST1").andExpect(status().isUnprocessableEntity());
        placeOrder(904, "PERCUST1").andExpect(status().isCreated());
    }

    @Test
    void cancelledOrderFreesARedemption() throws Exception {
        createCoupon("CANCELFREE", "\"maxRedemptions\": 1");

        String location = placeOrder(905, "CANCELFREE")
                .andExpect(status().isCreated())
                .andReturn().getResponse().getHeader("Location");

        placeOrder(906, "CANCELFREE").andExpect(status().isUnprocessableEntity());

        mvc.perform(post(location + "/cancel")).andExpect(status().isOk());

        placeOrder(906, "CANCELFREE").andExpect(status().isCreated());
    }

    @Test
    void allowsOrdersUpToTheTotalLimitThenRejects() throws Exception {
        createCoupon("TWICE", "\"maxRedemptions\": 2");

        placeOrder(907, "TWICE").andExpect(status().isCreated());
        placeOrder(908, "TWICE").andExpect(status().isCreated());
        placeOrder(909, "TWICE").andExpect(status().isUnprocessableEntity());
    }

    @Test
    void rejectedLimitDoesNotChangeStock() throws Exception {
        createCoupon("NOSTOCK", "\"maxRedemptions\": 1");
        placeOrder(910, "NOSTOCK").andExpect(status().isCreated());

        int stockBefore = currentStock();
        placeOrder(911, "NOSTOCK").andExpect(status().isUnprocessableEntity());

        assertEquals(stockBefore, currentStock());
    }

    @Test
    void couponWithoutLimitsIsNotRestricted() throws Exception {
        createCoupon("FREEFORALL", "");
        for (long customer = 912; customer < 915; customer++) {
            placeOrder(customer, "FREEFORALL").andExpect(status().isCreated());
        }
    }

    private int currentStock() throws Exception {
        String json = mvc.perform(get("/products/2"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.stock");
    }

    /** extraField is an optional JSON member such as {@code "maxRedemptions": 1}; pass "" for no limit. */
    private void createCoupon(String code, String extraField) throws Exception {
        String extra = extraField.isEmpty() ? "" : ", " + extraField;
        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"" + code + "\", \"percentOff\": 10, \"expiresAt\": \"2099-12-31\""
                                + extra + "}"))
                .andExpect(status().isCreated());
    }

    private ResultActions placeOrder(long customerId, String couponCode)
            throws Exception {
        return mvc.perform(post("/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"customerId\": " + customerId + ", \"items\": [{\"productId\": 2, \"quantity\": 1}], "
                        + "\"couponCode\": \"" + couponCode + "\"}"));
    }
}
