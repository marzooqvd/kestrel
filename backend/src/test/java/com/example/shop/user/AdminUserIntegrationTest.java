package com.example.shop.user;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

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
    void simultaneousStaffCreationsWithOneEmailCreateOneAccount() throws Exception {
        String email = unique("staff") + "@example.com";
        var results = concurrently(IntStream.range(0, 6).mapToObj(i -> admin.auth(post("/admin/users"))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"firstName": "Zara", "lastName": "Staff", "email": "%s", "password": "longenough", "role": "MANAGER"}"""
                        .formatted(email))).toList());

        assertThat(tally(results)).isEqualTo(Map.of("201", 1L, "409 code 3001", 5L));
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

    private ResultActions changeUser(Login user, String body) throws Exception {
        return mvc.perform(admin.auth(patch("/admin/users/{id}", user.userId())).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk());
    }

    @Test
    void staffLoseAccessAtTheirNextRequestOnceDeactivatedDemotedOrDeleted() throws Exception {
        Login manager = signUp(UserRole.MANAGER);
        Login otherAdmin = signUp(UserRole.ADMIN);
        Login customer = signUp(UserRole.CUSTOMER);
        mvc.perform(manager.auth(get("/admin/products"))).andExpect(status().isOk());
        mvc.perform(otherAdmin.auth(get("/admin/users"))).andExpect(status().isOk());

        changeUser(manager, "{\"active\": false}");
        mvc.perform(manager.auth(get("/admin/products"))).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2002));
        mvc.perform(manager.auth(get("/me"))).andExpect(status().isUnauthorized());

        changeUser(otherAdmin, "{\"role\": \"MANAGER\"}");
        mvc.perform(otherAdmin.auth(get("/admin/users"))).andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value(2003));
        mvc.perform(otherAdmin.auth(get("/admin/products"))).andExpect(status().isOk());

        changeUser(customer, "{\"role\": \"MANAGER\"}");
        mvc.perform(customer.auth(get("/admin/products"))).andExpect(status().isOk());
        User deleted = userRepository.findById(customer.userId()).orElseThrow();
        deleted.anonymize();
        userRepository.save(deleted);
        mvc.perform(customer.auth(get("/admin/products"))).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2002));
    }
}
