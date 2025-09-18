package com.eaglebank;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class AuthFlowTest {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;

    @Test
    void signup_login_me_happy_path() throws Exception {
        String email = "e2e+" + UUID.randomUUID() + "@example.com";

        // 1) Signup
        String signupBody = """
          { "email":"%s", "fullName":"Eve Example", "password":"StrongPass123!" }
        """.formatted(email);

        mvc.perform(post("/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupBody))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email));

        // 2) Login
        String loginBody = """
          { "email":"%s", "password":"StrongPass123!" }
        """.formatted(email);

        var login = mvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists())
                .andReturn();

        String token = om.readTree(login.getResponse().getContentAsString()).get("token").asText();
        assertThat(token).isNotBlank();

        // 3) /me
        var me = mvc.perform(get("/v1/users/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.fullName").value("Eve Example"))
                .andReturn();

        JsonNode meJson = om.readTree(me.getResponse().getContentAsString());
        assertThat(meJson.hasNonNull("id")).isTrue();
    }

    @Test
    void protected_route_without_token_is_401() throws Exception {
        mvc.perform(get("/v1/users/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_with_wrong_password_returns_401() throws Exception {
        String email = "e2e-wrongpass+" + UUID.randomUUID() + "@example.com";

        // signup
        mvc.perform(post("/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
              { "email":"%s", "fullName":"Eve Example", "password":"CorrectPass123!" }
            """.formatted(email)))
                .andExpect(status().isCreated());

        // wrong password
        mvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
              { "email":"%s", "password":"NopeWrong!" }
            """.formatted(email)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void duplicate_email_returns_409() throws Exception {
        String email = "dup+" + java.util.UUID.randomUUID() + "@example.com";

        String body = """
      { "email":"%s", "fullName":"Dup User", "password":"StrongPass123!" }
    """.formatted(email);

        // First signup should succeed
        mvc.perform(post("/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", org.hamcrest.Matchers.matchesPattern(".*/v1/users/.+")));

        // Second signup with same email should hit unique constraint -> mapped to 409 Conflict
        mvc.perform(post("/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
              { "email":"%s", "fullName":"Dup User", "password":"StrongPass123!" }
            """.formatted(email)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflict"))
                .andExpect(jsonPath("$.detail").value(
                        org.hamcrest.Matchers.containsString("Email already in use")
                ));
    }

    @Test
    void get_user_by_id_returns_200_for_self_and_403_for_other() throws Exception {
        // create user A
        String aEmail = "a+" + UUID.randomUUID() + "@example.com";
        String aSignupBody = String.format(
                "{ \"email\":\"%s\", \"fullName\":\"User A\", \"password\":\"Pass123456!\" }", aEmail);

        MvcResult aSignup = mvc.perform(post("/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(aSignupBody))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/v1/users/.+")))
                .andReturn(); // <-- ensures type is MvcResult

        String aId = om.readTree(aSignup.getResponse().getContentAsString()).get("id").asText();

        // login as A
        String aLoginBody = String.format("{ \"email\":\"%s\", \"password\":\"Pass123456!\" }", aEmail);
        MvcResult aLogin = mvc.perform(post("/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(aLoginBody))
                .andExpect(status().isOk())
                .andReturn();

        String aToken = om.readTree(aLogin.getResponse().getContentAsString()).get("token").asText();

        // GET self by id -> 200
        mvc.perform(get("/v1/users/{id}", aId)
                        .header("Authorization", "Bearer " + aToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(aId));

        // create user B
        String bEmail = "b+" + UUID.randomUUID() + "@example.com";
        String bSignupBody = String.format(
                "{ \"email\":\"%s\", \"fullName\":\"User B\", \"password\":\"Pass123456!\" }", bEmail);

        MvcResult bSignup = mvc.perform(post("/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(bSignupBody))
                .andExpect(status().isCreated())
                .andReturn();

        String bId = om.readTree(bSignup.getResponse().getContentAsString()).get("id").asText();

        // as A, try to GET B -> 403
        mvc.perform(get("/v1/users/{id}", bId)
                        .header("Authorization", "Bearer " + aToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void get_account_by_id_returns_200_for_owner_and_403_for_other_and_404_for_missing() throws Exception {
        // User A: signup + login
        String aEmail = "aaa" + java.util.UUID.randomUUID() + "@example.com";
        mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"fullName\":\"Aaa\",\"password\":\"Pass123456!\"}", aEmail)))
                .andExpect(status().isCreated());
        var aLogin = mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"Pass123456!\"}", aEmail)))
                .andExpect(status().isOk()).andReturn();
        String aToken = om.readTree(aLogin.getResponse().getContentAsString()).get("token").asText();

        // Create account for A
        MvcResult aAcct = mvc.perform(post("/v1/accounts")
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("Authorization", "Bearer " + aToken)
                        .content("{\"currency\":\"GBP\"}"))
                .andDo(print())
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", matchesPattern(".*/v1/accounts/.+")))
                .andReturn();
        String accountId = om.readTree(aAcct.getResponse().getContentAsString()).get("id").asText();

        // User B: signup + login
        String bEmail = "bbb" + java.util.UUID.randomUUID() + "@example.com";
        mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"fullName\":\"Bbb\",\"password\":\"Pass123456!\"}", bEmail)))
                .andExpect(status().isCreated());
        var bLogin = mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"Pass123456!\"}", bEmail)))
                .andExpect(status().isOk()).andReturn();
        String bToken = om.readTree(bLogin.getResponse().getContentAsString()).get("token").asText();

        // Owner can fetch -> 200
        mvc.perform(get("/v1/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + aToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(accountId));

        // Other user -> 403
        mvc.perform(get("/v1/accounts/{id}", accountId)
                        .header("Authorization", "Bearer " + bToken))
                .andExpect(status().isForbidden());

        // Missing id -> 404
        mvc.perform(get("/v1/accounts/{id}", java.util.UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + aToken))
                .andExpect(status().isNotFound());
    }
}
