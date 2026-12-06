package com.example.shop.user;

import java.time.Instant;

import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;

import com.example.shop.common.converter.EmailConverter;
import com.example.shop.common.entity.BaseEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "users")
@SQLDelete(sql = "UPDATE users SET deleted_at = now() WHERE id = ?")
@SQLRestriction("deleted_at IS NULL")
@Getter
@Setter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {
    @Column(nullable = false, length = 100)
    private String firstName;

    @Column(nullable = false, length = 100)
    private String lastName;

    @Convert(converter = EmailConverter.class)
    @Column(nullable = false, length = 255)
    private String email;

    private String passwordHash;

    @Column(nullable = false, length = 32)
    @Enumerated(EnumType.STRING)
    private UserRole role = UserRole.CUSTOMER;

    private Instant emailVerifiedAt;

    @Column(name = "is_active", nullable = false)
    private boolean active = false;
}
