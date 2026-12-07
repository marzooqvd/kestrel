package com.example.shop.common.config;

import java.net.URI;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import com.example.shop.common.ratelimit.RateLimit;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @NotBlank String websiteUrl,
        @NotNull List<String> corsOrigins,
        @NotNull @Pattern(regexp = "[a-z]{3}") String storeCurrency,
        @Valid @NotNull Jwt jwt,
        @Valid @NotNull Stripe stripe,
        @Valid @NotNull S3 s3,
        @NotNull Map<RateLimit, @Valid @NotNull RateLimitRule> rateLimits) {

    public record Jwt(
            @NotBlank @Size(min = 32) String accessTokenSecret,
            @NotNull Duration accessTokenTtl,
            @NotNull Duration refreshTokenTtl) {
    }

    public record Stripe(
            @NotBlank @Pattern(regexp = NO_WHITESPACE) String secretKey,
            @NotBlank @Pattern(regexp = NO_WHITESPACE) String publishableKey,
            @NotBlank @Pattern(regexp = NO_WHITESPACE) String webhookSecret,
            @NotNull URI apiBase,
            @NotNull Duration connectTimeout,
            @NotNull Duration readTimeout) {
        private static final String NO_WHITESPACE = "\\S+";
    }

    public record RateLimitRule(@Positive int limit, @NotNull Duration window) {
    }

    public record S3(
            @NotNull URI endpoint,
            @NotBlank String bucket,
            @NotBlank String publicBaseUrl,
            @NotBlank String region,
            @NotBlank String accessKeyId,
            @NotBlank String secretAccessKey) {

        public static final String PUBLIC_PREFIX = "public/";

        public String publicUrl(String key) {
            return key == null ? null : publicBaseUrl + "/" + key.substring(PUBLIC_PREFIX.length());
        }
    }
}
