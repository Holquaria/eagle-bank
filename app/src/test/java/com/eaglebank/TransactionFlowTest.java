package com.eaglebank;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class TransactionFlowTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;

    private String signup(String email) throws Exception {
        mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"fullName\":\"TxUser\",\"password\":\"Pass123456!\"}", email)))
                .andExpect(status().isCreated());
        return email;
    }

    private String loginToken(String email) throws Exception {
        MvcResult res = mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"Pass123456!\"}", email)))
                .andExpect(status().isOk())
                .andReturn();
        return om.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private String createAccount(String token, String currency) throws Exception {
        MvcResult res = mvc.perform(post("/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + token)
                        .content(String.format("{\"currency\":\"%s\"}", currency)))
                .andExpect(status().isCreated())
                .andReturn();
        return om.readTree(res.getResponse().getContentAsString()).get("id").asText();
    }

    @Test
    void list_transactions_shows_latest_first_and_enforces_ownership() throws Exception {
        // User A: signup + login + account
        String aEmail = "txa+" + UUID.randomUUID() + "@example.com";
        signup(aEmail);
        String aToken = loginToken(aEmail);
        String accountId = createAccount(aToken, "GBP");

        // Two transactions: deposit 50, withdraw 20
        mvc.perform(post("/v1/accounts/{id}/transactions", accountId)
                        .header("Authorization", "Bearer " + aToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"deposit\",\"amount\":50.00}"))
                .andExpect(status().isCreated());

        mvc.perform(post("/v1/accounts/{id}/transactions", accountId)
                        .header("Authorization", "Bearer " + aToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"withdrawal\",\"amount\":20.00}"))
                .andExpect(status().isCreated());

        // List -> newest first (withdrawal), then deposit
        mvc.perform(get("/v1/accounts/{id}/transactions", accountId)
                        .header("Authorization", "Bearer " + aToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", is(2)))
                .andExpect(jsonPath("$[0].type").value("WITHDRAWAL"))
                .andExpect(jsonPath("$[0].amount").value(20.0))
                .andExpect(jsonPath("$[1].type").value("DEPOSIT"))
                .andExpect(jsonPath("$[1].amount").value(50.0));

        // User B cannot list A's transactions -> 403
        String bEmail = "txb+" + UUID.randomUUID() + "@example.com";
        signup(bEmail);
        String bToken = loginToken(bEmail);

        mvc.perform(get("/v1/accounts/{id}/transactions", accountId)
                        .header("Authorization", "Bearer " + bToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void list_transactions_for_missing_account_returns_404() throws Exception {
        String email = "txmissing+" + UUID.randomUUID() + "@example.com";
        signup(email);
        String token = loginToken(email);

        mvc.perform(get("/v1/accounts/{id}/transactions", UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isNotFound());
    }
}
