package com.example.shop.catalog;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public final class CatalogDtos {
    private CatalogDtos() {
    }

    public record CategoryRef(UUID id, String name, String slug) {
        static CategoryRef of(Category category) {
            return category == null ? null : new CategoryRef(category.getId(), category.getName(), category.getSlug());
        }
    }

    public record CategoryResponse(
            UUID id, String name, String slug, String description, String imageUrl, int position, UUID parentId,
            long productCount, List<CategoryResponse> children) {
    }

    public record CategoryInput(
            @NotBlank @Size(max = 120) String name,
            @Size(max = 140) String slug,
            String description,
            UUID parentId,
            @Size(max = 1024) String imageUrl,
            Integer position) {
    }

    public record ProductSummary(
            UUID id, String slug, String name, long priceCents, String currency, int stock, boolean lowStock,
            String imageUrl, CategoryRef category, CategoryRef subcategory) {
    }

    public record ProductDetail(
            @JsonUnwrapped ProductSummary summary, String description, List<String> images,
            Map<String, String> attributes, Layout layout) {
    }

    public record AdminProduct(
            @JsonUnwrapped ProductDetail detail, UUID categoryId, boolean active, Layout layoutOverride,
            Instant createdAt, Instant updatedAt) {
    }

    public record ProductInput(
            @NotBlank @Size(max = 200) String name,
            @Size(max = 220) String slug,
            @NotNull String description,
            @NotNull @PositiveOrZero Long priceCents,
            @NotNull @Pattern(regexp = "[a-z]{3}") String currency,
            @NotNull @PositiveOrZero Integer stock,
            @NotNull(groups = ProductInput.Update.class) @PositiveOrZero Integer expectedStock,
            @NotNull UUID categoryId,
            @NotNull List<@NotBlank @Size(max = 1024) String> images,
            @NotNull Map<String, String> attributes,
            @NotNull Boolean active,
            Layout layoutOverride) {
        public interface Update {
        }
    }

    public record ProductQuery(
            String category, String subcategory, String q, Long minPrice, Long maxPrice, Boolean inStock, String sort,
            Integer page, Integer size) {
    }

    public record AdminProductQuery(String q, UUID category, Boolean active, String sort, Integer page, Integer size) {
    }
}
