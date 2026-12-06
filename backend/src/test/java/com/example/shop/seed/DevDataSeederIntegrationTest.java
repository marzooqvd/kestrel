package com.example.shop.seed;

import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.greaterThanOrEqualTo;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;

import com.example.shop.IntegrationTest;

class DevDataSeederIntegrationTest extends IntegrationTest {

    @Test
    void contractDevAccountsCanSignInWithTheirRoles() throws Exception {
        mvc.perform(login("admin@shop.test", "Admin123!").auth(get("/admin/users"))).andExpect(status().isOk());
        mvc.perform(login("manager@shop.test", "Manager123!").auth(get("/admin/stats"))).andExpect(status().isOk());
        mvc.perform(login("customer@shop.test", "Customer123!").auth(get("/me")))
                .andExpect(jsonPath("$.role").value("CUSTOMER"));
    }

    @Test
    void demoCatalogIsBrowsable() throws Exception {
        mvc.perform(get("/categories"))
                .andExpect(jsonPath("$[?(@.slug == 'electronics')].children[*].slug").value(hasSize(3)))
                .andExpect(jsonPath("$[?(@.slug == 'apparel')].productCount").value(everyItem(greaterThanOrEqualTo(6))));
        mvc.perform(get("/products").param("category", "home-kitchen").param("size", "100"))
                .andExpect(jsonPath("$.totalElements").value(8))
                .andExpect(jsonPath("$.content[*].imageUrl").value(everyItem(startsWith("https://picsum.photos/seed/"))));
        mvc.perform(get("/products").param("category", "outdoor").param("inStock", "true").param("maxPrice", "5000"))
                .andExpect(jsonPath("$.content[*].priceCents").value(everyItem(lessThanOrEqualTo(5000))));
        mvc.perform(get("/products/aurora-noise-cancelling-headphones"))
                .andExpect(jsonPath("$.layout.blocks[0].type").value("banner"))
                .andExpect(jsonPath("$.attributes.Battery").value("40 h"))
                .andExpect(jsonPath("$.images.length()").value(3));
        mvc.perform(get("/products/cast-iron-skillet-26-cm")).andExpect(jsonPath("$.layout.blocks[0].id").value("gallery"));
    }
}
