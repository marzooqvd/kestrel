package com.example.shop.common.ratelimit;

import static org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher.pathPattern;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;

import org.springframework.http.HttpMethod;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public class RateLimitFilter extends OncePerRequestFilter {
    private static final RequestMatcher UNLIMITED = new OrRequestMatcher(
            pathPattern("/webhooks/stripe"), pathPattern("/actuator/health/**"));

    private static final Map<RequestMatcher, RateLimit> PER_IP = Map.of(
            pathPattern(HttpMethod.POST, "/auth/login"), RateLimit.LOGIN_PER_IP,
            pathPattern(HttpMethod.POST, "/auth/register"), RateLimit.REGISTER_PER_IP,
            pathPattern(HttpMethod.POST, "/auth/refresh"), RateLimit.REFRESH_PER_IP);

    private static final Map<RequestMatcher, RateLimit> PER_USER = Map.of(
            pathPattern(HttpMethod.POST, "/me/password"), RateLimit.PASSWORD_CHANGE_PER_USER,
            pathPattern(HttpMethod.POST, "/checkout"), RateLimit.CHECKOUT_PER_USER,
            pathPattern(HttpMethod.POST, "/me/data-requests"), RateLimit.DATA_REQUEST_PER_USER,
            pathPattern(HttpMethod.PUT, "/me/avatar"), RateLimit.UPLOAD_PER_USER,
            pathPattern(HttpMethod.POST, "/admin/uploads"), RateLimit.UPLOAD_PER_USER);

    private final RateLimiter limiter;
    private final HandlerExceptionResolver resolver;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return UNLIMITED.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        try {
            limiter.acquire(limitFor(PER_IP, request).orElse(RateLimit.API_PER_IP), request.getRemoteAddr());
            if (SecurityContextHolder.getContext().getAuthentication() instanceof JwtAuthenticationToken user) {
                limitFor(PER_USER, request).ifPresent(limit -> limiter.acquire(limit, user.getName()));
            }
        } catch (TooManyRequestsException e) {
            resolver.resolveException(request, response, null, e);
            return;
        }
        chain.doFilter(request, response);
    }

    private static Optional<RateLimit> limitFor(Map<RequestMatcher, RateLimit> routes, HttpServletRequest request) {
        return routes.entrySet().stream().filter(route -> route.getKey().matches(request)).map(Map.Entry::getValue).findFirst();
    }
}
