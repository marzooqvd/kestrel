package com.example.shop.catalog;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

public interface ProductRepository extends JpaRepository<Product, UUID>, JpaSpecificationExecutor<Product> {
    Optional<Product> findBySlug(String slug);

    boolean existsByCategoryId(UUID categoryId);

    List<Product> findByActiveTrueAndStockLessThanEqualOrderByStockAscNameAsc(int stock);

    @Query("""
            select p from Product p
            where p.active = true and p.id <> :productId and p.categoryId in :categoryIds
            order by case when p.categoryId = :categoryId then 0 else 1 end, p.createdAt desc""")
    List<Product> findRelated(UUID productId, UUID categoryId, Collection<UUID> categoryIds, Limit limit);

    @Query("select p.categoryId, count(p) from Product p where p.active = true or :includeInactive = true group by p.categoryId")
    List<Object[]> countByCategory(boolean includeInactive);
}
