package com.example.shop.catalog;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.example.shop.catalog.CatalogDtos.AdminProduct;
import com.example.shop.catalog.CatalogDtos.AdminProductQuery;
import com.example.shop.catalog.CatalogDtos.CategoryInput;
import com.example.shop.catalog.CatalogDtos.CategoryResponse;
import com.example.shop.catalog.CatalogDtos.ProductInput;
import com.example.shop.common.web.PageResponse;
import com.example.shop.storage.StorageService;

import jakarta.validation.Valid;
import jakarta.validation.groups.Default;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminCatalogController {
    private final ProductService productService;
    private final CategoryService categoryService;
    private final LayoutService layoutService;
    private final StorageService storage;

    @GetMapping("/products")
    public PageResponse<AdminProduct> products(AdminProductQuery query) {
        return productService.adminSearch(query);
    }

    @GetMapping("/products/{id}")
    public AdminProduct product(@PathVariable UUID id) {
        return productService.adminGet(id);
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminProduct createProduct(@Valid @RequestBody ProductInput input) {
        return productService.create(input);
    }

    @PutMapping("/products/{id}")
    public AdminProduct updateProduct(@PathVariable UUID id,
            @Validated({ Default.class, ProductInput.Update.class }) @RequestBody ProductInput input) {
        return productService.update(id, input);
    }

    @DeleteMapping("/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProduct(@PathVariable UUID id) {
        productService.delete(id);
    }

    public record UploadResponse(String url) {
    }

    @PostMapping("/uploads")
    public UploadResponse upload(@RequestParam("file") MultipartFile file) {
        return new UploadResponse(storage.publicUrl(storage.putPublicImage("products", file)));
    }

    @GetMapping("/categories")
    public List<CategoryResponse> categories() {
        return categoryService.tree(true);
    }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public CategoryResponse createCategory(@Valid @RequestBody CategoryInput input) {
        return categoryService.create(input);
    }

    @PutMapping("/categories/{id}")
    public CategoryResponse updateCategory(@PathVariable UUID id, @Valid @RequestBody CategoryInput input) {
        return categoryService.update(id, input);
    }

    @DeleteMapping("/categories/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteCategory(@PathVariable UUID id) {
        categoryService.delete(id);
    }

    @GetMapping("/settings/product-layout")
    public Layout layout() {
        return layoutService.global();
    }

    @PutMapping("/settings/product-layout")
    public Layout updateLayout(@RequestBody Layout layout) {
        return layoutService.update(layout);
    }
}
