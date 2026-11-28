package com.acme.orders;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class CouponApiTest {

    @Autowired
    MockMvc mvc;

    private static final String FUTURE = LocalDate.now().plusYears(1).toString();

    @Test
    void createsWholePurchaseAndProductCoupons() throws Exception {
        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": " whole25 ", "percentOff": 25, "expiresAt": "%s" }
                                """.formatted(FUTURE)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("WHOLE25"))
                .andExpect(jsonPath("$.productId").doesNotExist())
                .andExpect(jsonPath("$.maxRedemptions").doesNotExist())
                .andExpect(jsonPath("$.maxPerCustomer").doesNotExist());

        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "KB30", "percentOff": 30, "expiresAt": "%s", "productId": 3 }
                                """.formatted(FUTURE)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.productId").value(3))
                .andExpect(jsonPath("$.productSku").value("KB-003"));

        mvc.perform(get("/coupons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'KB30')]").exists());
    }

    @Test
    void createsCouponWithUsageLimitsAndListsThem() throws Exception {
        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "LISTED", "percentOff": 15, "expiresAt": "%s",
                                  "maxRedemptions": 50, "maxPerCustomer": 3 }
                                """.formatted(FUTURE)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.maxRedemptions").value(50))
                .andExpect(jsonPath("$.maxPerCustomer").value(3));

        mvc.perform(get("/coupons"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.code == 'LISTED')].maxRedemptions").value(50))
                .andExpect(jsonPath("$[?(@.code == 'LISTED')].maxPerCustomer").value(3));
    }

    @Test
    void rejectsDuplicateCode() throws Exception {
        String body = """
                { "code": "DUPE50", "percentOff": 50, "expiresAt": "%s" }
                """.formatted(FUTURE);

        mvc.perform(post("/coupons").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated());
        mvc.perform(post("/coupons").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void rejectsUnknownProduct() throws Exception {
        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "NOPROD", "percentOff": 10, "expiresAt": "%s", "productId": 999999 }
                                """.formatted(FUTURE)))
                .andExpect(status().isNotFound());
    }

    @Test
    void rejectsExpiryDateThatHasPassed() throws Exception {
        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "OLDONE", "percentOff": 10, "expiresAt": "%s" }
                                """.formatted(LocalDate.now().minusDays(1))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void rejectsLimitBelowOne() throws Exception {
        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "NOLIMIT", "percentOff": 10, "expiresAt": "%s", "maxPerCustomer": 0 }
                                """.formatted(FUTURE)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void rejectsPercentOutOfRange() throws Exception {
        mvc.perform(post("/coupons")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "code": "BIG", "percentOff": 0, "expiresAt": "%s" }
                                """.formatted(FUTURE)))
                .andExpect(status().isBadRequest());
    }
}
