package com.example.shop.catalog;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;

import com.example.shop.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "products")
@SQLDelete(sql = "UPDATE products SET deleted_at = now() WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
public class Product extends BaseEntity {
    public static final int LOW_STOCK_THRESHOLD = 5;

    private UUID categoryId;
    private String name;
    private String slug;
    private String description = "";
    private long priceCents;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(length = 3)
    private String currency;

    @Column(updatable = false)
    private int stock;

    @JdbcTypeCode(SqlTypes.JSON)
    private List<String> images = new ArrayList<>();

    @JdbcTypeCode(SqlTypes.JSON)
    private Map<String, String> attributes = new LinkedHashMap<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "layout")
    private Layout layoutOverride;

    @Column(name = "is_active")
    private boolean active = true;

    public boolean isLowStock() {
        return stock > 0 && stock <= LOW_STOCK_THRESHOLD;
    }

    public String firstImage() {
        return images.isEmpty() ? null : images.getFirst();
    }
}
