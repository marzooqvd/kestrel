package com.example.shop.user;

import java.time.Instant;
import java.util.UUID;

import com.example.shop.common.config.AppProperties;

public record UserResponse(
        UUID id, String firstName, String lastName, String email, UserRole role, String avatarUrl, boolean active,
        Instant createdAt) {

    public static UserResponse of(User user, AppProperties.S3 s3) {
        return new UserResponse(user.getId(), user.getFirstName(), user.getLastName(), user.getEmail(), user.getRole(),
                s3.publicUrl(user.getAvatarKey()), user.isActive(), user.getCreatedAt());
    }
}
