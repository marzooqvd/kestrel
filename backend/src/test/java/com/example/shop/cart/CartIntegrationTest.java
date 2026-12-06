package com.example.shop.cart;

import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import com.example.shop.IntegrationTest;
import com.example.shop.catalog.Product;
import com.example.shop.user.UserRole;

class CartIntegrationTest extends IntegrationTest {
    private Login customer;

    @BeforeEach
    void setUp() throws Exception {
        customer = signUp(UserRole.CUSTOMER);
    }

    private ResultActions setQuantity(UUID productId, int quantity) throws Exception {
        return mvc.perform(customer.auth(put("/cart/items/{id}", productId)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"quantity\": %d}".formatted(quantity)));
    }

    @Test
    void quantitiesAreCappedAtStock() throws Exception {
        Product mug = newProduct(1_250, 3);
        Product pen = newProduct(300, 10);

        setQuantity(mug.getId(), 2).andExpect(status().isOk());
        setQuantity(pen.getId(), 4).andExpect(status().isOk())
                .andExpect(jsonPath("$.items[*].product.id").value(contains(mug.getId().toString(), pen.getId().toString())))
                .andExpect(jsonPath("$.items[0].lineTotalCents").value(2_500))
                .andExpect(jsonPath("$.subtotalCents").value(3_700))
                .andExpect(jsonPath("$.itemCount").value(6))
                .andExpect(jsonPath("$.currency").value("usd"));

        setQuantity(mug.getId(), 4).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(5001));
        mvc.perform(customer.auth(get("/cart"))).andExpect(jsonPath("$.items[0].quantity").value(2));

        setQuantity(mug.getId(), 0).andExpect(jsonPath("$.items[*].product.id").value(contains(pen.getId().toString())));
        mvc.perform(customer.auth(delete("/cart/items/{id}", pen.getId())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.items").isEmpty()).andExpect(jsonPath("$.subtotalCents").value(0));
    }

    @Test
    void mergeAddsGuestQuantitiesCappedAtStock() throws Exception {
        Product mug = newProduct(1_000, 5);
        Product pen = newProduct(200, 10);
        setQuantity(mug.getId(), 3).andExpect(status().isOk());

        mvc.perform(customer.auth(post("/cart/merge")).contentType(MediaType.APPLICATION_JSON).content("""
                {"items": [{"productId": "%s", "quantity": 4}, {"productId": "%s", "quantity": 2},
                           {"productId": "%s", "quantity": 1}]}""".formatted(mug.getId(), pen.getId(), UUID.randomUUID())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].quantity").value(5))
                .andExpect(jsonPath("$.items[1].quantity").value(2))
                .andExpect(jsonPath("$.itemCount").value(7));
    }

    @Test
    void inactiveOrMissingProductsCannotBeAdded() throws Exception {
        Product hidden = newProduct(500, 5);
        hidden.setActive(false);
        productRepository.save(hidden);

        setQuantity(hidden.getId(), 1).andExpect(status().isNotFound());
        setQuantity(UUID.randomUUID(), 1).andExpect(status().isNotFound());
        setQuantity(newProduct(1, 1).getId(), -1).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(1001));
    }

    @Test
    void wishlistPutAndDeleteAreIdempotent() throws Exception {
        Product lamp = newProduct(4_000, 1);
        for (int i = 0; i < 2; i++) {
            mvc.perform(customer.auth(put("/wishlist/{id}", lamp.getId()))).andExpect(status().isNoContent());
        }
        mvc.perform(customer.auth(get("/wishlist")))
                .andExpect(jsonPath("$[*].id").value(contains(lamp.getId().toString())))
                .andExpect(jsonPath("$[0].priceCents").value(4_000));

        for (int i = 0; i < 2; i++) {
            mvc.perform(customer.auth(delete("/wishlist/{id}", lamp.getId()))).andExpect(status().isNoContent());
        }
        mvc.perform(customer.auth(get("/wishlist"))).andExpect(jsonPath("$").isEmpty());
        mvc.perform(customer.auth(put("/wishlist/{id}", UUID.randomUUID()))).andExpect(status().isNotFound());
    }
}
