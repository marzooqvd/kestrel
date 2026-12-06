package com.example.shop.catalog;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.example.shop.catalog.CatalogDtos.CategoryResponse;
import com.example.shop.catalog.CatalogDtos.ProductDetail;
import com.example.shop.catalog.CatalogDtos.ProductQuery;
import com.example.shop.catalog.CatalogDtos.ProductSummary;
import com.example.shop.common.web.PageResponse;

import lombok.RequiredArgsConstructor;

@RestController
@RequiredArgsConstructor
public class CatalogController {
    private final CategoryService categoryService;
    private final ProductService productService;

    @GetMapping("/categories")
    public List<CategoryResponse> categories() {
        return categoryService.tree(false);
    }

    @GetMapping("/products")
    public PageResponse<ProductSummary> products(ProductQuery query) {
        return productService.search(query);
    }

    @GetMapping("/products/{slug}")
    public ProductDetail product(@PathVariable String slug) {
        return productService.detail(slug);
    }

    @GetMapping("/products/{slug}/related")
    public List<ProductSummary> related(@PathVariable String slug, @RequestParam(defaultValue = "4") int limit) {
        return productService.related(slug, limit);
    }
}
