package com.example.shop.user;

import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.example.shop.auth.FitsBcrypt;
import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.storage.StorageService;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class ProfileService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final StorageService storage;
    private final AppProperties props;

    public record ProfileRequest(@NotBlank @Size(max = 100) String firstName, @NotBlank @Size(max = 100) String lastName) {
    }

    public record PasswordRequest(@NotBlank String currentPassword, @NotBlank @Size(min = 8) @FitsBcrypt String newPassword) {
    }

    @Transactional(readOnly = true)
    public UserResponse get(UUID userId) {
        return UserResponse.of(find(userId), props.s3());
    }

    public UserResponse update(UUID userId, ProfileRequest request) {
        User user = find(userId);
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        return UserResponse.of(users.saveAndFlush(user), props.s3());
    }

    public void changePassword(UUID userId, PasswordRequest request) {
        User user = find(userId);
        if (user.getPasswordHash() == null || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new AppException(ErrorCode.WRONG_PASSWORD);
        }
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
    }

    public UserResponse setAvatar(UUID userId, MultipartFile file) {
        User user = find(userId);
        String uploaded = storage.putPublicImage(avatarFolder(userId), file);
        if (user.getAvatarKey() != null) {
            storage.delete(user.getAvatarKey());
        }
        user.setAvatarKey(uploaded);
        return UserResponse.of(users.saveAndFlush(user), props.s3());
    }

    public static String avatarFolder(UUID userId) {
        return "avatars/" + userId;
    }

    private User find(UUID userId) {
        return users.findById(userId).orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "User"));
    }
}
