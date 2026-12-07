package com.example.shop.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import com.example.shop.auth.AuthDtos.AuthResponse;
import com.example.shop.auth.AuthDtos.LoginRequest;
import com.example.shop.auth.AuthDtos.RegisterRequest;
import com.example.shop.common.config.AppProperties;
import com.example.shop.common.exception.AppException;
import com.example.shop.common.exception.ErrorCode;
import com.example.shop.common.exception.UniqueIndex;
import com.example.shop.common.ratelimit.RateLimit;
import com.example.shop.common.ratelimit.RateLimiter;
import com.example.shop.common.utils.EmailUtils;
import com.example.shop.user.User;
import com.example.shop.user.UserRepository;
import com.example.shop.user.UserResponse;
import com.example.shop.user.UserRole;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final TransactionDefinition OWN_TRANSACTION =
            new DefaultTransactionDefinition(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

    private final UserRepository users;
    private final RefreshTokenRepository tokens;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final AppProperties props;
    private final PlatformTransactionManager transactionManager;
    private final RateLimiter rateLimiter;

    public record Session(AuthResponse response, String refreshToken) {
    }

    @Transactional
    public Session register(RegisterRequest request) {
        if (users.existsByEmail(request.email())) {
            throw new AppException(ErrorCode.EMAIL_ALREADY_REGISTERED);
        }
        User user = UniqueIndex.write("ux_users_email_active", () -> users.saveAndFlush(User.of(request.firstName().trim(),
                request.lastName().trim(), request.email(), passwordEncoder.encode(request.password()), UserRole.CUSTOMER)),
                () -> new AppException(ErrorCode.EMAIL_ALREADY_REGISTERED));
        return startSession(user, UUID.randomUUID(), null);
    }

    @Transactional
    public Session login(LoginRequest request) {
        String email = EmailUtils.normalize(request.email());
        rateLimiter.requireUnderLimit(RateLimit.FAILED_LOGIN_PER_EMAIL, email);
        User user = users.findByEmail(request.email())
                .filter(u -> u.getPasswordHash() != null && passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> {
                    rateLimiter.acquire(RateLimit.FAILED_LOGIN_PER_EMAIL, email);
                    return new AppException(ErrorCode.INVALID_CREDENTIALS);
                });
        if (!user.isActive()) {
            throw new AppException(ErrorCode.ACCOUNT_DISABLED);
        }
        return startSession(user, UUID.randomUUID(), null);
    }

    public Session refresh(String rawToken) {
        return new TransactionTemplate(transactionManager, OWN_TRANSACTION).execute(status -> rotate(rawToken))
                .orElseThrow(() -> new AppException(ErrorCode.INVALID_REFRESH_TOKEN));
    }

    private Optional<Session> rotate(String rawToken) {
        RefreshToken token = tokens.findByTokenHash(hash(rawToken)).orElse(null);
        if (token == null) {
            return Optional.empty();
        }
        if (token.getRevokedAt() != null) {
            if (token.getReplacedBy() != null) {
                log.warn("Refresh token reuse for user {}, revoking family {}", token.getUserId(), token.getFamilyId());
                tokens.revokeFamily(token.getFamilyId(), Instant.now());
            }
            return Optional.empty();
        }
        User user = users.findById(token.getUserId()).filter(User::isActive).orElse(null);
        if (token.getExpiresAt().isBefore(Instant.now()) || user == null) {
            tokens.revokeFamily(token.getFamilyId(), Instant.now());
            return Optional.empty();
        }
        return Optional.of(startSession(user, token.getFamilyId(), token));
    }

    @Transactional
    public void logout(String rawToken) {
        if (rawToken != null) {
            tokens.findByTokenHash(hash(rawToken)).ifPresent(t -> tokens.revokeFamily(t.getFamilyId(), Instant.now()));
        }
    }

    private Session startSession(User user, UUID familyId, RefreshToken previous) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        RefreshToken next = tokens.save(RefreshToken.issue(user.getId(), familyId, hash(raw),
                Instant.now().plus(props.jwt().refreshTokenTtl())));
        if (previous != null) {
            previous.rotateTo(next.getId());
        }
        AuthResponse body = new AuthResponse(accessToken(user), props.jwt().accessTokenTtl().toSeconds(),
                UserResponse.of(user, props.s3()));
        return new Session(body, raw);
    }

    private String accessToken(User user) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(user.getId().toString())
                .claim("role", user.getRole().name())
                .issuedAt(now)
                .expiresAt(now.plus(props.jwt().accessTokenTtl()))
                .build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    static String hash(String raw) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
