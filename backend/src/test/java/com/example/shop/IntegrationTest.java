package com.example.shop;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.example.shop.catalog.Category;
import com.example.shop.catalog.CategoryRepository;
import com.example.shop.catalog.Product;
import com.example.shop.catalog.ProductRepository;
import com.example.shop.user.User;
import com.example.shop.user.UserRepository;
import com.example.shop.user.UserRole;
import com.jayway.jsonpath.JsonPath;

/** One shared Spring context and database for every integration test; tests create their own uniquely named data. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {
    protected static final String PASSWORD = "Password123!";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected UserRepository userRepository;

    @Autowired
    protected ProductRepository productRepository;

    @Autowired
    protected CategoryRepository categoryRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    protected record Login(UUID userId, String email, String accessToken, String refreshToken) {
        public MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder request) {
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
        product.setStock(stock);
        product.setCategoryId(category.getId());
        product.getImages().add("https://img.test/item.jpg");
        return productRepository.save(product);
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

    protected static String json(MvcResult result) throws Exception {
        return result.getResponse().getContentAsString();
    }
}
