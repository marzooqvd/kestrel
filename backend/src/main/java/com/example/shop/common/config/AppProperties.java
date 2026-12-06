package com.example.shop.common.config;

import java.net.URI;
import java.time.Duration;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@Validated
@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @NotBlank String websiteUrl,
        @NotNull List<String> corsOrigins,
        @NotNull @Pattern(regexp = "[a-z]{3}") String storeCurrency,
        @Valid @NotNull Jwt jwt,
        @Valid @NotNull Stripe stripe,
        @Valid @NotNull S3 s3) {

    public record Jwt(
            @NotBlank @Size(min = 32) String accessTokenSecret,
            @NotNull Duration accessTokenTtl,
            @NotNull Duration refreshTokenTtl) {
    }

    /** webhookSecret stays empty until `stripe listen` prints one; the webhook rejects every delivery until then. */
    public record Stripe(@NotBlank String secretKey, @NotBlank String publishableKey, String webhookSecret) {
        /** .env values pick up stray spaces, and Stripe rejects a key that contains any. */
        public Stripe {
            secretKey = secretKey == null ? null : secretKey.strip();
            publishableKey = publishableKey == null ? null : publishableKey.strip();
            webhookSecret = webhookSecret == null ? null : webhookSecret.strip();
        }
    }

    public record S3(
            @NotNull URI endpoint,
            @NotBlank String bucket,
            @NotBlank String publicBaseUrl,
            @NotBlank String region,
            @NotBlank String accessKeyId,
            @NotBlank String secretAccessKey) {

        public static final String PUBLIC_PREFIX = "public/";

        /** The public base URL already points at the public/ prefix. */
        public String publicUrl(String key) {
            return key == null ? null : publicBaseUrl + "/" + key.substring(PUBLIC_PREFIX.length());
        }
    }
}
