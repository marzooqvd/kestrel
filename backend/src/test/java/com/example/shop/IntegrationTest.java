package com.example.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

import com.example.shop.catalog.Category;
import com.example.shop.catalog.CategoryRepository;
import com.example.shop.catalog.Product;
import com.example.shop.catalog.ProductRepository;
import com.example.shop.storage.StorageService;
import com.example.shop.user.User;
import com.example.shop.user.UserRepository;
import com.example.shop.user.UserRole;
import com.jayway.jsonpath.JsonPath;
import com.stripe.net.Webhook;

/** One shared Spring context and database for every integration test; tests create their own uniquely named data. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({ TestcontainersConfiguration.class, LocalStackConfiguration.class, FakePaymentGateway.class })
public abstract class IntegrationTest {
    protected static final String PASSWORD = "Password123!";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected FakePaymentGateway stripe;

    @MockitoSpyBean
    protected StorageService storage;

    @Value("${app.stripe.webhook-secret}")
    private String webhookSecret;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected ProductRepository productRepository;

    @Autowired
    protected CategoryRepository categoryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    protected record Login(UUID userId, String email, String accessToken, String refreshToken) {
        public <B extends AbstractMockHttpServletRequestBuilder<B>> B auth(B request) {
            return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken);
        }
    }

    protected static String unique(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8);
    }

    /** An active product in its own fresh category. */
    protected Product newProduct(long priceCents, int stock) {
        Category category = new Category();
        category.setName(unique("Category"));
        category.setSlug(unique("category"));
        categoryRepository.save(category);
        Product product = new Product();
        product.setName(unique("Item"));
        product.setSlug(unique("item"));
        product.setPriceCents(priceCents);
        product.setCurrency("usd");
        product.setStock(stock);
        product.setCategoryId(category.getId());
        product.getImages().add("https://img.test/item.jpg");
        return productRepository.save(product);
    }

    protected void addToCart(Login login, Product product, int quantity) throws Exception {
        mvc.perform(login.auth(put("/cart/items/{id}", product.getId())).contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\": %d}".formatted(quantity))).andExpect(status().isOk());
    }

    protected UUID checkout(Login login) throws Exception {
        String body = json(mvc.perform(login.auth(post("/checkout"))).andExpect(status().isOk()).andReturn());
        assertThat((String) JsonPath.read(body, "$.checkoutUrl")).startsWith("https://checkout.stripe.com/");
        return UUID.fromString(JsonPath.read(body, "$.orderId"));
    }

    protected static String sessionObject(String sessionId, UUID orderId, String paymentStatus) {
        return """
                {"id": "%s", "object": "checkout.session", "payment_status": "%s", "payment_intent": "pi_%s",
                 "metadata": {"orderId": "%s"},
                 "collected_information": {"shipping_details": {"name": "Sara Ali",
                   "address": {"line1": "1 Main St", "line2": null, "city": "Lahore", "state": "PB",
                               "postal_code": "54000", "country": "PK"}}}}"""
                .formatted(sessionId, paymentStatus, orderId.toString().replace("-", ""), orderId);
    }

    /** A PAID order for one of each product, settled through a signed checkout.session.completed event. */
    protected UUID paidOrder(Login login, Product... products) throws Exception {
        for (Product product : products) {
            addToCart(login, product, 1);
        }
        UUID orderId = checkout(login);
        stripeEvent("evt_" + UUID.randomUUID(), "checkout.session.completed",
                sessionObject("cs_test_" + UUID.randomUUID(), orderId, "paid")).andExpect(status().isOk());
        return orderId;
    }

    protected Login signUp(UserRole role) throws Exception {
        String email = unique(role.name().toLowerCase()) + "@example.com";
        userRepository.save(User.of("Test", role.name(), email, passwordEncoder.encode(PASSWORD), role));
        return login(email, PASSWORD);
    }

    protected Login login(String email, String password) throws Exception {
        MvcResult result = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"email": "%s", "password": "%s"}""".formatted(email, password)))
                .andExpect(status().isOk())
                .andReturn();
        return toLogin(result, email);
    }

    protected static Login toLogin(MvcResult result, String email) throws Exception {
        String body = result.getResponse().getContentAsString();
        return new Login(UUID.fromString(JsonPath.read(body, "$.user.id")), email, JsonPath.read(body, "$.accessToken"),
                result.getResponse().getCookie("refresh_token").getValue());
    }

    /** Delivers a Stripe event signed the way Stripe signs it: HMAC-SHA256 of "timestamp.payload" with the endpoint secret. */
    protected ResultActions stripeEvent(String eventId, String type, String object) throws Exception {
        String payload = """
                {"id": "%s", "object": "event", "type": "%s", "data": {"object": %s}}""".formatted(eventId, type, object);
        long timestamp = Instant.now().getEpochSecond();
        String signature = Webhook.Util.computeHmacSha256(webhookSecret, timestamp + "." + payload);
        return mvc.perform(post("/webhooks/stripe").contentType(MediaType.APPLICATION_JSON)
                .header("Stripe-Signature", "t=" + timestamp + ",v1=" + signature)
                .content(payload));
    }

    protected static String json(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString();
    }
}
