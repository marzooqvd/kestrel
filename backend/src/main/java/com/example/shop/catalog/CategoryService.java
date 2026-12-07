package com.example.shop.catalog;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.catalog.CatalogDtos.CategoryInput;
import com.example.shop.catalog.CatalogDtos.CategoryResponse;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.common.exception.UniqueIndex;
import com.example.shop.common.utils.Slugs;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class CategoryService {
    private static final Comparator<Category> ORDER = Comparator.comparingInt(Category::getPosition)
            .thenComparing(Category::getName, String.CASE_INSENSITIVE_ORDER);

    private final CategoryRepository categories;
    private final ProductRepository products;

    public Map<UUID, Category> index() {
        return categories.findAll().stream().collect(Collectors.toMap(Category::getId, Function.identity()));
    }

    public Set<UUID> withChildren(Category category) {
        return Stream.concat(Stream.of(category), categories.findAll().stream()
                .filter(c -> category.getId().equals(c.getParentId())))
                .map(Category::getId)
                .collect(Collectors.toSet());
    }

    @Transactional(readOnly = true)
    public List<CategoryResponse> tree(boolean includeInactiveProducts) {
        List<Category> all = categories.findAll().stream().sorted(ORDER).toList();
        Map<UUID, Long> counts = new HashMap<>();
        for (Object[] row : products.countByCategory(includeInactiveProducts)) {
            counts.put((UUID) row[0], (Long) row[1]);
        }
        return all.stream().filter(c -> c.getParentId() == null).map(top -> {
            List<CategoryResponse> children = all.stream().filter(c -> top.getId().equals(c.getParentId()))
                    .map(c -> response(c, counts.getOrDefault(c.getId(), 0L), List.of()))
                    .toList();
            long total = counts.getOrDefault(top.getId(), 0L) + children.stream().mapToLong(CategoryResponse::productCount).sum();
            return response(top, total, children);
        }).toList();
    }

    @Transactional
    public CategoryResponse create(CategoryInput input) {
        Category category = new Category();
        apply(category, input);
        return response(save(category), 0, List.of());
    }

    @Transactional
    public CategoryResponse update(UUID id, CategoryInput input) {
        Category category = get(id);
        if (input.parentId() != null && categories.existsByParentId(id)) {
            throw new AppException(ErrorCode.INVALID_PARENT_CATEGORY);
        }
        apply(category, input);
        save(category);
        return tree(true).stream()
                .flatMap(c -> Stream.concat(Stream.of(c), c.children().stream()))
                .filter(c -> c.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    @Transactional
    public void delete(UUID id) {
        Category category = get(id);
        if (categories.existsByParentId(id) || products.existsByCategoryId(id)) {
            throw new AppException(ErrorCode.CATEGORY_NOT_EMPTY);
        }
        categories.delete(category);
    }

    private void apply(Category category, CategoryInput input) {
        if (input.parentId() != null) {
            Category parent = categories.findById(input.parentId())
                    .orElseThrow(() -> new AppException(ErrorCode.INVALID_PARENT_CATEGORY));
            if (parent.getParentId() != null || parent.getId().equals(category.getId())) {
                throw new AppException(ErrorCode.INVALID_PARENT_CATEGORY);
            }
        }
        String slug = Slugs.of(input.slug(), input.name());
        categories.findBySlug(slug).filter(other -> !other.getId().equals(category.getId())).ifPresent(other -> {
            throw new AppException(ErrorCode.SLUG_TAKEN, slug);
        });
        category.setName(input.name().trim());
        category.setSlug(slug);
        category.setDescription(input.description());
        category.setParentId(input.parentId());
        category.setImageUrl(input.imageUrl());
        category.setPosition(input.position() == null ? 0 : input.position());
    }

    private Category save(Category category) {
        return UniqueIndex.write("ux_categories_slug_active", () -> categories.saveAndFlush(category),
                () -> new AppException(ErrorCode.SLUG_TAKEN, category.getSlug()));
    }

    private Category get(UUID id) {
        return categories.findById(id).orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "Category"));
    }

    private static CategoryResponse response(Category c, long productCount, List<CategoryResponse> children) {
        return new CategoryResponse(c.getId(), c.getName(), c.getSlug(), c.getDescription(), c.getImageUrl(),
                c.getPosition(), c.getParentId(), productCount, children);
    }
}
