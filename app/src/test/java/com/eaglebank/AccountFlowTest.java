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

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AccountFlowTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;

    @Test
    void create_account_returns_201_and_response_body() throws Exception {
        // --- Sign up a user ---
        String email = "acct+" + UUID.randomUUID() + "@example.com";
        String signupBody = String.format(
                "{ \"email\":\"%s\", \"fullName\":\"Acct User\", \"password\":\"Pass123456!\" }", email);

        mvc.perform(post("/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody))
                .andExpect(status().isCreated());

        // --- Login to get JWT ---
        String loginBody = String.format("{ \"email\":\"%s\", \"password\":\"Pass123456!\" }", email);
        MvcResult login = mvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();

        String token = om.readTree(login.getResponse().getContentAsString()).get("token").asText();

        // --- Create an account ---
        mvc.perform(post("/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + token)
                        .content("{ \"currency\":\"GBP\" }"))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/v1/accounts/.+")))
                .andExpect(jsonPath("$.id").exists())
                .andExpect(jsonPath("$.accountNumber", matchesPattern("^EB\\d{16}$")))
                .andExpect(jsonPath("$.currency").value("GBP"))
                // If this ever fails as 0.0, switch to:  .andExpect(jsonPath("$.balance").value(0.0))
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    void create_account_without_token_returns_401() throws Exception {
        mvc.perform(post("/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"currency\":\"GBP\" }"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void list_accounts_returns_only_mine() throws Exception {
        // sign up + login
        String email = "list+" + java.util.UUID.randomUUID() + "@example.com";
        mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"fullName\":\"List User\",\"password\":\"Pass123456!\"}", email)))
                .andExpect(status().isCreated());

        MvcResult login = mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"Pass123456!\"}", email)))
                .andExpect(status().isOk()).andReturn();
        String token = om.readTree(login.getResponse().getContentAsString()).get("token").asText();

        // create one account
        mvc.perform(post("/v1/accounts").contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + token)
                        .content("{\"currency\":\"GBP\"}"))
                .andExpect(status().isCreated());

        // list -> exactly 1, belongs to me
        mvc.perform(get("/v1/accounts").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].currency").value("GBP"))
                .andExpect(jsonPath("$[0].accountNumber", matchesPattern("^EB\\d{16}$")));
    }
}
