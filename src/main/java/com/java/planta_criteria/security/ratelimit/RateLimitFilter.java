package com.java.planta_criteria.security.ratelimit;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.java.planta_criteria.security.audit.SecurityAuditService;

import java.io.IOException;

import static com.java.planta_criteria.security.ratelimit.RateLimitService.Rule.*;

@Component
public class RateLimitFilter extends OncePerRequestFilter {

    private final RateLimitService rateLimitService;
    private final SecurityAuditService securityAuditService;

    private static final PathPatternRequestMatcher.Builder PATHS =
        PathPatternRequestMatcher.withDefaults();

    private static final RequestMatcher API =
        PATHS.matcher("/api/**");

    private static final RequestMatcher LOGIN =
        PATHS.matcher(
            HttpMethod.POST,
            "/api/auth/login"
        );

    private static final RequestMatcher REGISTER =
        PATHS.matcher(
            HttpMethod.POST,
            "/api/auth/register"
        );

    private static final RequestMatcher FORGOT =
        PATHS.matcher(
            HttpMethod.POST,
            "/api/auth/forgot-password"
        );

    private static final RequestMatcher RESET =
        PATHS.matcher(
            HttpMethod.POST,
            "/api/auth/reset-password"
        );

    private static final RequestMatcher VERIFY =
        PATHS.matcher(
            HttpMethod.GET,
            "/api/auth/verify"
        );

    private static final RequestMatcher SEARCH =
        PATHS.matcher(
            HttpMethod.POST,
            "/api/plants/search"
        );

    private static final RequestMatcher UPLOAD =
        PATHS.matcher(
            HttpMethod.POST,
            "/api/images/upload/**"
        );

    private static final RequestMatcher REFRESH =
        PATHS.matcher(
            HttpMethod.POST,
            "/api/auth/refresh"
        );

    private static final RequestMatcher LOGOUT =
        PATHS.matcher(
            HttpMethod.POST,
            "/api/auth/logout"
        );

    public RateLimitFilter(
        RateLimitService rateLimitService,
        SecurityAuditService securityAuditService
    ) {
        this.rateLimitService = rateLimitService;
        this.securityAuditService = securityAuditService;
    }

    @Override
    protected boolean shouldNotFilter(
        HttpServletRequest request
    ) {

        return !API.matches(request)
            || HttpMethod.OPTIONS.matches(
                request.getMethod()
            );
    }

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        HttpServletResponse response,
        FilterChain filterChain
    ) throws ServletException, IOException {

        String ip = request.getRemoteAddr();

        // Limite générale par adresse IP
        long retryAfter = rateLimitService.consume(
            API_IP,
            ip
        );

        if (retryAfter > 0) {
            reject(response, retryAfter, API_IP, ip);
            return;
        }

        // Limites spécifiques aux routes publiques
        RateLimitService.Rule publicRule =
            findPublicRule(request);

        if (publicRule != null) {

            retryAfter = rateLimitService.consume(
                publicRule,
                ip
            );

            if (retryAfter > 0) {
                reject(response, retryAfter, publicRule, ip);
                return;
            }

        } else {

            Authentication authentication =
                SecurityContextHolder
                    .getContext()
                    .getAuthentication();

            if (
                authentication != null
                && authentication.isAuthenticated()
                && !(authentication instanceof
                    AnonymousAuthenticationToken)
            ) {

                String email = authentication.getName();

                // Limite générale par utilisateur
                retryAfter = rateLimitService.consume(
                    API_USER,
                    email
                );

                if (retryAfter > 0) {
                    reject(response, retryAfter, API_USER, ip);
                    return;
                }

                // Limites spécifiques aux utilisateurs
                RateLimitService.Rule userRule = null;

                if (SEARCH.matches(request)) {

                    userRule = SEARCH_USER;

                } else if (UPLOAD.matches(request)) {

                    userRule = UPLOAD_USER;
                }

                if (userRule != null) {

                    retryAfter = rateLimitService.consume(
                        userRule,
                        email
                    );

                    if (retryAfter > 0) {
                        reject(response, retryAfter, userRule, ip);
                        return;
                    }
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private RateLimitService.Rule findPublicRule(
        HttpServletRequest request
    ) {

        if (LOGIN.matches(request)) {
            return LOGIN_IP;
        }

        if (REGISTER.matches(request)) {
            return REGISTER_IP;
        }

        if (FORGOT.matches(request)) {
            return FORGOT_IP;
        }

        if (RESET.matches(request)) {
            return RESET_IP;
        }

        if (VERIFY.matches(request)) {
            return VERIFY_IP;
        }

        if (REFRESH.matches(request)) {
            return REFRESH_IP;
        }

        if (LOGOUT.matches(request)) {
            return LOGOUT_IP;
        }

        return null;
    }

    private void reject(
        HttpServletResponse response,
        long retryAfter,
        RateLimitService.Rule rule,
        String ip
    ) throws IOException {

        securityAuditService.rateLimitExceeded(
            rule.name(),
            ip
        );

        response.setStatus(429);

        response.setContentType(
            "application/json;charset=UTF-8"
        );

        response.setHeader(
            HttpHeaders.RETRY_AFTER,
            Long.toString(retryAfter)
        );

        response.setHeader(
            HttpHeaders.CACHE_CONTROL,
            "no-store"
        );

        response.getWriter().write("""
            {
                "status": 429,
                "message": "Trop de requêtes. Veuillez réessayer ultérieurement."
            }
            """);
    }
}
