package com.example.shop.catalog;

import java.util.UUID;

import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import com.example.shop.common.entity.BaseEntity;

import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

/** Two levels only: parentId null is a category, otherwise a subcategory of a top-level one. */
@Entity
@Table(name = "categories")
@SQLDelete(sql = "UPDATE categories SET deleted_at = now() WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
public class Category extends BaseEntity {
    private UUID parentId;
    private String name;
    private String slug;
    private String description;
    private String imageUrl;
    private int position;
}
