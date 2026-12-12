package com.niteshmishra.payflow.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityTest {

    static {
        System.setProperty("user.timezone", "UTC");
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("UTC"));
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void createPayment_withoutApiKey_returns401() throws Exception {
        String requestBody = """
                {
                    "amount": 100,
                    "currency": "INR",
                    "idempotencyKey": "security_test_1"
                }
                """;

        mockMvc.perform(post("/api/payments")
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void createPayment_withInvalidApiKey_returns401() throws Exception {
        String requestBody = """
                {
                    "amount": 100,
                    "currency": "INR",
                    "idempotencyKey": "security_test_2"
                }
                """;

        mockMvc.perform(post("/api/payments")
                        .header("X-API-KEY", "this_key_does_not_exist")
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminLogin_withValidCredentials_returns200() throws Exception {
        String requestBody = """
                {
                    "username": "admin",
                    "password": "admin123"
                }
                """;

        mockMvc.perform(post("/api/admin/login")
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isOk());
    }

    @Test
    void adminLogin_withInvalidCredentials_returns401() throws Exception {
        String requestBody = """
                {
                    "username": "admin",
                    "password": "wrongpassword"
                }
                """;

        mockMvc.perform(post("/api/admin/login")
                        .contentType("application/json")
                        .content(requestBody))
                .andExpect(status().isUnauthorized());
    }
}