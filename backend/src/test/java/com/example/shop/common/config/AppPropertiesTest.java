package com.example.shop.common.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.MapPropertySource;

class AppPropertiesTest {
    private final ApplicationContextRunner testProfile = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withPropertyValues("spring.profiles.active=test")
            .withUserConfiguration(Config.class);

    @EnableConfigurationProperties(AppProperties.class)
    static class Config {
    }

    private ApplicationContextRunner with(String name, String value) {
        return testProfile.withInitializer(context -> context.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("override", Map.of(name, value))));
    }

    @Test
    void theTestProfileStarts() {
        testProfile.run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void stripeDefaultsToItsLiveApiWithAFifteenSecondReadTimeout() {
        testProfile.run(context -> {
            AppProperties.Stripe stripe = context.getBean(AppProperties.class).stripe();
            assertThat(stripe.apiBase()).isEqualTo(URI.create("https://api.stripe.com"));
            assertThat(stripe.readTimeout()).isEqualTo(Duration.ofSeconds(15));
        });
    }

    @Test
    void aMissingWebhookSecretStopsStartup() {
        with("app.stripe.webhook-secret", "").run(context -> assertThat(context).hasFailed());
    }

    @Test
    void whitespaceInAStripeKeyStopsStartup() {
        with("app.stripe.secret-key", "sk_test_fake ").run(context -> assertThat(context).hasFailed());
        with("app.stripe.publishable-key", " pk_test_fake").run(context -> assertThat(context).hasFailed());
        with("app.stripe.webhook-secret", "whsec_abc\n").run(context -> assertThat(context).hasFailed());
    }
}
