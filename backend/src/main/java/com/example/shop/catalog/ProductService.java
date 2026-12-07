package com.example.shop.catalog;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.catalog.CatalogDtos.AdminProduct;
import com.example.shop.catalog.CatalogDtos.AdminProductQuery;
import com.example.shop.catalog.CatalogDtos.CategoryRef;
import com.example.shop.catalog.CatalogDtos.ProductDetail;
import com.example.shop.catalog.CatalogDtos.ProductInput;
import com.example.shop.catalog.CatalogDtos.ProductQuery;
import com.example.shop.catalog.CatalogDtos.ProductSummary;
import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.common.exception.UniqueIndex;
import com.example.shop.common.utils.Slugs;
import com.example.shop.common.web.PageResponse;

import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {
    private static final int DEFAULT_PAGE_SIZE = 24;

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final CategoryService categoryService;
    private final LayoutService layoutService;
    private final AppProperties props;
    private final JdbcClient jdbc;

    private record Filter(Set<UUID> categoryIds, String q, Long minPrice, Long maxPrice, Boolean inStock, Boolean active) {
    }

    public PageResponse<ProductSummary> search(ProductQuery query) {
        Set<UUID> categoryIds = null;
        if (query.subcategory() != null && !query.subcategory().isBlank()) {
            categoryIds = categories.findBySlug(query.subcategory()).map(c -> Set.of(c.getId())).orElse(Set.of());
        } else if (query.category() != null && !query.category().isBlank()) {
            categoryIds = categories.findBySlug(query.category()).map(categoryService::withChildren).orElse(Set.of());
        }
        Filter filter = new Filter(categoryIds, query.q(), query.minPrice(), query.maxPrice(), query.inStock(), true);
        var page = products.findAll(spec(filter), PageResponse.pageable(query.page(), query.size(), DEFAULT_PAGE_SIZE, sort(query.sort())));
        return PageResponse.of(page, this::summaries);
    }

    public ProductDetail detail(String slug) {
        Product product = products.findBySlug(slug).filter(Product::isActive)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Product"));
        return detail(product, categoryService.index());
    }

    public List<ProductSummary> related(String slug, int limit) {
        Product product = products.findBySlug(slug).filter(Product::isActive)
                .orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Product"));
        Map<UUID, Category> index = categoryService.index();
        Category category = index.get(product.getCategoryId());
        Category top = category.getParentId() == null ? category : index.get(category.getParentId());
        return summaries(products.findRelated(product.getId(), product.getCategoryId(), categoryService.withChildren(top),
                Limit.of(Math.clamp(limit, 1, 12))));
    }

    public PageResponse<AdminProduct> adminSearch(AdminProductQuery query) {
        Set<UUID> categoryIds = query.category() == null ? null
                : categories.findById(query.category()).map(categoryService::withChildren).orElse(Set.of());
        Filter filter = new Filter(categoryIds, query.q(), null, null, null, query.active());
        var page = products.findAll(spec(filter), PageResponse.pageable(query.page(), query.size(), DEFAULT_PAGE_SIZE, sort(query.sort())));
        Map<UUID, Category> index = categoryService.index();
        return PageResponse.of(page, list -> list.stream().map(p -> admin(p, index)).toList());
    }

    public AdminProduct adminGet(UUID id) {
        return admin(get(id), categoryService.index());
    }

    @Transactional
    public AdminProduct create(ProductInput input) {
        Product product = new Product();
        apply(product, input);
        product.setStock(input.stock());
        return admin(save(product), categoryService.index());
    }

    @Transactional
    public AdminProduct update(UUID id, ProductInput input) {
        Product product = get(id);
        apply(product, input);
        int delta = input.stock() - input.expectedStock();
        product.setStock(jdbc.sql("UPDATE products SET stock = stock + ?, updated_at = now() WHERE id = ? AND stock + ? >= 0 RETURNING stock")
                .params(delta, id, delta).query(Integer.class).optional()
                .orElseThrow(() -> new AppException(ErrorCode.STOCK_BELOW_ZERO)));
        return admin(save(product), categoryService.index());
    }

    @Transactional
    public void delete(UUID id) {
        products.delete(get(id));
    }

    public List<ProductSummary> summaries(List<Product> list) {
        Map<UUID, Category> index = categoryService.index();
        return list.stream().map(p -> summary(p, index)).toList();
    }

    private void apply(Product product, ProductInput input) {
        if (!input.currency().equals(props.storeCurrency())) {
            throw new AppException(ErrorCode.CURRENCY_NOT_SUPPORTED, props.storeCurrency());
        }
        if (!categories.existsById(input.categoryId())) {
            throw new AppException(ErrorCode.INVALID_CATEGORY, input.categoryId());
        }
        String slug = Slugs.of(input.slug(), input.name());
        products.findBySlug(slug).filter(other -> !other.getId().equals(product.getId())).ifPresent(other -> {
            throw new AppException(ErrorCode.SLUG_TAKEN, slug);
        });
        product.setName(input.name().trim());
        product.setSlug(slug);
        product.setDescription(input.description());
        product.setPriceCents(input.priceCents());
        product.setCurrency(input.currency());
        product.setCategoryId(input.categoryId());
        product.setImages(new ArrayList<>(input.images()));
        product.setAttributes(new LinkedHashMap<>(input.attributes()));
        product.setActive(input.active());
        product.setLayoutOverride(input.layoutOverride() == null ? null : input.layoutOverride().validated());
    }

    private Product save(Product product) {
        return UniqueIndex.write("ux_products_slug_active", () -> products.saveAndFlush(product),
                () -> new AppException(ErrorCode.SLUG_TAKEN, product.getSlug()));
    }

    private Product get(UUID id) {
        return products.findById(id).orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Product"));
    }

    private ProductSummary summary(Product p, Map<UUID, Category> index) {
        Category category = index.get(p.getCategoryId());
        Category top = category.getParentId() == null ? category : index.get(category.getParentId());
        return new ProductSummary(p.getId(), p.getSlug(), p.getName(), p.getPriceCents(), p.getCurrency(), p.getStock(),
                p.isLowStock(), p.firstImage(), CategoryRef.of(top), top == category ? null : CategoryRef.of(category));
    }

    private ProductDetail detail(Product p, Map<UUID, Category> index) {
        Layout layout = p.getLayoutOverride() != null ? p.getLayoutOverride() : layoutService.global();
        return new ProductDetail(summary(p, index), p.getDescription(), p.getImages(), p.getAttributes(), layout);
    }

    private AdminProduct admin(Product p, Map<UUID, Category> index) {
        return new AdminProduct(detail(p, index), p.getCategoryId(), p.isActive(), p.getLayoutOverride(), p.getCreatedAt(),
                p.getUpdatedAt());
    }

    private static Sort sort(String sort) {
        return switch (sort == null ? "newest" : sort) {
            case "newest" -> Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
            case "price_asc" -> Sort.by(Sort.Order.asc("priceCents"), Sort.Order.asc("id"));
            case "price_desc" -> Sort.by(Sort.Order.desc("priceCents"), Sort.Order.asc("id"));
            case "name_asc" -> Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id"));
            default -> throw new AppException(ErrorCode.INVALID_REQUEST);
        };
    }

    private static Specification<Product> spec(Filter f) {
        return (root, query, cb) -> {
            HibernateCriteriaBuilder hcb = (HibernateCriteriaBuilder) cb;
            List<Predicate> where = new ArrayList<>();
            if (f.categoryIds() != null) {
                where.add(f.categoryIds().isEmpty() ? cb.disjunction() : root.get("categoryId").in((Collection<UUID>) f.categoryIds()));
            }
            if (f.q() != null && !f.q().isBlank()) {
                String pattern = "%" + f.q().trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(hcb.ilike(root.get("name"), pattern, '\\'), hcb.ilike(root.get("description"), pattern, '\\')));
            }
            if (f.minPrice() != null) {
                where.add(cb.ge(root.get("priceCents"), f.minPrice()));
            }
            if (f.maxPrice() != null) {
                where.add(cb.le(root.get("priceCents"), f.maxPrice()));
            }
            if (Boolean.TRUE.equals(f.inStock())) {
                where.add(cb.gt(root.get("stock"), 0));
            }
            if (f.active() != null) {
                where.add(cb.equal(root.get("active"), f.active()));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
    }
}
