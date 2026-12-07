package com.example.shop.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doCallRealMethod;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.shop.IntegrationTest;
import com.example.shop.catalog.Product;
import com.example.shop.payment.PaymentGateway.SavedCard;
import com.example.shop.privacy.DataRequest;
import com.example.shop.privacy.DataRequestService;
import com.jayway.jsonpath.JsonPath;

import software.amazon.awssdk.core.exception.SdkClientException;

import jakarta.servlet.http.Cookie;

class AccountIntegrationTest extends IntegrationTest {
    private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4 };
    private static final HttpClient HTTP = HttpClient.newHttpClient();

    @Autowired
    private DataRequestService dataRequests;

    @Autowired
    private TransactionTemplate tx;

    private Login customer;

    @BeforeEach
    void setUp() throws Exception {
        customer = signUp(UserRole.CUSTOMER);
    }

    private static HttpResponse<String> fetch(String url) throws Exception {
        return HTTP.send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private String createDataRequest(Login login, String type) throws Exception {
        String body = json(mvc.perform(login.auth(post("/me/data-requests")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"type\": \"%s\"}".formatted(type)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.type").value(type))
                .andExpect(jsonPath("$.downloadUrl").doesNotExist())
                .andReturn());
        return JsonPath.read(body, "$.id");
    }

    private String awaitFinished(Login login, String requestId) throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            String list = json(mvc.perform(login.auth(get("/me/data-requests"))).andReturn());
            List<String> statuses = JsonPath.read(list, "$[?(@.id == '%s')].status".formatted(requestId));
            if (statuses.contains("COMPLETED") || statuses.contains("FAILED")) {
                List<Object> match = JsonPath.read(list, "$[?(@.id == '%s')]".formatted(requestId));
                return JsonPath.parse(match.getFirst()).jsonString();
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Data request " + requestId + " did not finish");
    }

    private String awaitCompleted(Login login, String requestId) throws Exception {
        String request = awaitFinished(login, requestId);
        assertThat((String) JsonPath.read(request, "$.status")).as(request).isEqualTo("COMPLETED");
        return request;
    }

    private void awaitErased(Login login, String requestId) throws Exception {
        for (int attempt = 0; attempt < 100; attempt++) {
            DataRequest.Status state = dataRequests.list(login.userId()).stream()
                    .filter(r -> r.id().toString().equals(requestId)).findFirst().orElseThrow().status();
            if (state == DataRequest.Status.COMPLETED || state == DataRequest.Status.FAILED) {
                assertThat(state).isEqualTo(DataRequest.Status.COMPLETED);
                mvc.perform(login.auth(get("/me"))).andExpect(status().isUnauthorized());
                return;
            }
            Thread.sleep(100);
        }
        throw new AssertionError("Erasure " + requestId + " did not finish");
    }

    private String uploadAvatar(Login login) throws Exception {
        return JsonPath.read(json(mvc.perform(login.auth(multipart(HttpMethod.PUT, "/me/avatar")
                .file(new MockMultipartFile("file", "me.png", "image/png", PNG)))).andExpect(status().isOk()).andReturn()),
                "$.avatarUrl");
    }

    @Test
    void profileAndPasswordCanBeChanged() throws Exception {
        mvc.perform(customer.auth(get("/me"))).andExpect(jsonPath("$.email").value(customer.email()))
                .andExpect(jsonPath("$.avatarUrl").doesNotExist());
        mvc.perform(customer.auth(patch("/me")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"firstName\": \" Hina \", \"lastName\": \"Raza\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.firstName").value("Hina"));

        mvc.perform(customer.auth(post("/me/password")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"wrong-one\", \"newPassword\": \"new-password-1\"}"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(3002));
        mvc.perform(customer.auth(post("/me/password")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"%s\", \"newPassword\": \"new-password-1\"}".formatted(PASSWORD)))
                .andExpect(status().isNoContent());
        login(customer.email(), "new-password-1");

        mvc.perform(customer.auth(post("/me/password")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"new-password-1\", \"newPassword\": \"%s\"}".formatted("é".repeat(37))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(1001))
                .andExpect(jsonPath("$.errors[0].field").value("newPassword"));
        mvc.perform(customer.auth(post("/me/password")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"currentPassword\": \"%s\", \"newPassword\": \"new-password-2\"}".formatted("x".repeat(100))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(3002));
    }

    @Test
    void avatarAndProductImagesLandInThePublicBucket() throws Exception {
        String body = json(mvc.perform(customer.auth(multipart(HttpMethod.PUT, "/me/avatar")
                .file(new MockMultipartFile("file", "me.png", "image/png", PNG))))
                .andExpect(status().isOk()).andReturn());
        String avatarUrl = JsonPath.read(body, "$.avatarUrl");
        assertThat(avatarUrl).contains("/shop-media/public/avatars/").endsWith(".png");
        HttpResponse<String> image = fetch(avatarUrl);
        assertThat(image.statusCode()).isEqualTo(200);
        assertThat(image.headers().firstValue("content-type")).hasValue("image/png");

        mvc.perform(customer.auth(multipart(HttpMethod.PUT, "/me/avatar")
                .file(new MockMultipartFile("file", "me.png", "image/png", "not an image".getBytes()))))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(1006));

        Login manager = signUp(UserRole.MANAGER);
        String upload = json(mvc.perform(manager.auth(multipart("/admin/uploads")
                .file(new MockMultipartFile("file", "x.webp", "image/webp",
                        new byte[] { 'R', 'I', 'F', 'F', 0, 0, 0, 0, 'W', 'E', 'B', 'P', 1 }))))
                .andExpect(status().isOk()).andReturn());
        assertThat((String) JsonPath.read(upload, "$.url")).contains("/public/products/").endsWith(".webp");
        mvc.perform(customer.auth(multipart("/admin/uploads").file(new MockMultipartFile("file", PNG))))
                .andExpect(status().isForbidden());
    }

    @Test
    void cardsComeFromTheUsersStripeCustomer() throws Exception {
        mvc.perform(customer.auth(get("/me/cards"))).andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(customer.auth(delete("/me/cards/{id}", "pm_nope"))).andExpect(status().isNotFound());

        String setup = json(mvc.perform(customer.auth(post("/me/cards/setup-intent"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.publishableKey").value("pk_test_fake")).andReturn());
        String customerId = userRepository.findById(customer.userId()).orElseThrow().getStripeCustomerId();
        assertThat((String) JsonPath.read(setup, "$.clientSecret")).contains(customerId);

        stripe.cardsByCustomer.put(customerId, List.of(new SavedCard("pm_visa", "visa", "4242", 12, 2030)));
        mvc.perform(customer.auth(get("/me/cards")))
                .andExpect(jsonPath("$[0].id").value("pm_visa"))
                .andExpect(jsonPath("$[0].last4").value("4242"))
                .andExpect(jsonPath("$[0].expYear").value(2030));
        mvc.perform(customer.auth(delete("/me/cards/{id}", "pm_someone_else"))).andExpect(status().isNotFound());
        mvc.perform(customer.auth(delete("/me/cards/{id}", "pm_visa"))).andExpect(status().isNoContent());
        mvc.perform(customer.auth(get("/me/cards"))).andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void aRequestCreatedInsideALongerTransactionIsProcessedOnceItCommits() throws Exception {
        String requestId = tx.execute(status -> {
            String id = dataRequests.create(customer.userId(), DataRequest.Type.EXPORT).id().toString();
            try {
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            return id;
        });

        awaitCompleted(customer, requestId);
    }

    @Test
    void exportWritesAPrivateJsonFileBehindAPresignedUrl() throws Exception {
        Product lamp = newProduct(4_500, 3);
        mvc.perform(customer.auth(put("/wishlist/{id}", lamp.getId()))).andExpect(status().isNoContent());
        addToCart(customer, lamp, 2);

        String request = awaitCompleted(customer, createDataRequest(customer, "EXPORT"));
        String downloadUrl = JsonPath.read(request, "$.downloadUrl");
        assertThat((String) JsonPath.read(request, "$.completedAt")).isNotBlank();
        assertThat(downloadUrl).contains("/exports/").contains("X-Amz-Signature");

        HttpResponse<String> file = fetch(downloadUrl);
        assertThat(file.statusCode()).isEqualTo(200);
        assertThat((String) JsonPath.read(file.body(), "$.profile.email")).isEqualTo(customer.email());
        assertThat((String) JsonPath.read(file.body(), "$.wishlist[0].id")).isEqualTo(lamp.getId().toString());
        assertThat((Integer) JsonPath.read(file.body(), "$.cart.itemCount")).isEqualTo(2);
    }

    @Test
    void replacingAnAvatarWhoseOldFileCannotBeDeletedFailsAndErasureStillRemovesEveryFile() throws Exception {
        String first = uploadAvatar(customer);
        doThrow(SdkClientException.create("S3 is unreachable")).when(storage).delete(anyString());
        try {
            mvc.perform(customer.auth(multipart(HttpMethod.PUT, "/me/avatar").file(new MockMultipartFile("file", PNG))))
                    .andExpect(status().is5xxServerError());
        } finally {
            doCallRealMethod().when(storage).delete(anyString());
        }
        mvc.perform(customer.auth(get("/me"))).andExpect(jsonPath("$.avatarUrl").value(first));

        awaitErased(customer, createDataRequest(customer, "DELETE"));

        assertThat(fetch(first).statusCode()).isEqualTo(404);
        assertThat(storage.keysUnder("public/avatars/" + customer.userId() + "/")).isEmpty();
    }

    @Test
    void anErasureThatCannotDeleteStoredFilesFailsAndCanBeRequestedAgain() throws Exception {
        String avatarUrl = uploadAvatar(customer);
        String exportUrl = JsonPath.read(awaitCompleted(customer, createDataRequest(customer, "EXPORT")), "$.downloadUrl");
        doThrow(SdkClientException.create("S3 is unreachable")).when(storage).delete(anyString());

        String failed = awaitFinished(customer, createDataRequest(customer, "DELETE"));

        assertThat((String) JsonPath.read(failed, "$.status")).isEqualTo("FAILED");
        mvc.perform(customer.auth(get("/me"))).andExpect(jsonPath("$.email").value(customer.email()));
        login(customer.email(), PASSWORD);

        doCallRealMethod().when(storage).delete(anyString());
        awaitErased(customer, createDataRequest(customer, "DELETE"));
        assertThat(fetch(avatarUrl).statusCode()).isEqualTo(404);
        assertThat(fetch(exportUrl).statusCode()).isEqualTo(404);
        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(customer.email(), PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void deleteAnonymizesTheUserButKeepsTheirOrders() throws Exception {
        UUID orderId = paidOrder(customer, newProduct(1_200, 4));
        String avatarUrl = uploadAvatar(customer);
        String customerId = userRepository.findById(customer.userId()).orElseThrow().getStripeCustomerId();
        stripe.cardsByCustomer.put(customerId, List.of(new SavedCard("pm_del", "visa", "4242", 1, 2031)));
        String exportUrl = JsonPath.read(awaitCompleted(customer, createDataRequest(customer, "EXPORT")), "$.downloadUrl");
        assertThat(fetch(exportUrl).statusCode()).isEqualTo(200);

        awaitErased(customer, createDataRequest(customer, "DELETE"));
        assertThat(fetch(exportUrl).statusCode()).as("earlier export deleted").isEqualTo(404);
        assertThat(fetch(avatarUrl).statusCode()).as("avatar deleted").isEqualTo(404);

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(customer.email(), PASSWORD)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/refresh").cookie(new Cookie("refresh_token", customer.refreshToken())))
                .andExpect(status().isUnauthorized());
        assertThat(userRepository.findById(customer.userId())).isEmpty();
        assertThat(stripe.cardsByCustomer.get(customerId)).isEmpty();

        Login admin = signUp(UserRole.ADMIN);
        mvc.perform(admin.auth(get("/admin/orders/{id}", orderId)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customer.email").value("deleted-" + customer.userId() + "@deleted.invalid"))
                .andExpect(jsonPath("$.customer.firstName").value("Deleted"))
                .andExpect(jsonPath("$.shippingAddress").doesNotExist());

        mvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
                {"firstName": "New", "lastName": "Me", "email": "%s", "password": "longenough"}""".formatted(customer.email())))
                .andExpect(status().isCreated());
    }
}
