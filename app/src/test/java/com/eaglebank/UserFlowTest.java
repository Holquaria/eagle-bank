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

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class UserFlowTest {

    @Autowired
    MockMvc mvc;
    @Autowired ObjectMapper om;

    private String signup(String email, String fullName) throws Exception {
        mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"fullName\":\"%s\",\"password\":\"Pass123456!\"}", email, fullName)))
                .andExpect(status().isCreated());
        return email;
    }

    private String token(String email) throws Exception {
        MvcResult res = mvc.perform(post("/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"password\":\"Pass123456!\"}", email)))
                .andExpect(status().isOk())
                .andReturn();
        return om.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void patch_self_ok_but_forbidden_for_other_and_404_for_missing() throws Exception {
        // A signs up & logs in
        String aEmail = "ua+" + UUID.randomUUID() + "@example.com";
        signup(aEmail, "User A");
        String aToken = token(aEmail);

        // B signs up
        String bEmail = "ub+" + UUID.randomUUID() + "@example.com";
        MvcResult bSignup = mvc.perform(post("/v1/users").contentType(MediaType.APPLICATION_JSON)
                        .content(String.format("{\"email\":\"%s\",\"fullName\":\"User B\",\"password\":\"Pass123456!\"}", bEmail)))
                .andExpect(status().isCreated()).andReturn();
        String bId = om.readTree(bSignup.getResponse().getContentAsString()).get("id").asText();

        // A fetches A's id via /me
        MvcResult me = mvc.perform(get("/v1/users/me").header("Authorization", "Bearer " + aToken))
                .andExpect(status().isOk()).andReturn();
        String aId = om.readTree(me.getResponse().getContentAsString()).get("id").asText();

        // A updates self -> 200
        mvc.perform(patch("/v1/users/{id}", aId)
                        .header("Authorization", "Bearer " + aToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"User A Updated\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("User A Updated"));

        // A tries to update B -> 403
        mvc.perform(patch("/v1/users/{id}", bId)
                        .header("Authorization", "Bearer " + aToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Hacked\"}"))
                .andExpect(status().isForbidden());

        // A updates missing id -> 404
        mvc.perform(patch("/v1/users/{id}", UUID.randomUUID().toString())
                        .header("Authorization", "Bearer " + aToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Nobody\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void delete_self_204_unless_has_accounts_then_409_and_forbidden_for_other() throws Exception {
        // A signs up & logs in
        String aEmail = "da+" + UUID.randomUUID() + "@example.com";
        signup(aEmail, "Del A");
        String aToken = token(aEmail);

        // Get A's id
        MvcResult me = mvc.perform(get("/v1/users/me").header("Authorization", "Bearer " + aToken))
                .andExpect(status().isOk()).andReturn();
        String aId = om.readTree(me.getResponse().getContentAsString()).get("id").asText();

        // A (no accounts) can delete -> 204
        mvc.perform(delete("/v1/users/{id}", aId).header("Authorization", "Bearer " + aToken))
                .andExpect(status().isNoContent());

        // B signs up & logs in
        String bEmail = "db+" + UUID.randomUUID() + "@example.com";
        signup(bEmail, "Del B");
        String bToken = token(bEmail);
        // Create an account for B
        mvc.perform(post("/v1/accounts")
                        .header("Authorization", "Bearer " + bToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currency\":\"GBP\"}"))
                .andExpect(status().isCreated());

        // B delete should 409
        MvcResult meB = mvc.perform(get("/v1/users/me").header("Authorization", "Bearer " + bToken))
                .andExpect(status().isOk()).andReturn();
        String bId = om.readTree(meB.getResponse().getContentAsString()).get("id").asText();

        mvc.perform(delete("/v1/users/{id}", bId).header("Authorization", "Bearer " + bToken))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail", containsString("bank accounts")));

        // C cannot delete B -> 403
        String cEmail = "dc+" + UUID.randomUUID() + "@example.com";
        signup(cEmail, "Del C");
        String cToken = token(cEmail);
        mvc.perform(delete("/v1/users/{id}", bId).header("Authorization", "Bearer " + cToken))
                .andExpect(status().isForbidden());
    }
}
