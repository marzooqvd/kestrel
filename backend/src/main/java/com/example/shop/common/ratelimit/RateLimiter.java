package com.example.shop.common.ratelimit;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.example.shop.common.config.AppProperties;
import com.example.shop.common.config.AppProperties.RateLimitRule;

@Component
public class RateLimiter {
    private final Map<RateLimit, RateLimitRule> rules;
    private final Clock clock;
    private final Map<Bucket, Window> windows = new ConcurrentHashMap<>();

    private record Bucket(RateLimit limit, String subject) {
    }

    private record Window(Instant endsAt, int hits) {
        boolean endedBy(Instant now) {
            return !now.isBefore(endsAt);
        }
    }

    public RateLimiter(AppProperties props, Clock clock) {
        List<RateLimit> unset = Arrays.stream(RateLimit.values()).filter(limit -> !props.rateLimits().containsKey(limit)).toList();
        if (!unset.isEmpty()) {
            throw new IllegalStateException("app.rate-limits must set " + unset);
        }
        this.rules = props.rateLimits();
        this.clock = clock;
    }

    public void acquire(RateLimit limit, String subject) {
        Instant now = clock.instant();
        RateLimitRule rule = rules.get(limit);
        Window window = windows.compute(new Bucket(limit, subject), (bucket, current) -> current == null || current.endedBy(now)
                ? new Window(now.plus(rule.window()), 1)
                : new Window(current.endsAt(), current.hits() + 1));
        if (window.hits() > rule.limit()) {
            throw new TooManyRequestsException(Duration.between(now, window.endsAt()));
        }
    }

    public void requireUnderLimit(RateLimit limit, String subject) {
        Instant now = clock.instant();
        Window window = windows.get(new Bucket(limit, subject));
        if (window != null && !window.endedBy(now) && window.hits() >= rules.get(limit).limit()) {
            throw new TooManyRequestsException(Duration.between(now, window.endsAt()));
        }
    }

    @Scheduled(fixedRate = 1, timeUnit = TimeUnit.MINUTES)
    void evictEndedWindows() {
        Instant now = clock.instant();
        windows.values().removeIf(window -> window.endedBy(now));
    }
}
