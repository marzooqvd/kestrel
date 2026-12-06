package com.example.shop.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import com.example.shop.IntegrationTest;

import jakarta.servlet.http.Cookie;

class AdminUserIntegrationTest extends IntegrationTest {
    private Login admin;

    @BeforeEach
    void setUp() throws Exception {
        admin = signUp(UserRole.ADMIN);
    }

    @Test
    void adminCreatesListsAndFiltersUsers() throws Exception {
        String email = unique("staff") + "@example.com";
        mvc.perform(admin.auth(post("/admin/users")).contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "Zara", "lastName": "Staff", "email": "%s", "password": "longenough", "role": "MANAGER"}"""
                .formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role").value("MANAGER"))
                .andExpect(jsonPath("$.active").value(true));
        mvc.perform(admin.auth(post("/admin/users")).contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "Zara", "lastName": "Staff", "email": "%s", "password": "longenough", "role": "MANAGER"}"""
                .formatted(email)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(3001));
        mvc.perform(admin.auth(post("/admin/users")).contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "Zara", "lastName": "Staff", "email": "%s", "password": "%s", "role": "MANAGER"}"""
                .formatted(unique("staff") + "@example.com", "ü".repeat(37))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("password"));

        mvc.perform(admin.auth(get("/admin/users")).param("q", email.substring(0, 12).toUpperCase()).param("role", "MANAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].email").value(email));
        login(email, "longenough");
    }

    @Test
    void deactivationSignsTheUserOutAndAdminsCannotLockThemselvesOut() throws Exception {
        Login customer = signUp(UserRole.CUSTOMER);
        mvc.perform(admin.auth(patch("/admin/users/{id}", customer.userId())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\": false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.active").value(false));
        mvc.perform(post("/auth/refresh").cookie(new Cookie("refresh_token", customer.refreshToken())))
                .andExpect(status().isUnauthorized());

        mvc.perform(admin.auth(patch("/admin/users/{id}", customer.userId())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\": \"MANAGER\", \"active\": true}"))
                .andExpect(jsonPath("$.role").value("MANAGER")).andExpect(jsonPath("$.active").value(true));

        mvc.perform(admin.auth(patch("/admin/users/{id}", admin.userId())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\": \"CUSTOMER\"}"))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(3003));
        mvc.perform(admin.auth(patch("/admin/users/{id}", admin.userId())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"active\": false}"))
                .andExpect(status().isConflict());
    }
}
