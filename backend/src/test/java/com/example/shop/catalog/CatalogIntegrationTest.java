package com.example.shop.catalog;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.RequestBuilder;

import com.example.shop.IntegrationTest;
import com.example.shop.user.UserRole;
import com.jayway.jsonpath.JsonPath;

class CatalogIntegrationTest extends IntegrationTest {
    private Login manager;

    @BeforeEach
    void setUp() throws Exception {
        manager = signUp(UserRole.MANAGER);
    }

    record Cat(String id, String slug) {
    }

    Cat category(String name, String parentId, int position) throws Exception {
        String body = json(mvc.perform(manager.auth(post("/admin/categories")).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "%s", "description": null, "parentId": %s, "imageUrl": null, "position": %d}"""
                .formatted(name, parentId == null ? "null" : "\"" + parentId + "\"", position)))
                .andExpect(status().isCreated()).andReturn());
        return new Cat(JsonPath.read(body, "$.id"), JsonPath.read(body, "$.slug"));
    }

    String productJson(String name, long price, int stock, String categoryId, boolean active, String description) {
        return """
                {"name": "%s", "description": "%s", "priceCents": %d, "currency": "usd", "stock": %d,
                 "categoryId": "%s", "images": ["https://img.test/%s.jpg"], "attributes": {"color": "red"},
                 "active": %s, "layoutOverride": null}""".formatted(name, description, price, stock, categoryId, name, active);
    }

    static String withExpectedStock(String productJson, int expectedStock) {
        return "{\"expectedStock\": " + expectedStock + "," + productJson.strip().substring(1);
    }

    String product(String name, long price, int stock, String categoryId, boolean active, String description) throws Exception {
        String body = json(mvc.perform(manager.auth(post("/admin/products")).contentType(MediaType.APPLICATION_JSON)
                .content(productJson(name, price, stock, categoryId, active, description)))
                .andExpect(status().isCreated()).andReturn());
        return JsonPath.read(body, "$.slug");
    }

    @Test
    void filtersSortsAndPaginatesActiveProducts() throws Exception {
        String tag = unique("cam");
        Cat top = category("Cameras " + tag, null, 0);
        Cat mirrorless = category("Mirrorless " + tag, top.id(), 0);
        Cat film = category("Film " + tag, top.id(), 1);
        product("Alpha " + tag, 50_000, 3, mirrorless.id(), true, "Full frame body");
        product("Bravo " + tag, 20_000, 0, mirrorless.id(), true, "APS-C, 100% weather sealed");
        product("Charlie " + tag, 9_000, 7, film.id(), true, "Classic rangefinder");
        product("Delta " + tag, 70_000, 2, top.id(), true, "Medium format kit");
        product("Echo " + tag, 1_000, 9, film.id(), false, "Hidden draft");

        mvc.perform(get("/products").param("category", top.slug()).param("sort", "price_asc"))
                .andExpect(jsonPath("$.totalElements").value(4))
                .andExpect(jsonPath("$.content[*].name").value(contains("Charlie " + tag, "Bravo " + tag, "Alpha " + tag, "Delta " + tag)));

        mvc.perform(get("/products").param("subcategory", mirrorless.slug()).param("sort", "name_asc"))
                .andExpect(jsonPath("$.content[*].name").value(contains("Alpha " + tag, "Bravo " + tag)))
                .andExpect(jsonPath("$.content[0].category.slug").value(top.slug()))
                .andExpect(jsonPath("$.content[0].subcategory.slug").value(mirrorless.slug()));

        mvc.perform(get("/products").param("category", top.slug()).param("sort", "price_desc").param("size", "2").param("page", "1"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content[*].name").value(contains("Bravo " + tag, "Charlie " + tag)));

        mvc.perform(get("/products").param("category", top.slug()).param("inStock", "true")
                .param("minPrice", "9000").param("maxPrice", "50000"))
                .andExpect(jsonPath("$.content[*].name").value(containsInAnyOrder("Alpha " + tag, "Charlie " + tag)));

        mvc.perform(get("/products").param("q", "RANGEFINDER").param("category", top.slug()))
                .andExpect(jsonPath("$.content[*].name").value(contains("Charlie " + tag)));
        mvc.perform(get("/products").param("q", "100%").param("category", top.slug()))
                .andExpect(jsonPath("$.content[*].name").value(contains("Bravo " + tag)));
        mvc.perform(get("/products").param("q", tag.toUpperCase()))
                .andExpect(jsonPath("$.totalElements").value(4));

        mvc.perform(get("/products").param("category", "no-such-category")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/products").param("sort", "bogus")).andExpect(status().isBadRequest());

        mvc.perform(get("/categories"))
                .andExpect(jsonPath("$[?(@.slug == '%s')].productCount".formatted(top.slug())).value(contains(4)))
                .andExpect(jsonPath("$[?(@.slug == '%s')].children[*].slug".formatted(top.slug()))
                        .value(contains(mirrorless.slug(), film.slug())));
    }

    @Test
    void detailResolvesLayoutAndHidesInactiveProducts() throws Exception {
        Cat top = category(unique("Audio"), null, 0);
        Cat sub = category(unique("Headphones"), top.id(), 0);
        String slug = product(unique("Studio Cans"), 19_900, 4, sub.id(), true, "Closed back");
        String sibling = product(unique("Earbuds"), 9_900, 4, sub.id(), true, "Tiny");
        String cousin = product(unique("Speaker"), 29_900, 4, top.id(), true, "Loud");
        String hidden = product(unique("Prototype"), 100, 1, sub.id(), false, "Secret");

        mvc.perform(get("/products/{slug}", slug))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.slug").value(slug))
                .andExpect(jsonPath("$.priceCents").value(19_900))
                .andExpect(jsonPath("$.imageUrl").exists())
                .andExpect(jsonPath("$.attributes.color").value("red"))
                .andExpect(jsonPath("$.category.id").value(top.id()))
                .andExpect(jsonPath("$.subcategory.id").value(sub.id()))
                .andExpect(jsonPath("$.layout.blocks[0].type").value("gallery"));

        mvc.perform(get("/products/{slug}", hidden)).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value(1002));
        mvc.perform(get("/products/{slug}/related", slug))
                .andExpect(jsonPath("$[*].slug").value(contains(sibling, cousin)));
    }

    @Test
    void layoutOverrideAndGlobalLayoutAreValidated() throws Exception {
        Cat top = category(unique("Kitchen"), null, 0);
        String body = json(mvc.perform(manager.auth(post("/admin/products")).contentType(MediaType.APPLICATION_JSON)
                .content(productJson(unique("Kettle"), 4_900, 5, top.id(), true, "Boils")
                        .replace("\"layoutOverride\": null", """
                                "layoutOverride": {"blocks": [{"id": "b", "type": "banner", "width": "full",
                                  "props": {"text": "Sale", "tone": "accent"}}]}""")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.layoutOverride.blocks[0].type").value("banner"))
                .andReturn());
        String slug = JsonPath.read(body, "$.slug");
        mvc.perform(get("/products/{slug}", slug)).andExpect(jsonPath("$.layout.blocks[0].props.tone").value("accent"));

        String block = """
                {"id": "%s", "type": "related", "width": "half", "props": {"limit": 4}}""";
        String tooMany = String.join(",", java.util.stream.IntStream.range(0, 21).mapToObj(i -> block.formatted("b" + i)).toList());
        List<String> invalid = List.of(
                "{\"blocks\": []}",
                "{\"blocks\": [" + tooMany + "]}",
                "{\"blocks\": [" + block.formatted("a") + "," + block.formatted("a") + "]}",
                "{\"blocks\": [" + block.formatted("") + "]}",
                "{\"blocks\": [" + block.formatted("a").replace("related", "carousel3d") + "]}",
                "{\"blocks\": [" + block.formatted("a").replace("half", "third") + "]}",
                "{\"blocks\": [" + block.formatted("a").replace("4", "40") + "]}");
        for (String layout : invalid) {
            mvc.perform(manager.auth(put("/admin/settings/product-layout")).contentType(MediaType.APPLICATION_JSON).content(layout))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(4005));
        }

        String original = json(mvc.perform(manager.auth(get("/admin/settings/product-layout"))).andReturn());
        String twenty = String.join(",", java.util.stream.IntStream.range(0, 20).mapToObj(i -> block.formatted("b" + i)).toList());
        mvc.perform(manager.auth(put("/admin/settings/product-layout")).contentType(MediaType.APPLICATION_JSON)
                .content("{\"blocks\": [" + twenty + "]}"))
                .andExpect(status().isOk());
        String other = product(unique("Toaster"), 2_900, 5, top.id(), true, "Toasts");
        mvc.perform(get("/products/{slug}", other)).andExpect(jsonPath("$.layout.blocks.length()").value(20));
        mvc.perform(manager.auth(put("/admin/settings/product-layout")).contentType(MediaType.APPLICATION_JSON).content(original))
                .andExpect(status().isOk());
    }

    @Test
    void categoryRulesAndSlugConflicts() throws Exception {
        Cat top = category(unique("Garden"), null, 0);
        Cat sub = category(unique("Tools"), top.id(), 0);

        mvc.perform(manager.auth(post("/admin/categories")).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Too deep", "parentId": "%s"}""".formatted(sub.id())))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(4003));

        mvc.perform(manager.auth(delete("/admin/categories/{id}", top.id())))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(4004));

        String name = unique("Shovel");
        product(name, 1_000, 1, sub.id(), true, "Digs");
        mvc.perform(manager.auth(post("/admin/products")).contentType(MediaType.APPLICATION_JSON)
                .content(productJson(name, 1_000, 1, sub.id(), true, "Digs again")))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(4001));
        mvc.perform(manager.auth(delete("/admin/categories/{id}", sub.id())))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(4004));

        Cat empty = category(unique("Empty"), top.id(), 1);
        mvc.perform(manager.auth(delete("/admin/categories/{id}", empty.id()))).andExpect(status().isNoContent());
        String tree = json(mvc.perform(manager.auth(get("/admin/categories"))).andReturn());
        assertThat(tree).doesNotContain(empty.id());
    }

    @Test
    void simultaneousCreatesWithOneSlugKeepOneAndAnswerTheRestWithAConflict() throws Exception {
        String categoryName = unique("Garden");
        var categories = concurrently(IntStream.range(0, 8).mapToObj(i -> manager.auth(post("/admin/categories"))
                .contentType(MediaType.APPLICATION_JSON).content("""
                        {"name": "%s", "parentId": null}""".formatted(categoryName))).toList());
        assertThat(tally(categories)).isEqualTo(Map.of("201", 1L, "409 code 4001", 7L));

        Cat top = category(unique("Sheds"), null, 0);
        String productName = unique("Rake");
        var products = concurrently(IntStream.range(0, 8).mapToObj(i -> manager.auth(post("/admin/products"))
                .contentType(MediaType.APPLICATION_JSON).content(productJson(productName, 900, 3, top.id(), true, "Rakes"))).toList());
        assertThat(tally(products)).isEqualTo(Map.of("201", 1L, "409 code 4001", 7L));
    }

    @Test
    void savingAProductKeepsTheUnitsCheckoutsReservedWhileTheFormWasOpen() throws Exception {
        Cat top = category(unique("Pantry"), null, 0);
        String name = unique("Jar");
        String slug = product(name, 1_000, 20, top.id(), true, "Holds");
        String id = JsonPath.read(json(mvc.perform(manager.auth(get("/admin/products")).param("q", name)).andReturn()), "$.content[0].id");
        Product jar = productRepository.findById(UUID.fromString(id)).orElseThrow();
        List<Login> customers = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            Login customer = signUp(UserRole.CUSTOMER);
            addToCart(customer, jar, 1);
            customers.add(customer);
        }
        for (Login customer : customers.subList(0, 3)) {
            checkout(customer);
        }

        List<RequestBuilder> busy = new ArrayList<>(customers.subList(3, 6).stream().map(c -> c.auth(post("/checkout"))).toList());
        busy.add(manager.auth(put("/admin/products/{id}", id)).contentType(MediaType.APPLICATION_JSON)
                .content(withExpectedStock(productJson(name, 1_200, 25, top.id(), true, "Holds more"), 20)));
        assertThat(tally(concurrently(busy))).isEqualTo(Map.of("200", 4L));

        mvc.perform(get("/products/{slug}", slug)).andExpect(jsonPath("$.stock").value(20 - 6 + 5))
                .andExpect(jsonPath("$.priceCents").value(1_200));
    }

    @Test
    void aSaveThatWouldTakeStockBelowZeroIsAConflictAndChangesNothing() throws Exception {
        Cat top = category(unique("Cellar"), null, 0);
        String name = unique("Crate");
        String slug = product(name, 1_000, 4, top.id(), true, "Stacks");
        String id = JsonPath.read(json(mvc.perform(manager.auth(get("/admin/products")).param("q", name)).andReturn()), "$.content[0].id");
        Login buyer = signUp(UserRole.CUSTOMER);
        addToCart(buyer, productRepository.findById(UUID.fromString(id)).orElseThrow(), 3);
        checkout(buyer);

        mvc.perform(manager.auth(put("/admin/products/{id}", id)).contentType(MediaType.APPLICATION_JSON)
                .content(withExpectedStock(productJson(name, 900, 0, top.id(), true, "Stacks"), 4)))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value(4008));
        mvc.perform(manager.auth(put("/admin/products/{id}", id)).contentType(MediaType.APPLICATION_JSON)
                .content(productJson(name, 900, 0, top.id(), true, "Stacks")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors[0].field").value("expectedStock"));
        mvc.perform(get("/products/{slug}", slug)).andExpect(jsonPath("$.stock").value(1)).andExpect(jsonPath("$.priceCents").value(1_000));

        mvc.perform(manager.auth(put("/admin/products/{id}", id)).contentType(MediaType.APPLICATION_JSON)
                .content(withExpectedStock(productJson(name, 900, 3, top.id(), true, "Stacks"), 4)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.stock").value(0)).andExpect(jsonPath("$.priceCents").value(900));
    }

    @Test
    void lowStockMeansOneToFiveLeft() throws Exception {
        for (int stock : new int[] { 0, 1, 5, 6 }) {
            mvc.perform(get("/products/{slug}", newProduct(1_000, stock).getSlug()))
                    .andExpect(jsonPath("$.stock").value(stock))
                    .andExpect(jsonPath("$.lowStock").value(stock == 1 || stock == 5));
        }
    }

    @Test
    void productsArePricedInTheStoreCurrencyOnly() throws Exception {
        Cat top = category(unique("Toys"), null, 0);
        String euroKite = productJson(unique("Kite"), 1_500, 2, top.id(), true, "Flies").replace("\"usd\"", "\"eur\"");
        mvc.perform(manager.auth(post("/admin/products")).contentType(MediaType.APPLICATION_JSON).content(euroKite))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(4006));

        String slug = product(unique("Yoyo"), 500, 2, top.id(), true, "Spins");
        String id = JsonPath.read(json(mvc.perform(get("/products/{slug}", slug)).andReturn()), "$.id");
        mvc.perform(manager.auth(put("/admin/products/{id}", id)).contentType(MediaType.APPLICATION_JSON)
                .content(withExpectedStock(productJson(unique("Yoyo"), 500, 2, top.id(), true, "Spins").replace("\"usd\"", "\"gbp\""), 2)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value(4006));
        mvc.perform(get("/products/{slug}", slug)).andExpect(jsonPath("$.currency").value("usd"));
    }

    @Test
    void adminSeesInactiveProductsAndSoftDeleteHidesThem() throws Exception {
        Cat top = category(unique("Office"), null, 0);
        String tag = unique("desk");
        product("Lamp " + tag, 3_000, 2, top.id(), false, "Draft");
        String body = json(mvc.perform(manager.auth(get("/admin/products")).param("q", tag).param("active", "false"))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].active").value(false))
                .andExpect(jsonPath("$.content[0].categoryId").value(top.id()))
                .andReturn());
        String id = JsonPath.read(body, "$.content[0].id");

        mvc.perform(manager.auth(delete("/admin/products/{id}", id))).andExpect(status().isNoContent());
        mvc.perform(manager.auth(get("/admin/products/{id}", id))).andExpect(status().isNotFound());
        mvc.perform(manager.auth(delete("/admin/categories/{id}", top.id()))).andExpect(status().isNoContent());
    }
}
