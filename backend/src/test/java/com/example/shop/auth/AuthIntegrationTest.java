package com.example.shop.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import com.example.shop.IntegrationTest;
import com.example.shop.user.UserRole;

import jakarta.servlet.http.Cookie;

class AuthIntegrationTest extends IntegrationTest {
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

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
        assertThat(setCookie).contains("refresh_token=", "HttpOnly", "SameSite=Strict", "Path=/api/auth");

        Login login = toLogin(result, email);
        mvc.perform(login.auth(get("/admin/stats"))).andExpect(status().isForbidden());
    }

    private String refreshCookieFromLoginOverHttp(Login user, String forwardedProto) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/login"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"email": "%s", "password": "%s"}""".formatted(user.email(), PASSWORD)));
        if (forwardedProto != null) {
            request.header("X-Forwarded-Proto", forwardedProto);
        }
        HttpResponse<String> response = HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        return response.headers().firstValue(HttpHeaders.SET_COOKIE).orElseThrow();
    }

    @Test
    void theRefreshCookieIsSecureOnlyWhenTheRequestReachedTheApiOverHttps() throws Exception {
        Login user = signUp(UserRole.CUSTOMER);

        assertThat(refreshCookieFromLoginOverHttp(user, null)).contains("refresh_token=", "HttpOnly").doesNotContain("; Secure");
        assertThat(refreshCookieFromLoginOverHttp(user, "http")).doesNotContain("; Secure");
        assertThat(refreshCookieFromLoginOverHttp(user, "https")).contains("refresh_token=", "HttpOnly", "; Secure");
        mvc.perform(post("/auth/logout").secure(true).cookie(new Cookie("refresh_token", user.refreshToken())))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.containsString("; Secure")));
        mvc.perform(post("/auth/logout").cookie(new Cookie("refresh_token", user.refreshToken())))
                .andExpect(header().string(HttpHeaders.SET_COOKIE, org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("; Secure"))));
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
    void simultaneousSignUpsWithOneEmailCreateOneAccountAndAnswerTheRestWithAConflict() throws Exception {
        String email = unique("same") + "@example.com";
        var results = concurrently(IntStream.range(0, 15).mapToObj(i -> post("/auth/register").with(request -> {
            request.setRemoteAddr("198.51.100." + (i + 1));
            return request;
        }).contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "Same", "lastName": "Email", "email": "%s", "password": "longenough"}""".formatted(email))).toList());

        assertThat(tally(results)).isEqualTo(Map.of("201", 1L, "409 code 3001", 14L));
        assertThat(userRepository.findByEmail(email)).isPresent();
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

        refresh(login.refreshToken()).andExpect(status().isUnauthorized()).andExpect(jsonPath("$.code").value(2004));
        refresh(rotated).andExpect(status().isUnauthorized());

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
