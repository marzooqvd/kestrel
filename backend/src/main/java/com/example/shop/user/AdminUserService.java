package com.example.shop.user;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.query.criteria.HibernateCriteriaBuilder;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.shop.auth.FitsBcrypt;
import com.example.shop.auth.RefreshTokenRepository;
import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.common.exception.UniqueIndex;
import com.example.shop.common.web.PageResponse;

import jakarta.persistence.criteria.Predicate;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@Transactional
public class AdminUserService {
    private final UserRepository users;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties props;

    public record CreateUserRequest(
            @NotBlank @Size(max = 100) String firstName,
            @NotBlank @Size(max = 100) String lastName,
            @NotBlank @Email @Size(max = 255) String email,
            @NotBlank @Size(min = 8) @FitsBcrypt String password,
            @NotNull UserRole role) {
    }

    public record UpdateUserRequest(UserRole role, Boolean active) {
    }

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> list(String q, UserRole role, Integer page, Integer size) {
        Specification<User> spec = (root, query, cb) -> {
            HibernateCriteriaBuilder hcb = (HibernateCriteriaBuilder) cb;
            List<Predicate> where = new ArrayList<>();
            if (role != null) {
                where.add(cb.equal(root.get("role"), role));
            }
            if (q != null && !q.isBlank()) {
                String pattern = "%" + q.trim().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(hcb.ilike(root.get("email"), pattern, '\\'), hcb.ilike(root.get("firstName"), pattern, '\\'),
                        hcb.ilike(root.get("lastName"), pattern, '\\')));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        var result = users.findAll(spec, PageResponse.pageable(page, size, 20,
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"))));
        return PageResponse.of(result, list -> list.stream().map(u -> UserResponse.of(u, props.s3())).toList());
    }

    public UserResponse create(CreateUserRequest request) {
        if (users.existsByEmail(request.email())) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        User user = UniqueIndex.write("ux_users_email_active", () -> users.saveAndFlush(User.of(request.firstName().trim(),
                request.lastName().trim(), request.email(), passwordEncoder.encode(request.password()), request.role())),
                () -> new AppException(ErrorCode.EMAIL_ALREADY_REGISTERED));
        return UserResponse.of(user, props.s3());
    }

    public UserResponse update(UUID actingAdminId, UUID id, UpdateUserRequest request) {
        User user = users.findById(id).orElseThrow(() -> new AppException(ErrorCode.RESOURCE_NOT_FOUND, "User"));
        boolean demotesSelf = request.role() != null && request.role() != UserRole.ADMIN;
        boolean deactivatesSelf = Boolean.FALSE.equals(request.active());
        if (id.equals(actingAdminId) && (demotesSelf || deactivatesSelf)) {
            throw new AppException(ErrorCode.CANNOT_MODIFY_SELF);
        }
        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.active() != null) {
            user.setActive(request.active());
            if (!request.active()) {
                refreshTokens.revokeAllForUser(id, Instant.now());
            }
        }
        return UserResponse.of(users.saveAndFlush(user), props.s3());
    }
}
