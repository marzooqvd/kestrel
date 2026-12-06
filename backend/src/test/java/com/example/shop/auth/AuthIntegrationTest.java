package com.example.shop.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import com.example.shop.IntegrationTest;
import com.example.shop.user.UserRole;

import jakarta.servlet.http.Cookie;

class AuthIntegrationTest extends IntegrationTest {

    private ResultActions refresh(String token) throws Exception {
        return mvc.perform(post("/auth/refresh").cookie(new Cookie("refresh_token", token)));
    }

    @Test
    void registerReturnsTokensAndAStrictHttpOnlyCookie() throws Exception {
        String email = unique("new") + "@Example.com";
        MvcResult result = mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "Sara", "lastName": "Ali", "email": "%s", "password": "longenough"}""".formatted(email)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.expiresIn").value(900))
                .andExpect(jsonPath("$.user.email").value(email.toLowerCase()))
                .andExpect(jsonPath("$.user.role").value("CUSTOMER"))
                .andExpect(jsonPath("$.user.active").value(true))
                .andReturn();

        String setCookie = result.getResponse().getHeader(HttpHeaders.SET_COOKIE);
        assertThat(setCookie).contains("refresh_token=", "HttpOnly", "Secure", "SameSite=Strict", "Path=/api/auth");

        Login login = toLogin(result, email);
        mvc.perform(login.auth(get("/admin/stats"))).andExpect(status().isForbidden());
    }

    @Test
    void duplicateEmailAndShortPasswordAreRejected() throws Exception {
        Login existing = signUp(UserRole.CUSTOMER);
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "A", "lastName": "B", "email": "%s", "password": "longenough"}""".formatted(existing.email())))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(3001));

        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "A", "lastName": "B", "email": "x@example.com", "password": "short"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(jsonPath("$.errors[0].field").value("password"));
    }

    @Test
    void passwordsLongerThanBcryptsSeventyTwoBytesAreRejected() throws Exception {
        String eightyBytes = "é".repeat(40);
        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "A", "lastName": "B", "email": "%s", "password": "%s"}""".formatted(unique("long") + "@example.com", eightyBytes)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(jsonPath("$.errors[0].field").value("password"));

        Login existing = signUp(UserRole.CUSTOMER);
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "password": "%s"}""".formatted(existing.email(), "x".repeat(100))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    void wrongPasswordIs401() throws Exception {
        Login existing = signUp(UserRole.CUSTOMER);
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "password": "nope-nope"}""".formatted(existing.email())))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(2001));
    }

    @Test
    void deactivatedUserCannotLogIn() throws Exception {
        Login existing = signUp(UserRole.CUSTOMER);
        var user = userRepository.findById(existing.userId()).orElseThrow();
        user.setActive(false);
        userRepository.save(user);

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "password": "%s"}""".formatted(existing.email(), PASSWORD)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2005));
        refresh(existing.refreshToken()).andExpect(status().isUnauthorized());
    }

    @Test
    void refreshRotatesAndReuseRevokesTheWholeFamily() throws Exception {
        Login login = signUp(UserRole.CUSTOMER);

        MvcResult first = refresh(login.refreshToken()).andExpect(status().isOk())
                .andExpect(jsonPath("$.user.id").value(login.userId().toString()))
                .andReturn();
        String rotated = first.getResponse().getCookie("refresh_token").getValue();
        assertThat(rotated).isNotEqualTo(login.refreshToken());

        // The old token is replayed: that is theft, so the whole login is revoked.
        refresh(login.refreshToken()).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2004));
        refresh(rotated).andExpect(status().isUnauthorized());

        // Other logins of the same user are separate families and survive.
        Login other = login(login.email(), PASSWORD);
        refresh(other.refreshToken()).andExpect(status().isOk());
    }

    @Test
    void logoutRevokesAndClearsTheCookie() throws Exception {
        Login login = signUp(UserRole.CUSTOMER);

        mvc.perform(post("/auth/logout").cookie(new Cookie("refresh_token", login.refreshToken())))
                .andExpect(status().isNoContent())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("Max-Age=0")));
        refresh(login.refreshToken()).andExpect(status().isUnauthorized());
    }

    @Test
    void aGuestRefreshIsNoContentButABadCookieIs401() throws Exception {
        mvc.perform(post("/auth/refresh"))
                .andExpect(status().isNoContent())
                .andExpect(header().doesNotExist(HttpHeaders.SET_COOKIE))
                .andExpect(content().string(""));
        refresh("not-a-token").andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2004));
    }

    @Test
    void rolesAreEnforcedWithProblemDetails() throws Exception {
        mvc.perform(get("/cart")).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2002));
        mvc.perform(get("/cart").header(HttpHeaders.AUTHORIZATION, "Bearer not-a-jwt"))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2002));

        Login customer = signUp(UserRole.CUSTOMER);
        mvc.perform(customer.auth(get("/admin/stats"))).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(2003));
        mvc.perform(customer.auth(get("/admin/products"))).andExpect(status().isForbidden());

        Login manager = signUp(UserRole.MANAGER);
        mvc.perform(manager.auth(get("/admin/users"))).andExpect(status().isForbidden());
    }
}
