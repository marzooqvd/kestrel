package com.example.shop.common.ratelimit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import com.example.shop.IntegrationTest;
import com.example.shop.user.UserRole;
import com.jayway.jsonpath.JsonPath;

class RateLimitIntegrationTest extends IntegrationTest {
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    private static RequestPostProcessor from(String ip) {
        return request -> {
            request.setRemoteAddr(ip);
            return request;
        };
    }

    private static MockHttpServletRequestBuilder loginAs(String email, String password) {
        return post("/auth/login").contentType(MediaType.APPLICATION_JSON).content("""
                {"email": "%s", "password": "%s"}""".formatted(email, password));
    }

    private static MockHttpServletRequestBuilder register() {
        return post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "Sara", "lastName": "Ali", "email": "%s", "password": "longenough"}"""
                .formatted(unique("new") + "@example.com"));
    }

    private static String nobody() {
        return unique("nobody") + "@example.com";
    }

    private static void assertTooManyRequests(ResultActions result, long retryAfterSeconds) throws Exception {
        result.andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds)))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.title").value("Too Many Requests"))
                .andExpect(jsonPath("$.detail").value("Too many requests"))
                .andExpect(jsonPath("$.code").value(1007))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void loginAttemptsAreLimitedPerIp() throws Exception {
        for (int attempt = 0; attempt < 20; attempt++) {
            mvc.perform(loginAs(nobody(), PASSWORD).with(from("203.0.113.1"))).andExpect(status().isUnauthorized());
        }

        assertTooManyRequests(mvc.perform(loginAs(nobody(), PASSWORD).with(from("203.0.113.1"))), 60);
        mvc.perform(loginAs(nobody(), PASSWORD).with(from("203.0.113.2"))).andExpect(status().isUnauthorized());
    }

    @Test
    void failedLoginsLockTheEmailEvenAgainstTheRightPasswordUntilTheWindowEnds() throws Exception {
        Login customer = signUp(UserRole.CUSTOMER);
        Login other = signUp(UserRole.CUSTOMER);
        for (int attempt = 0; attempt < 5; attempt++) {
            mvc.perform(loginAs(customer.email().toUpperCase(), "wrong-password").with(from("203.0.113.17")))
                    .andExpect(status().isUnauthorized());
        }

        assertTooManyRequests(mvc.perform(loginAs(customer.email(), PASSWORD).with(from("203.0.113.18"))), 900);
        mvc.perform(loginAs(other.email(), PASSWORD).with(from("203.0.113.17"))).andExpect(status().isOk());

        clock.advance(Duration.ofMinutes(15));
        mvc.perform(loginAs(customer.email(), PASSWORD).with(from("203.0.113.18"))).andExpect(status().isOk());
    }

    @Test
    void registrationsAreLimitedPerIp() throws Exception {
        for (int attempt = 0; attempt < 10; attempt++) {
            mvc.perform(register().with(from("203.0.113.3"))).andExpect(status().isCreated());
        }

        assertTooManyRequests(mvc.perform(register().with(from("203.0.113.3"))), 600);
        mvc.perform(register().with(from("203.0.113.4"))).andExpect(status().isCreated());
    }

    @Test
    void refreshesAreLimitedPerIp() throws Exception {
        for (int attempt = 0; attempt < 60; attempt++) {
            mvc.perform(post("/auth/refresh").with(from("203.0.113.5"))).andExpect(status().isNoContent());
        }

        assertTooManyRequests(mvc.perform(post("/auth/refresh").with(from("203.0.113.5"))), 60);
        mvc.perform(post("/auth/refresh").with(from("203.0.113.6"))).andExpect(status().isNoContent());
    }

    @Test
    void everyOtherRequestSharesOneLimitPerIpThatRefillsWhenTheWindowEnds() throws Exception {
        for (int request = 0; request < 300; request++) {
            mvc.perform(get("/categories").with(from("203.0.113.7"))).andExpect(status().isOk());
        }

        assertTooManyRequests(mvc.perform(get("/products").with(from("203.0.113.7"))), 60);
        clock.advance(Duration.ofSeconds(45));
        assertTooManyRequests(mvc.perform(get("/categories").with(from("203.0.113.7"))), 15);
        mvc.perform(get("/categories").with(from("203.0.113.8"))).andExpect(status().isOk());

        clock.advance(Duration.ofSeconds(15));
        mvc.perform(get("/categories").with(from("203.0.113.7"))).andExpect(status().isOk());
    }

    @Test
    void theStripeWebhookAndTheHealthCheckAreNeverLimited() throws Exception {
        for (int request = 0; request < 300; request++) {
            mvc.perform(get("/categories")).andExpect(status().isOk());
        }
        assertTooManyRequests(mvc.perform(get("/categories")), 60);

        stripeEvent("evt_" + UUID.randomUUID(), "customer.created", "{\"id\": \"cus_1\", \"object\": \"customer\"}")
                .andExpect(status().isOk());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk());
    }

    private static MockHttpServletRequestBuilder changePassword(Login login, String currentPassword) {
        return login.auth(post("/me/password")).contentType(MediaType.APPLICATION_JSON).content("""
                {"currentPassword": "%s", "newPassword": "brand-new-password"}""".formatted(currentPassword));
    }

    @Test
    void passwordChangesAreLimitedPerUser() throws Exception {
        Login customer = signUp(UserRole.CUSTOMER);
        for (int attempt = 0; attempt < 5; attempt++) {
            mvc.perform(changePassword(customer, "wrong-password").with(from("203.0.113.9"))).andExpect(status().isBadRequest());
        }

        assertTooManyRequests(mvc.perform(changePassword(customer, PASSWORD).with(from("203.0.113.10"))), 900);
        Login other = signUp(UserRole.CUSTOMER);
        mvc.perform(changePassword(other, PASSWORD).with(from("203.0.113.9"))).andExpect(status().isNoContent());
    }

    @Test
    void checkoutsAreLimitedPerUser() throws Exception {
        Login customer = signUp(UserRole.CUSTOMER);
        for (int attempt = 0; attempt < 10; attempt++) {
            mvc.perform(customer.auth(post("/checkout")).with(from("203.0.113.11"))).andExpect(status().isConflict());
        }

        assertTooManyRequests(mvc.perform(customer.auth(post("/checkout")).with(from("203.0.113.12"))), 60);
        Login other = signUp(UserRole.CUSTOMER);
        mvc.perform(other.auth(post("/checkout")).with(from("203.0.113.11"))).andExpect(status().isConflict());
    }

    private static MockHttpServletRequestBuilder requestExport(Login login) {
        return login.auth(post("/me/data-requests")).contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"EXPORT\"}");
    }

    @Test
    void dataRequestsAreLimitedPerUser() throws Exception {
        Login customer = signUp(UserRole.CUSTOMER);
        for (int attempt = 0; attempt < 5; attempt++) {
            mvc.perform(requestExport(customer).with(from("203.0.113.13"))).andExpect(status().isAccepted());
        }

        assertTooManyRequests(mvc.perform(requestExport(customer).with(from("203.0.113.14"))), 3600);
        Login other = signUp(UserRole.CUSTOMER);
        mvc.perform(requestExport(other).with(from("203.0.113.13"))).andExpect(status().isAccepted());
    }

    private static MockMultipartFile notAnImage() {
        return new MockMultipartFile("file", "notes.png", "image/png", "plain text".getBytes());
    }

    @Test
    void avatarAndAdminUploadsShareOneLimitPerUser() throws Exception {
        Login admin = signUp(UserRole.ADMIN);
        for (int upload = 0; upload < 10; upload++) {
            mvc.perform(admin.auth(multipart(HttpMethod.PUT, "/me/avatar").file(notAnImage())).with(from("203.0.113.15")))
                    .andExpect(status().isBadRequest());
            mvc.perform(admin.auth(multipart("/admin/uploads").file(notAnImage())).with(from("203.0.113.15")))
                    .andExpect(status().isBadRequest());
        }

        assertTooManyRequests(mvc.perform(admin.auth(multipart("/admin/uploads").file(notAnImage())).with(from("203.0.113.16"))), 600);
        Login otherAdmin = signUp(UserRole.ADMIN);
        mvc.perform(otherAdmin.auth(multipart(HttpMethod.PUT, "/me/avatar").file(notAnImage())).with(from("203.0.113.15")))
                .andExpect(status().isBadRequest());
    }

    private HttpResponse<String> loginOverHttp(String forwardedFor) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/login"))
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"email": "%s", "password": "%s"}""".formatted(nobody(), PASSWORD)));
        if (forwardedFor != null) {
            request.header("X-Forwarded-For", forwardedFor);
        }
        return HTTP.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    @Test
    void aLoopbackProxyForwardingForAClientIsLimitedAsThatClient() throws Exception {
        for (int attempt = 0; attempt < 20; attempt++) {
            assertThat(loginOverHttp("198.51.100.7").statusCode()).isEqualTo(401);
        }

        HttpResponse<String> limited = loginOverHttp("198.51.100.7");
        assertThat(limited.statusCode()).isEqualTo(429);
        assertThat(limited.headers().firstValue(HttpHeaders.RETRY_AFTER)).hasValue("60");
        assertThat((Integer) JsonPath.read(limited.body(), "$.code")).isEqualTo(1007);
        assertThat(loginOverHttp("198.51.100.8").statusCode()).isEqualTo(401);
        assertThat(loginOverHttp(null).statusCode()).isEqualTo(401);
    }
}
