package com.rationtrack;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** Needs an empty PostgreSQL database (see README). */
@SpringBootTest(properties = {"app.jwt-secret=test-secret-test-secret-test-secret", "app.demo-data=true", "app.admin-password=officer-pass-1"})
@AutoConfigureMockMvc
class ApiTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired RationService service;
    @Autowired UserRepo users;
    @Autowired ItemRepo items;
    @Autowired StockRepo stocks;

    String token(String user, String pass) throws Exception {
        var body = mvc.perform(post("/api/login").contentType("application/json")
            .content("{\"username\":\"" + user + "\",\"password\":\"" + pass + "\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(body).get("token").asText();
    }

    @Test void rolesAreEnforced() throws Exception {
        mvc.perform(get("/api/complaints")).andExpect(status().isUnauthorized());
        String card = token("card1001", "demo-pass-123");
        mvc.perform(get("/api/dashboard").header("Authorization", card)).andExpect(status().isForbidden());
        mvc.perform(get("/api/dashboard").header("Authorization", token("officer", "officer-pass-1"))).andExpect(status().isOk());
    }

    @Test void complaintCanBeFiledButNotClosedByShop() throws Exception {
        var body = mvc.perform(post("/api/complaints").header("Authorization", token("card1001", "demo-pass-123"))
            .contentType("application/json").content("{\"subject\":\"Short weight\",\"description\":\"Got less rice\"}"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        long id = json.readTree(body).get("id").asLong();
        mvc.perform(patch("/api/complaints/" + id).header("Authorization", token("shopkeeper", "demo-pass-123"))
            .contentType("application/json").content("{\"status\":\"RESOLVED\"}")).andExpect(status().isForbidden());
    }

    @Test void simultaneousIssuesNeverExceedQuota() throws Exception {
        AppUser keeper = users.findByUsername("shopkeeper").orElseThrow();
        AppUser card = users.findByUsername("card1001").orElseThrow();
        Item rice = items.findAll().stream().filter(i -> i.name.equals("Rice")).findFirst().orElseThrow();
        var pool = Executors.newFixedThreadPool(4);
        var tasks = java.util.stream.IntStream.range(0, 4).<Callable<Boolean>>mapToObj(n -> () -> {
            try { service.issue(keeper, card, rice, BigDecimal.TEN); return true; }
            catch (org.springframework.web.server.ResponseStatusException e) { return false; }
        }).toList();
        int ok = 0;
        for (var f : pool.invokeAll(tasks)) if (f.get()) ok++;
        pool.shutdown();
        assertEquals(2, ok, "20 kg quota allows exactly two issues of 10 kg");
    }
}
